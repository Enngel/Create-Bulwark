package com.en001.bulwark.client.visual;

import com.en001.bulwark.shape.ShipFixtures;
import com.en001.bulwark.visual.VisualDefs;
import org.joml.Matrix4f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderSpeedTest {
    @BeforeAll
    static void load() throws IOException {
        FieldVisualTest.load();
    }

    @Test
    void joinedPairsAreTheirTwoTrianglesWithTheSameWinding() {
        List<FieldRenderer.FieldMesh> meshes = new ArrayList<>();
        for (String type : FieldVisualTest.types.keySet()) {
            meshes.add(FieldVisualTest.sim(type, "").st.mesh);
        }
        for (ShipFixtures.Ship ship : ShipFixtures.all()) {
            meshes.add(HullSkinRenderBenchTest.hullSim(ship).st.mesh);
        }
        for (FieldRenderer.FieldMesh m : meshes) {
            MeshTopology topo = m.topology;
            assertEquals(m.count * 3, topo.corners(), "topology matches the loaded level");
            for (int t = 0; t < m.count; t++) {
                if (!topo.pairedWithNext(t)) {
                    continue;
                }
                int s = topo.quad[t * 4], mid = topo.quad[t * 4 + 1], e = topo.quad[t * 4 + 2], d = topo.quad[t * 4 + 3];
                assertTrue(sameCycle(new int[]{s, mid, e}, triangle(topo, t)), "first triangle " + t);
                assertTrue(sameCycle(new int[]{e, d, s}, triangle(topo, t + 1)), "second triangle " + t);
                t++;
            }
        }
    }

    @Test
    void domesAreDrawnMostlyAsRealQuadsAndSharedPoints() {
        FieldRenderer.FieldMesh m = FieldVisualTest.sim("create_bulwark:dome", "").st.mesh;
        int pairs = 0;
        for (int t = 0; t < m.count; t++) {
            if (m.topology.pairedWithNext(t)) {
                pairs++;
                t++;
            }
        }
        assertTrue(pairs * 2 > m.count * 0.8, "joined " + pairs * 2 + " of " + m.count + " triangles");
        assertTrue(m.topology.uniqueCount < m.count, "points " + m.topology.uniqueCount + " for " + m.count + " triangles");
    }

    private static int[] triangle(MeshTopology topo, int t) {
        return new int[]{topo.rep[t * 3], topo.rep[t * 3 + 1], topo.rep[t * 3 + 2]};
    }

    private static boolean sameCycle(int[] a, int[] b) {
        for (int r = 0; r < 3; r++) {
            if (a[0] == b[r] && a[1] == b[(r + 1) % 3] && a[2] == b[(r + 2) % 3]) {
                return true;
            }
        }
        return false;
    }

    @Test
    void theDepthPassKeepsTheWindingTheGpuWouldHaveKept() {
        for (String type : new String[]{"create_bulwark:dome", "create_bulwark:bubble", "create_bulwark:bastion_wall"}) {
            FieldPreview.Sim s = RenderStreamHarness.seeded(FieldVisualTest.sim(type, ""));
            FieldRenderer.FieldMesh m = s.st.mesh;
            for (double[] eye : new double[][]{FieldPreview.orbit(new double[]{m.cx, m.cy, m.cz}, m.radius * 3, 40, 25),
                    {m.cx + 0.4, m.cy + 0.6, m.cz - 0.3}}) {
                s.world.cam = eye;
                s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
                s.st.animate(s.world, s.status, s.look, 900, s.settings);
                s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
                FieldRenderer.drawField(s.st, s.look, s.identity, s.status, 900, s.settings, false, true, new Triangles(null));
                List<String> expected = new ArrayList<>(), both = new ArrayList<>();
                double[] p = new double[3];
                for (int t = 0; t < m.count; t++) {
                    float[][] c = new float[3][3];
                    for (int k = 0; k < 3; k++) {
                        FieldRenderer.surfacePoint(m, s.st, t * 3 + k, s.st.frame.scale, s.st.frame.noise, 900, p);
                        c[k] = new float[]{(float) p[0], (float) p[1], (float) p[2]};
                    }
                    double area = signed(eye, c[0], c[1], c[2]);
                    if (area != 0) {
                        expected.add(area > 0 ? cycle(c[0], c[1], c[2]) : cycle(c[0], c[2], c[1]));
                        both.add(cycle(c[0], c[1], c[2]));
                        both.add(cycle(c[0], c[2], c[1]));
                    }
                }
                for (boolean join : new boolean[]{true, false}) {
                    for (boolean film : new boolean[]{false, true}) {
                        List<float[]> points = new ArrayList<>();
                        FieldDepth.emit(m, s.st, film, join, eye[0], eye[1], eye[2], (x, y, z, v) -> points.add(new float[]{x, y, z}));
                        assertEquals(0, points.size() % 4, "whole quads");
                        List<String> got = new ArrayList<>();
                        for (int q = 0; q < points.size(); q += 4) {
                            for (int[] tri : new int[][]{{0, 1, 2}, {2, 3, 0}}) {
                                float[] a = points.get(q + tri[0]), b = points.get(q + tri[1]), c = points.get(q + tri[2]);
                                if (signed(eye, a, b, c) != 0) {
                                    got.add(cycle(a, b, c));
                                }
                            }
                        }
                        List<String> want = new ArrayList<>(film ? both : expected);
                        java.util.Collections.sort(want);
                        java.util.Collections.sort(got);
                        assertEquals(want, got, type + (film ? " film" : " mask") + (join ? " joined" : " single"));
                    }
                }
            }
        }
    }

    private static double signed(double[] eye, float[] a, float[] b, float[] c) {
        double ax = b[0] - a[0], ay = b[1] - a[1], az = b[2] - a[2], bx = c[0] - a[0], by = c[1] - a[1], bz = c[2] - a[2];
        return (eye[0] - a[0]) * (ay * bz - az * by) + (eye[1] - a[1]) * (az * bx - ax * bz) + (eye[2] - a[2]) * (ax * by - ay * bx);
    }

    private static String cycle(float[] a, float[] b, float[] c) {
        String[] k = {java.util.Arrays.toString(a), java.util.Arrays.toString(b), java.util.Arrays.toString(c)};
        int first = k[0].compareTo(k[1]) <= 0 ? (k[0].compareTo(k[2]) <= 0 ? 0 : 2) : (k[1].compareTo(k[2]) <= 0 ? 1 : 2);
        return k[first] + k[(first + 1) % 3] + k[(first + 2) % 3];
    }

    @Test
    void cullingKeepsSharedVerticesAndLeavesLargeInsetsUnrestricted() {
        FieldState st = new FieldState();
        st.mesh.load(FieldRenderer.FieldMesh.rawMesh(1, 2, new float[]{30, 31, 30, 30, 0, 0},
                new float[]{0, 0, 1, 0, 0, 1}, new float[6], new float[2], new float[2], new float[]{1, 1}));
        st.prepareVertices(st.cam, 0, null);
        st.prepareSurface(new Matrix4f(), 0);
        assertTrue(st.culled(0));
        assertFalse(st.culled(1));
        assertEquals(0, st.mesh.topology.rep[3], "a corner of the culled triangle is shared with the visible one");
        assertArrayEquals(new int[]{0, 4, 5}, Arrays.copyOf(st.visibleRepresentatives, st.visibleRepresentativeCount));
        assertTrue(st.cullsLayer(0));
        assertFalse(st.cullsLayer(FieldCull.REACH), "outside the guard band, compute all vertices");

        st.prepareSurface(null, 0);
        assertFalse(st.culled(0), "an uncullable view must leave both triangles available");
        assertFalse(st.cullsLayer(0));
    }

    private static final class Triangles implements FieldRenderer.Output {
        final Matrix4f clip;
        final Map<String, float[]> seen = new HashMap<>();
        private final float[][] quad = new float[4][];
        private int n, passNumber;
        private String pass = "";

        Triangles(Matrix4f clip) {
            this.clip = clip;
        }

        @Override
        public float begin(VisualDefs.LayerDef layer, boolean additive) {
            pass = passNumber++ + " " + layer.id();
            return FieldPreview.Recorder.tex(layer).aspect();
        }

        @Override
        public Matrix4f localToClip() {
            return clip;
        }

        @Override
        public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            quad[n++] = new float[]{x, y, z, r, g, b, a, u, v};
            if (n == 4) {
                n = 0;
                add(quad[0], quad[1], quad[2]);
                add(quad[2], quad[3], quad[0]);
            }
        }

        private void add(float[] a, float[] b, float[] c) {
            if (java.util.Arrays.equals(a, b) || java.util.Arrays.equals(b, c) || java.util.Arrays.equals(a, c)) {
                return;
            }
            if (a[3] + a[4] + a[5] + b[3] + b[4] + b[5] + c[3] + c[4] + c[5] == 0 && (pass.isEmpty() || a[6] + b[6] + c[6] == 0)) {
                return;
            }
            String[] keys = {java.util.Arrays.toString(a), java.util.Arrays.toString(b), java.util.Arrays.toString(c)};
            java.util.Arrays.sort(keys);
            seen.put(pass + String.join("", keys), new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]});
        }
    }

    private static boolean outsideTheView(Matrix4f m, float[] t) {
        int all = 63;
        for (int k = 0; k < 3; k++) {
            org.joml.Vector4f p = m.transform(new org.joml.Vector4f(t[k * 3], t[k * 3 + 1], t[k * 3 + 2], 1));
            int code = (p.x > p.w ? 1 : 0) | (p.x < -p.w ? 2 : 0) | (p.y > p.w ? 4 : 0) | (p.y < -p.w ? 8 : 0)
                    | (p.z < -p.w ? 16 : 0) | (p.z > p.w ? 32 : 0);
            all &= code;
        }
        return all != 0;
    }

    @Test
    void cullingOnlyDropsTrianglesOutsideTheView() {
        Random random = new Random(11);
        long dropped = 0, total = 0;
        for (String type : new String[]{"create_bulwark:dome", "create_bulwark:bubble", "create_bulwark:mirror_shell",
                "create_bulwark:layered_shell"}) {
            for (var style : FieldVisualTest.looks.styles.keySet()) {
                FieldPreview.Sim s = RenderStreamHarness.seeded(FieldVisualTest.sim(type, style.toString()));
                FieldRenderer.FieldMesh m = s.st.mesh;
                for (int cam = 0; cam < 4; cam++) {
                    double reach = m.radius * new double[]{0.1, 0.9, 1.3, 5}[cam];
                    double[] eye = FieldPreview.orbit(new double[]{m.cx, m.cy, m.cz}, reach, random.nextInt(360), random.nextInt(80) - 20);
                    Matrix4f view = new Matrix4f().perspective((float) Math.toRadians(30 + random.nextInt(80)), 16f / 9f, 0.05f, 2000f)
                            .lookAt((float) eye[0], (float) eye[1], (float) eye[2],
                                    (float) (m.cx + (random.nextDouble() - 0.5) * m.radius * 3), (float) (m.cy + random.nextDouble() * 4),
                                    (float) (m.cz + (random.nextDouble() - 0.5) * m.radius * 3), 0, 1, 0);
                    double now = 500 + cam;
                    s.world.cam = eye;
                    s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
                    s.st.animate(s.world, s.status, s.look, now, s.settings);
                    Triangles all = new Triangles(null), culled = new Triangles(view);
                    s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
                    FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, s.settings, false, true, all);
                    s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
                    FieldRenderer.drawField(s.st, s.look, s.identity, s.status, now, s.settings, false, true, culled);
                    for (var e : all.seen.entrySet()) {
                        total++;
                        if (!culled.seen.containsKey(e.getKey())) {
                            dropped++;
                            assertTrue(outsideTheView(view, e.getValue()), type + " " + style + " cam" + cam + ": a visible triangle was dropped");
                        }
                    }
                    for (String key : culled.seen.keySet()) {
                        assertTrue(all.seen.containsKey(key), type + " " + style + " cam" + cam + ": culling added a triangle");
                    }
                }
            }
        }
        assertTrue(dropped > total / 10, "culling saves work in these views: " + dropped + " of " + total);
    }
}
