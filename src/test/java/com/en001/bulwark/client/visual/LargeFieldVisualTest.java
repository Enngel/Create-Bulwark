package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.shape.ShapeSpec;
import com.en001.bulwark.visual.VisualDefs;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LargeFieldVisualTest {
    @BeforeAll
    static void load() throws IOException {
        FieldVisualTest.load();
    }

    private static final class Light implements FieldRenderer.Output {
        final Map<String, Double> byLayer = new HashMap<>();
        final Map<String, float[]> brightest = new HashMap<>();
        private String layer;
        long vertices;

        @Override
        public float begin(VisualDefs.LayerDef l, boolean additive) {
            layer = l.id();
            return 1;
        }

        @Override
        public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            vertices++;
            byLayer.merge(layer, a / 255.0, Double::sum);
            float[] top = brightest.computeIfAbsent(layer, k -> new float[]{x, y, z, a});
            if (a > top[3]) {
                brightest.put(layer, new float[]{x, y, z, a});
            }
        }

        double total() {
            return byLayer.values().stream().mapToDouble(d -> d).sum();
        }
    }

    private static FieldPreview.Sim field(String type, double radius) {
        FieldPreview.Sim s = new FieldPreview.Sim(FieldVisualTest.looks, FieldVisualTest.types);
        s.typeId = "create_bulwark:" + type;
        s.radius = radius;
        s.state = CoreState.ONLINE;
        s.applyShape(0);
        FieldPreview.settle(s, 60);
        return s;
    }

    private static Light draw(FieldPreview.Sim s, double[] eye, double now) {
        Light out = new Light();
        s.world.cam = eye;
        s.st.animate(s.world, s.status, s.look, now, FieldSettings.DEFAULTS);
        s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, FieldSettings.DEFAULTS, false, true, out);
        return out;
    }

    private static double[] beside(FieldPreview.Sim s, double distance) {
        ShapeSpec shape = s.st.mesh.spec;
        return new double[]{shape.cx() + shape.ax() + distance, shape.cy() + 1, shape.cz()};
    }

    @Test
    void theShellDecidesHowMuchIsDrawn() {
        Light small = draw(field("dome", 16), beside(field("dome", 16), 10), 400);
        FieldPreview.Sim big = field("dome", 256);
        Light near = draw(big, beside(big, 10), 400);
        assertEquals(small.byLayer.keySet(), near.byLayer.keySet(), "the same layers next to a small and a huge shell");
    }

    @Test
    void aHugeFieldIsDrawnToTheEndOfItsRangeAndFadesOut() {
        FieldPreview.Sim s = field("bubble", 256);
        double previous = Double.MAX_VALUE;
        for (double d : new double[]{5, 150, 300, 320, 340, 360, 380}) {
            double light = draw(s, beside(s, d), 400).total();
            assertTrue(light > 0, "visible at " + d);
            if (d >= 300) {
                assertTrue(light < previous, "fades at " + d);
                previous = light;
            }
        }
        assertEquals(0, draw(s, beside(s, 385), 400).vertices, "nothing is built past the range");
    }

    @Test
    void farDetailFollowsTheOutline() {
        double area = ShapeSpec.sphere(0, 0, 0, 128).area();
        int near = FieldRenderer.FieldMesh.chooseBudget(area, 128, 20, -1, true), far = FieldRenderer.FieldMesh.chooseBudget(area, 128, 340, -1, true);
        assertEquals(2000, near);
        assertTrue(far < near, "fewer triangles far away: " + far);
        for (double d = 1; d < 400; d += 3) {
            double edge = FieldRenderer.FieldMesh.roundEdge(128, d);
            double sagitta = edge * edge / (8 * 128);
            assertTrue(sagitta / d * FieldRenderer.FOCAL_PX <= 1.5 + 1e-9);
        }
    }

    @Test
    void aHitOnAHugeShellStaysSmallAndSitsWhereItLanded() {
        FieldPreview.Sim s = field("bubble", 200);
        double[][] at = {{s.st.mesh.spec.cx() + 200, s.st.mesh.spec.cy(), s.st.mesh.spec.cz()}, {-1, 0, 0}};
        double[] eye = beside(s, 12);
        double before = draw(s, eye, 400).byLayer.getOrDefault("identity_edge", 0.0);
        s.event(FieldEventPayload.HIT, "create_bulwark:kinetic", 60, at[0], at[1], false, 401);
        Light after = draw(s, eye, 404);
        assertTrue(after.byLayer.getOrDefault("identity_edge", 0.0) > before, "the hit adds its own light");
        float[] top = after.brightest.get("identity_edge");
        double dx = top[0] - at[0][0], dy = top[1] - at[0][1], dz = top[2] - at[0][2];
        assertTrue(Math.sqrt(dx * dx + dy * dy + dz * dz) < 12, "near the impact");
    }

    @Test
    void patchLiesOnTheShellAndFacesTheCamera() {
        for (ShapeSpec shape : new ShapeSpec[]{ShapeSpec.sphere(0.5, 0.5, 0.5, 100), ShapeSpec.dome(0.5, 0, 0.5, 60), ShapeSpec.roundedBox(0, 10, 0, 40, 20, 30, 4)}) {
            SurfacePatch p = new SurfacePatch(6, 12);
            for (double[] cam : new double[][]{{120, 20, 3}, {10, 5, 6}, {0.5, 170, 0.5}}) {
                assertTrue(p.place(shape, cam[0], cam[1], cam[2], 9));
                int[] corners = new int[4];
                int[] n = {0};
                int[] written = {0};
                p.emit(cam[0], cam[1], cam[2], (i, share, u, v) -> {
                    assertEquals(0, shape.surfaceDistance(p.x[i], p.y[i], p.z[i]), 1e-3);
                    corners[n[0]++] = i;
                    if (n[0] == 4) {
                        n[0] = 0;
                        written[0]++;
                        int a = corners[0], b = corners[1], c = corners[2];
                        double ux = p.x[b] - p.x[a], uy = p.y[b] - p.y[a], uz = p.z[b] - p.z[a];
                        double vx = p.x[c] - p.x[a], vy = p.y[c] - p.y[a], vz = p.z[c] - p.z[a];
                        double facing = (cam[0] - p.x[a]) * (uy * vz - uz * vy) + (cam[1] - p.y[a]) * (uz * vx - ux * vz)
                                + (cam[2] - p.z[a]) * (ux * vy - uy * vx);
                        assertTrue(facing >= -1e-3, "front face towards the camera");
                    }
                });
                assertEquals(p.triangles(), written[0]);
            }
        }
        assertFalse(new SurfacePatch(2, 6).place(ShapeSpec.wall(0, 0, 0, new double[]{0, 0, 1}, 4, 4), 0, 0, 5, 2));
    }

    @Test
    void theWarningComesInTimeAtAnySpeed() {
        ShapeSpec shell = ShapeSpec.sphere(0, 0, 0, 200);
        for (double speed : new double[]{0.2, 1, 3}) {
            ApproachHighlight h = new ApproachHighlight();
            double first = Double.NaN;
            for (int t = 0; t < 400; t++) {
                double x = 500 - speed * t;
                if (x <= 200) {
                    break;
                }
                h.follow(x, 0, 0, t);
                double d = shell.surfaceDistance(x, 0, 0);
                if (Double.isNaN(first) && ApproachHighlight.strength(d, h.closing(shell.closest(x, 0, 0), d)) > 0.1) {
                    first = d / speed;
                }
            }
            if (speed >= 1) {
                assertTrue(first >= 20, "at least a second of warning at " + speed + ": " + first + " ticks");
            }
        }
    }

    @Test
    void theWarningAimsAheadAndIgnoresJumps() {
        ShapeSpec shell = ShapeSpec.sphere(0, 0, 0, 100);
        ApproachHighlight h = new ApproachHighlight();
        for (int t = 0; t < 40; t++) {
            h.follow(200 - 2.0 * t, 0, t, t);
        }
        double d = shell.surfaceDistance(122, 0, 39);
        double closing = h.closing(shell.closest(122, 0, 39), d);
        assertTrue(closing > 1, "closing in: " + closing);
        double[] aim = h.aim(d, closing);
        assertTrue(aim[0] < 122 && aim[2] > 39, "ahead of the player along the pass");
        h.follow(5000, 0, 0, 40);
        double far = shell.surfaceDistance(5000, 0, 0);
        assertEquals(0, h.closing(shell.closest(5000, 0, 0), far), 1e-9);
        assertEquals(0, ApproachHighlight.strength(far, 0), 1e-9);
        assertTrue(ApproachHighlight.strength(2, 0) > 0.05 && ApproachHighlight.strength(2, 0) <= 0.35, "standing next to it: faint");
        assertEquals(0, ApproachHighlight.strength(60, -2), 1e-9, "moving away");
    }
}
