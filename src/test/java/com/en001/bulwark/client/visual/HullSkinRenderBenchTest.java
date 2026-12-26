package com.en001.bulwark.client.visual;

import com.en001.bulwark.shape.HullSkinMesher;
import com.en001.bulwark.shape.ShipFixtures;
import com.en001.bulwark.visual.VisualDefs;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Locale;

class HullSkinRenderBenchTest {
    @BeforeAll
    static void load() throws IOException {
        FieldVisualTest.load();
    }

    static MeshData clientMesh(HullSkinMesher.Mesh m, long version) {
        int n = m.triangles();
        double[] t = m.tris();
        float[] px = new float[n * 3], py = new float[n * 3], pz = new float[n * 3], nx = new float[n], ny = new float[n], nz = new float[n];
        for (int i = 0; i < n; i++) {
            int o = i * 9;
            for (int k = 0; k < 3; k++) {
                px[i * 3 + k] = (float) t[o + k * 3];
                py[i * 3 + k] = (float) t[o + k * 3 + 1];
                pz[i * 3 + k] = (float) t[o + k * 3 + 2];
            }
            double ux = t[o + 3] - t[o], uy = t[o + 4] - t[o + 1], uz = t[o + 5] - t[o + 2];
            double vx = t[o + 6] - t[o], vy = t[o + 7] - t[o + 1], vz = t[o + 8] - t[o + 2];
            double fx = uy * vz - uz * vy, fy = uz * vx - ux * vz, fz = ux * vy - uy * vx, l = Math.sqrt(fx * fx + fy * fy + fz * fz);
            nx[i] = (float) (fx / l);
            ny[i] = (float) (fy / l);
            nz[i] = (float) (fz / l);
        }
        return FieldRenderer.FieldMesh.rawMesh(version, n, px, py, pz, nx, ny, nz, true);
    }

    static final class Counter implements FieldRenderer.Output {
        long vertices;
        int passes;

        @Override
        public float begin(VisualDefs.LayerDef layer, boolean additive) {
            passes++;
            return 1;
        }

        @Override
        public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            vertices++;
        }
    }

    static FieldPreview.Sim hullSim(ShipFixtures.Ship ship) {
        FieldPreview.Sim s = FieldVisualTest.sim(FieldPreview.NS + ":hull_skin", "");
        HullSkinMesher.Mesh m = ShipFixtures.glued(ship, 0.01, 8192);
        s.st.mesh.setShape(clientMesh(m, 99), null, s.status.weakZone(), true, true);
        return s;
    }

    static double[][] cameras(FieldPreview.Sim s) {
        FieldRenderer.FieldMesh m = s.st.mesh;
        return new double[][]{{m.cx, m.cy + 1, m.cz}, {m.cx, m.cy, m.cz + m.radius * 0.5 + 4},
                FieldPreview.orbit(new double[]{m.cx, m.cy, m.cz}, Math.max(46, m.radius + 20), 38, 18),
                FieldPreview.orbit(new double[]{m.cx, m.cy, m.cz}, 120, 38, 18)};
    }

    static final String[] CAMERA_NAMES = {"on_board", "beside", "normal", "far"};

    private static int frame(FieldPreview.Sim s, double[] eye, int i) {
        s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
        s.world.cam = eye;
        Counter cnt = new Counter();
        s.st.animate(s.world, s.status, s.look, 2000 + i, FieldSettings.DEFAULTS);
        FieldRenderer.drawField(s.st, s.look, s.identity, s.status, 2000 + i, FieldSettings.DEFAULTS, false, true, cnt);
        return (int) (cnt.vertices / 4);
    }

    @Test
    void theBlockFaceSkinStaysFlatWithoutEdgeRibbons() {
        for (ShipFixtures.Ship ship : ShipFixtures.all()) {
            FieldPreview.Sim s = hullSim(ship);
            FieldRenderer.FieldMesh m = s.st.mesh;
            int src = m.count;
            org.junit.jupiter.api.Assertions.assertTrue(m.flatHull, ship.name() + ": recognised as a block hull");
            for (int c = 0; c < 4; c++) {
                int out = frame(s, cameras(s)[c], c);
                org.junit.jupiter.api.Assertions.assertEquals(0, m.lodLevel(), ship.name() + " " + CAMERA_NAMES[c]);
                org.junit.jupiter.api.Assertions.assertEquals(src, m.count, ship.name() + ": the synced triangles, no more");
                org.junit.jupiter.api.Assertions.assertEquals(0, m.coords.strip.count, ship.name() + ": no open-edge ribbons");
                org.junit.jupiter.api.Assertions.assertTrue(out <= src * 8L, ship.name() + " " + CAMERA_NAMES[c] + ": " + out + " triangles out");
            }
        }
    }

    @Test
    void roundBaseModHullsOnlySubdivideWithFullGeometry() {
        FieldPreview.Sim s = FieldVisualTest.sim(FieldPreview.NS + ":hull_skin", "");
        s.st.mesh.setShape(FieldPreview.hullLike(8, 77), null, s.status.weakZone(), true, true);
        org.junit.jupiter.api.Assertions.assertFalse(s.st.mesh.flatHull, "a rounded hull is not a block hull");
        FieldRenderer.FieldMesh m = s.st.mesh;
        frame(s, new double[]{m.cx, m.cy + 1, m.cz}, 0);
        org.junit.jupiter.api.Assertions.assertEquals(0, m.lodLevel(), "no extra triangles in the low geometry mode");
        m.updateLod(0, 48, false, false);
        org.junit.jupiter.api.Assertions.assertEquals(1, m.lodLevel(), "full geometry preserves the smooth hull");
    }

    @Test
    @Tag("perf")
    void report() {
        StringBuilder out = new StringBuilder("\n[hull-render] glued skin, default look (ghost + hull identity), per field-frame\n");
        out.append(String.format(Locale.ROOT, "%-14s %-9s %7s %6s %8s %8s %7s %9s %8s%n", "ship", "camera", "srcTri", "lod", "meshTri",
                "edgeTri", "passes", "triOut", "ms"));
        for (ShipFixtures.Ship ship : ShipFixtures.all()) {
            for (int c = 0; c < 4; c++) {
                FieldPreview.Sim s = hullSim(ship);
                int src = s.st.mesh.count;
                double[] eye = cameras(s)[c];
                s.st.cam.set((float) eye[0], (float) eye[1], (float) eye[2]);
                s.world.cam = eye;
                Counter cnt = new Counter();
                long total = 0;
                int frames = 0;
                for (int i = 0; i < 160; i++) {
                    cnt.vertices = 0;
                    cnt.passes = 0;
                    long t0 = System.nanoTime();
                    s.st.animate(s.world, s.status, s.look, 2000 + i, FieldSettings.DEFAULTS);
                    FieldRenderer.drawField(s.st, s.look, s.identity, s.status, 2000 + i, FieldSettings.DEFAULTS, false, true, cnt);
                    if (i >= 80) {
                        total += System.nanoTime() - t0;
                        frames++;
                    }
                }
                out.append(String.format(Locale.ROOT, "%-14s %-9s %7d %6d %8d %8d %7d %9d %8.3f%n", ship.name(), CAMERA_NAMES[c], src,
                        s.st.mesh.lodLevel(), s.st.mesh.count, s.st.mesh.coords.strip.count, cnt.passes, cnt.vertices / 4, total / 1e6 / frames));
            }
        }
        System.out.println(out);
    }
}
