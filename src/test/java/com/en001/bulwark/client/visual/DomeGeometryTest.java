package com.en001.bulwark.client.visual;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomeGeometryTest {
    private static final double[] RADII = {5, 8, 16, 50};

    @Test
    void quadsDrawExactlyTheIntendedTriangles() {
        MeshData dome = sgLikeDome(8);
        for (boolean bothSides : new boolean[]{false, true}) {
            int[][] drawn = TriangleQuads.assemble(TriangleQuads.stream(dome.count(), bothSides));
            Set<List<Integer>> front = new HashSet<>(), back = new HashSet<>();
            int degenerate = 0;
            for (int[] t : drawn) {
                if (t[0] == t[1] || t[1] == t[2] || t[2] == t[0]) {
                    degenerate++;
                    continue;
                }
                int tri = t[0] / 3;
                assertEquals(tri, t[1] / 3, "a drawn triangle mixes corners of two source triangles");
                assertEquals(tri, t[2] / 3, "a drawn triangle mixes corners of two source triangles");
                (isSameWinding(t) ? front : back).add(List.of(tri));
            }
            assertEquals(dome.count(), front.size(), "every source triangle drawn once with its own winding");
            assertEquals(bothSides ? dome.count() : 0, back.size());
            assertEquals(drawn.length - front.size() - back.size(), degenerate);
        }
    }

    @Test
    void threeVerticesPerTriangleIsWhatBrokeTheField() {
        MeshData dome = sgLikeDome(8);
        int[] old = new int[dome.count() * 3];
        for (int i = 0; i < old.length; i++) {
            old[i] = i;
        }
        int mixed = 0;
        for (int[] t : TriangleQuads.assemble(old)) {
            if (t[0] / 3 != t[1] / 3 || t[1] / 3 != t[2] / 3) {
                mixed++;
            }
        }
        assertTrue(mixed > dome.count() / 2, "old stream should mis-assemble most triangles, got " + mixed);
    }

    @Test
    void baseModDomesAreRecognisedWithTheirTrueCentreAndRadius() {
        for (double r : RADII) {
            DomeMesh.Fit f = DomeMesh.fit(sgLikeDome(r));
            assertNotNull(f, "dome of radius " + r);
            assertEquals(0.5, f.cx(), 1e-3);
            assertEquals(0.5, f.cy(), 1e-3);
            assertEquals(0.5, f.cz(), 1e-3);
            assertEquals(r, f.radius(), 1e-3);
        }
    }

    @Test
    void hullsAndOtherShapesAreNeverTreatedAsDomes() {
        assertNull(DomeMesh.fit(scaled(sgLikeDome(8), 1, 0.6, 1)), "flattened dome");
        assertNull(DomeMesh.fit(scaled(sgLikeDome(8), 1.4, 1, 1)), "stretched dome");
        assertNull(DomeMesh.fit(box(6, 3, 4)), "box hull");
        assertNull(DomeMesh.fit(jittered(sgLikeDome(8), 0.25)), "irregular hull");
        assertNull(DomeMesh.fit(fullSphere(8)), "full sphere");
    }

    @Test
    void analyticDomeIsAWatertightOutwardHemisphere() {
        for (double r : RADII) {
            DomeMesh.Fit f = new DomeMesh.Fit(0.5, 0.5, 0.5, r);
            for (int rings : DomeMesh.RINGS) {
                MeshData m = DomeMesh.build(f, rings, 1);
                assertEquals(DomeMesh.triangleCount(rings), m.count());
                Map<List<Long>, Integer> edgeUses = new HashMap<>();
                Map<List<Long>, Integer> directed = new HashMap<>();
                boolean apex = false;
                for (int t = 0; t < m.count(); t++) {
                    double[][] p = new double[3][];
                    for (int k = 0; k < 3; k++) {
                        int v = t * 3 + k;
                        p[k] = new double[]{m.px()[v], m.py()[v], m.pz()[v]};
                        double dx = p[k][0] - 0.5, dy = p[k][1] - 0.5, dz = p[k][2] - 0.5;
                        assertEquals(r, Math.sqrt(dx * dx + dy * dy + dz * dz), r * 2e-6 + 1e-5, "on the sphere");
                        assertTrue(dy >= -1e-5, "never below the base plane");
                        assertEquals(dx / r, m.vnx()[v], 1e-5);
                        assertEquals(dy / r, m.vny()[v], 1e-5);
                        assertEquals(dz / r, m.vnz()[v], 1e-5);
                        apex |= Math.abs(dy - r) < 1e-5;
                    }
                    double[] n = cross(sub(p[1], p[0]), sub(p[2], p[0]));
                    double area = Math.sqrt(dot(n, n)) / 2;
                    assertTrue(area > 1e-6, "non-degenerate");
                    double[] centroid = {(p[0][0] + p[1][0] + p[2][0]) / 3 - 0.5, (p[0][1] + p[1][1] + p[2][1]) / 3 - 0.5,
                            (p[0][2] + p[1][2] + p[2][2]) / 3 - 0.5};
                    assertTrue(dot(n, centroid) > 0, "outward winding");
                    for (int k = 0; k < 3; k++) {
                        long a = key(p[k]), b = key(p[(k + 1) % 3]);
                        edgeUses.merge(a < b ? List.of(a, b) : List.of(b, a), 1, Integer::sum);
                        directed.merge(List.of(a, b), 1, Integer::sum);
                    }
                }
                assertTrue(apex, "clean apex vertex");
                int boundary = 0;
                for (Map.Entry<List<Long>, Integer> e : edgeUses.entrySet()) {
                    assertTrue(e.getValue() <= 2, "edge shared by more than two triangles");
                    if (e.getValue() == 1) {
                        boundary++;
                    }
                }
                for (int count : directed.values()) {
                    assertEquals(1, count, "consistent orientation (each directed edge used once)");
                }
                assertEquals(DomeMesh.ringSize(rings, rings), boundary, "the only open edges are the equator ring");
            }
        }
    }

    @Test
    void edgeLengthsMeetTheTargetAtEveryLevel() {
        for (double r : RADII) {
            DomeMesh.Fit f = new DomeMesh.Fit(0.5, 0.5, 0.5, r);
            for (int rings : DomeMesh.RINGS) {
                double nominal = Math.PI * 0.5 * r / rings;
                double max = DomeMesh.maxEdge(DomeMesh.build(f, rings, 1));
                assertTrue(max <= 1.75 * nominal, "r=" + r + " rings=" + rings + " max edge " + max + " > 1.75 x " + nominal);
            }
            for (double d : new double[]{0.5, 4, 12, 40, 120}) {
                int rings = DomeMesh.chooseRings(r, d, -1);
                double nominal = Math.PI * 0.5 * r / rings;
                assertTrue(rings == DomeMesh.RINGS[DomeMesh.RINGS.length - 1] || nominal <= DomeMesh.targetEdge(d) + 1e-9,
                        "r=" + r + " d=" + d);
            }
        }
    }

    @Test
    void detailFollowsTheDistanceToTheShellWithHysteresis() {
        DomeMesh.Fit f = new DomeMesh.Fit(0.5, 0.5, 0.5, 16);
        assertEquals(0.0, DomeMesh.surfaceDistance(f, 16.5, 0.5, 0.5), 1e-9, "on the shell");
        assertEquals(16.0, DomeMesh.surfaceDistance(f, 0.5, 0.5, 0.5), 1e-9, "at the centre");
        assertEquals(5.0, DomeMesh.surfaceDistance(f, 0.5 + 16 + 3, 0.5 - 4, 0.5), 1e-9, "below the rim");
        int nearShell = DomeMesh.chooseRings(16, 0.5, -1);
        int mid = DomeMesh.chooseRings(16, 40, -1);
        int far = DomeMesh.chooseRings(16, 150, -1);
        assertEquals(DomeMesh.RINGS[DomeMesh.RINGS.length - 1], nearShell);
        assertTrue(mid < nearShell && far < mid, near(nearShell, mid, far));
        int previous = Integer.MAX_VALUE;
        for (double d = 0; d < 300; d += 0.5) {
            int rings = DomeMesh.chooseRings(16, d, -1);
            assertTrue(rings <= previous, "detail never increases with distance");
            previous = rings;
        }
        for (double threshold = 1; threshold < 120; threshold += 1.5) {
            int level = DomeMesh.chooseRings(16, threshold, -1);
            int switches = 0;
            for (int i = 0; i < 200; i++) {
                double d = threshold + Math.sin(i * 0.7) * 0.6;
                int next = DomeMesh.chooseRings(16, d, level);
                if (next != level) {
                    switches++;
                    level = next;
                }
            }
            assertTrue(switches <= 1, "level oscillates near d=" + threshold + " (" + switches + " switches)");
        }
    }

    @Test
    void conformalTextureMappingHasNoSeamAndNoPoleFan() {
        for (double r : RADII) {
            MeshData m = DomeMesh.build(new DomeMesh.Fit(0.5, 0.5, 0.5, r), 32, 1);
            Map<Long, float[]> uvAt = new HashMap<>();
            for (int v = 0; v < m.count() * 3; v++) {
                float[] uv = {m.tu()[v], m.tv()[v]};
                float[] seen = uvAt.putIfAbsent(key(new double[]{m.px()[v], m.py()[v], m.pz()[v]}), uv);
                if (seen != null) {
                    assertEquals(seen[0], uv[0], 1e-4, "one point, one texture coordinate (no seam)");
                    assertEquals(seen[1], uv[1], 1e-4, "one point, one texture coordinate (no seam)");
                }
            }
            for (int t = 0; t < m.count(); t++) {
                for (int k = 0; k < 3; k++) {
                    int a = t * 3 + k, b = t * 3 + (k + 1) % 3;
                    double edge = Math.sqrt(sq(m.px()[a] - m.px()[b]) + sq(m.py()[a] - m.py()[b]) + sq(m.pz()[a] - m.pz()[b]));
                    double uv = Math.sqrt(sq(m.tu()[a] - m.tu()[b]) + sq(m.tv()[a] - m.tv()[b]));
                    assertTrue(uv >= edge * 0.95 && uv <= edge * 2.1, "uv/edge ratio " + uv / edge + " at r=" + r);
                }
            }
        }
    }

    @Test
    void displacementNeverSplitsOrFoldsTheSurface() {
        for (MeshData source : new MeshData[]{sgLikeDome(8), DomeMesh.build(new DomeMesh.Fit(0.5, 0.5, 0.5, 8), 32, 1)}) {
            FieldRenderer.FieldMesh m = new FieldRenderer.FieldMesh();
            m.load(source);
            for (double noise : new double[]{0.022, 0.11, 0.6}) {
                for (double now = 0; now < 400; now += 37) {
                    Map<Long, double[]> placed = new HashMap<>();
                    double[][] moved = new double[m.count * 3][];
                    for (int v = 0; v < m.count * 3; v++) {
                        double ripple = 0.2 * Math.sin(m.px[v] * 3.1 + m.pz[v] * 2.3 + now * 0.4);
                        double d = m.surfaceDisplacement(v, noise, now, ripple);
                        assertTrue(Math.abs(d) <= 0.18 * m.shortestEdge[v] + 1e-9, "edge-bounded displacement");
                        moved[v] = new double[]{m.px[v] + m.vnx[v] * d, m.py[v] + m.vny[v] * d, m.pz[v] + m.vnz[v] * d};
                        double[] first = placed.putIfAbsent(key(new double[]{m.px[v], m.py[v], m.pz[v]}), moved[v]);
                        if (first != null) {
                            assertEquals(0, dist(first, moved[v]), 1e-6, "copies of one vertex split apart");
                        }
                    }
                    for (int t = 0; t < m.count; t++) {
                        double[] n0 = cross(sub(p(m, t * 3 + 1), p(m, t * 3)), sub(p(m, t * 3 + 2), p(m, t * 3)));
                        double[] n1 = cross(sub(moved[t * 3 + 1], moved[t * 3]), sub(moved[t * 3 + 2], moved[t * 3]));
                        assertTrue(dot(n0, n1) > 0, "a triangle folded over");
                    }
                }
            }
        }
    }

    @Test
    void ripplesNeverGetThinnerThanTheMeshAndSettleSmoothly() {
        assertEquals(0.35, FieldMath.band(0.35, 0.1, 2.0), 1e-9);
        assertEquals(1.8, FieldMath.band(0.35, 0.9, 2.0), 1e-9);
        assertEquals(0.675, FieldMath.band(0.35, 0.9, 0.75), 1e-9);
        assertEquals(1.0, FieldMath.fade(0), 1e-12);
        assertEquals(0.0, FieldMath.fade(1), 1e-12);
        double previous = 1;
        for (double a = 0.01; a <= 1.0; a += 0.01) {
            double f = FieldMath.fade(a);
            assertTrue(f <= previous + 1e-12, "fade is monotonic");
            previous = f;
        }
        assertTrue(Math.abs(FieldMath.fade(0.999) - FieldMath.fade(1)) < 1e-5, "returns to rest with zero slope");
    }

    @Test
    void culledLayersDrawTheCopyThatFacesTheCamera() {
        FieldRenderer.FieldMesh m = new FieldRenderer.FieldMesh();
        m.load(DomeMesh.build(new DomeMesh.Fit(0.5, 0.5, 0.5, 8), 16, 1));
        for (int t = 0; t < m.count; t++) {
            double cx = (m.px[t * 3] + m.px[t * 3 + 1] + m.px[t * 3 + 2]) / 3;
            double cy = (m.py[t * 3] + m.py[t * 3 + 1] + m.py[t * 3 + 2]) / 3;
            double cz = (m.pz[t * 3] + m.pz[t * 3 + 1] + m.pz[t * 3 + 2]) / 3;
            double ox = cx - 0.5, oy = cy - 0.5, oz = cz - 0.5;
            assertTrue(m.facesCamera(t, 0.5 + ox * 3, 0.5 + oy * 3, 0.5 + oz * 3), "outside: front winding");
            assertFalse(m.facesCamera(t, 0.5, 0.5 + 0.1, 0.5), "inside: reversed winding");
        }
    }

    @Test
    void fastRimPowerMatchesMathPow() {
        for (double p : new double[]{1, 2, 2.5, 3, 4, 6, 1.7}) {
            for (double x = 0; x <= 1.0; x += 0.0625) {
                assertEquals(Math.pow(x, p), FieldMath.pow(x, p), 1e-12, "x=" + x + " p=" + p);
            }
        }
    }

    @Test
    void domeMeshUsesCollapseLevelDuringTheShardsAndPivotsOnItsBase() {
        FieldRenderer.FieldMesh m = new FieldRenderer.FieldMesh();
        m.setSource(sgLikeDome(16), true);
        assertNotNull(m.dome);
        m.updateLod(0.5, 48, false);
        assertEquals(DomeMesh.RINGS[DomeMesh.RINGS.length - 1], m.lodLevel());
        m.updateLod(0.5, 48, true);
        assertEquals(DomeMesh.COLLAPSE_RINGS, m.lodLevel());
        assertEquals(0.5, m.pivotY, 1e-6, "scale pivot sits on the ground plane");
        assertEquals(0.5, m.minY, 1e-4, "base stays on the ground plane");
        FieldRenderer.FieldMesh hull = new FieldRenderer.FieldMesh();
        hull.setSource(box(6, 3, 4), true);
        assertNull(hull.dome);
        assertFalse(hull.pivotY == hull.minY);
    }

    @Test
    void lowGeometryCutsTheNearDomeAndRecoversTheFullLevelWhenDisabled() {
        FieldRenderer.FieldMesh m = new FieldRenderer.FieldMesh();
        m.setSource(sgLikeDome(16), true);
        m.updateLod(0.5, 48, false);
        int fullTriangles = m.count;

        m.updateLod(0.5, 48, false, true);
        assertEquals(16, m.lodLevel());
        assertTrue(m.count * 3 < fullTriangles, "cut more than two thirds of the near triangles");
        m.updateLod(0.5, 48, false, false);
        assertEquals(fullTriangles, m.count);
    }

    static MeshData sgLikeDome(double r) {
        int rings = 16, segs = 32;
        double[][][] grid = new double[rings + 1][segs][];
        for (int i = 0; i <= rings; i++) {
            double theta = Math.PI / 2 * i / rings;
            double h = Math.sin(theta) * r, y = 0.5 + Math.cos(theta) * r;
            for (int j = 0; j < segs; j++) {
                grid[i][j] = new double[]{q(0.5 + Math.cos(2 * Math.PI * j / segs) * h), q(y), q(0.5 + Math.sin(2 * Math.PI * j / segs) * h)};
            }
        }
        List<double[][]> tris = new ArrayList<>();
        for (int j = 0; j < segs; j++) {
            addOriented(tris, grid[0][0], grid[1][(j + 1) % segs], grid[1][j]);
        }
        for (int i = 2; i <= rings; i++) {
            for (int j = 0; j < segs; j++) {
                int j1 = (j + 1) % segs;
                addOriented(tris, grid[i - 1][j1], grid[i][j1], grid[i][j]);
                addOriented(tris, grid[i - 1][j1], grid[i][j], grid[i - 1][j]);
            }
        }
        return toMesh(tris, new double[]{0.5, 0.5, 0.5});
    }

    private static void addOriented(List<double[][]> out, double[] a, double[] b, double[] c) {
        double[] n = cross(sub(b, a), sub(c, a));
        if (dot(n, n) < 1e-12) {
            return;
        }
        double[] o = {(a[0] + b[0] + c[0]) / 3 - 0.5, (a[1] + b[1] + c[1]) / 3 - 0.5, (a[2] + b[2] + c[2]) / 3 - 0.5};
        out.add(dot(n, o) < 0 ? new double[][]{a, c, b} : new double[][]{a, b, c});
    }

    private static MeshData toMesh(List<double[][]> tris, double[] centre) {
        int n = tris.size();
        float[] px = new float[n * 3], py = new float[n * 3], pz = new float[n * 3], nx = new float[n], ny = new float[n], nz = new float[n];
        for (int t = 0; t < n; t++) {
            double[][] tri = tris.get(t);
            double[] f = cross(sub(tri[1], tri[0]), sub(tri[2], tri[0]));
            double l = Math.sqrt(dot(f, f));
            nx[t] = (float) (f[0] / l);
            ny[t] = (float) (f[1] / l);
            nz[t] = (float) (f[2] / l);
            for (int k = 0; k < 3; k++) {
                px[t * 3 + k] = (float) tri[k][0];
                py[t * 3 + k] = (float) tri[k][1];
                pz[t * 3 + k] = (float) tri[k][2];
            }
        }
        return FieldRenderer.FieldMesh.rawMesh(7, n, px, py, pz, nx, ny, nz);
    }

    private static MeshData scaled(MeshData m, double sx, double sy, double sz) {
        int n = m.count() * 3;
        float[] px = m.px().clone(), py = m.py().clone(), pz = m.pz().clone();
        for (int v = 0; v < n; v++) {
            px[v] = (float) (0.5 + (px[v] - 0.5) * sx);
            py[v] = (float) (0.5 + (py[v] - 0.5) * sy);
            pz[v] = (float) (0.5 + (pz[v] - 0.5) * sz);
        }
        return FieldRenderer.FieldMesh.rawMesh(7, m.count(), px, py, pz, m.nx(), m.ny(), m.nz());
    }

    private static MeshData jittered(MeshData m, double amount) {
        java.util.Random rnd = new java.util.Random(3);
        float[] px = m.px().clone(), py = m.py().clone(), pz = m.pz().clone();
        for (int v = 0; v < px.length; v++) {
            if (py[v] > 0.6) {
                px[v] += (float) ((rnd.nextDouble() - 0.5) * 2 * amount);
                pz[v] += (float) ((rnd.nextDouble() - 0.5) * 2 * amount);
            }
        }
        return FieldRenderer.FieldMesh.rawMesh(7, m.count(), px, py, pz, m.nx(), m.ny(), m.nz());
    }

    private static MeshData fullSphere(double r) {
        MeshData top = sgLikeDome(r);
        int n = top.count();
        float[] px = new float[n * 6], py = new float[n * 6], pz = new float[n * 6], nx = new float[n * 2], ny = new float[n * 2], nz = new float[n * 2];
        for (int v = 0; v < n * 3; v++) {
            px[v] = top.px()[v];
            py[v] = top.py()[v];
            pz[v] = top.pz()[v];
            px[n * 3 + v] = top.px()[v];
            py[n * 3 + v] = 1.0f - top.py()[v];
            pz[n * 3 + v] = top.pz()[v];
        }
        return FieldRenderer.FieldMesh.rawMesh(7, n * 2, px, py, pz, nx, ny, nz);
    }

    private static MeshData box(double hx, double hy, double hz) {
        List<double[][]> tris = new ArrayList<>();
        double[][] c = new double[8][];
        for (int i = 0; i < 8; i++) {
            c[i] = new double[]{0.5 + ((i & 1) == 0 ? -hx : hx), 0.5 + ((i & 2) == 0 ? 0 : 2 * hy), 0.5 + ((i & 4) == 0 ? -hz : hz)};
        }
        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
        for (int[] f : faces) {
            tris.add(new double[][]{c[f[0]], c[f[1]], c[f[2]]});
            tris.add(new double[][]{c[f[0]], c[f[2]], c[f[3]]});
        }
        return toMesh(tris, new double[]{0.5, 0.5 + hy, 0.5});
    }

    private static boolean isSameWinding(int[] t) {
        int a = t[0] % 3, b = t[1] % 3, c = t[2] % 3;
        return (b == (a + 1) % 3) && (c == (a + 2) % 3);
    }

    private static String near(int a, int b, int c) {
        return "near shell " + a + ", 40 blocks " + b + ", far " + c;
    }

    private static double q(double v) {
        return Math.round(v * 4096.0) / 4096.0;
    }

    private static long key(double[] p) {
        return FieldRenderer.FieldMesh.weldKey((float) p[0], (float) p[1], (float) p[2]);
    }

    private static double[] p(FieldRenderer.FieldMesh m, int v) {
        return new double[]{m.px[v], m.py[v], m.pz[v]};
    }

    private static double[] sub(double[] a, double[] b) {
        return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double dist(double[] a, double[] b) {
        return Math.sqrt(sq(a[0] - b[0]) + sq(a[1] - b[1]) + sq(a[2] - b[2]));
    }

    private static double sq(double v) {
        return v * v;
    }
}
