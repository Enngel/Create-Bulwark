package com.en001.bulwark.shape;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullSkinBenchTest {
    private static final double SG_INFLATE = 0.25;

    @Test
    void theGridGivesTheSameHitsAsThePlainLoopOnEveryShip() {
        for (ShipFixtures.Ship s : ShipFixtures.all()) {
            HullSkinMesher.Mesh m = ShipFixtures.glued(s, 0, 1 << 20);
            assertNotNull(m, s.name());
            List<HullCollisionSim.Tri> tris = HullCollisionSim.tris(m);
            TriangleGrid grid = TriangleGrid.build(HullCollisionSim.bounds(tris), tris.size());
            if (tris.size() >= TriangleGrid.MIN_TRIANGLES) {
                assertNotNull(grid, s.name());
            }
            int hits = 0;
            for (HullCollisionSim.Workload w : List.of(HullCollisionSim.projectiles(s, 600, 1), HullCollisionSim.nearby(s, m, 600, 2),
                    HullCollisionSim.explosions(s, 2, 3))) {
                long[] a = new long[1], b = new long[1];
                for (double[][] seg : w.segments()) {
                    HullCollisionSim.Box q = HullCollisionSim.queryBox(seg[0], seg[1], SG_INFLATE);
                    long plain = HullCollisionSim.clip(tris.iterator(), seg[0], seg[1], q, a);
                    long indexed = HullCollisionSim.clip(HullCollisionSim.candidates(tris, grid, q), seg[0], seg[1], q, b);
                    assertEquals(plain, indexed, s.name() + " " + w.name());
                    hits += plain >= 0 ? 1 : 0;
                }
                if (grid != null) {
                    assertTrue(b[0] * 4 < a[0], s.name() + " " + w.name() + ": " + b[0] + " vs " + a[0] + " tests");
                }
            }
            assertTrue(hits > 0, s.name() + ": the workloads hit the skin");
        }
    }

    @Test
    void theCoarseSkinWrapsEveryBlockWithFewerTriangles() {
        ShipFixtures.Ship s = ShipFixtures.detailedShip(7);
        HullSkinMesher.Mesh exact = ShipFixtures.glued(s, 0, 1 << 20);
        HullSkinMesher.Mesh coarse = HullSkinMesher.coarseBlockFaces(s.x(), s.y(), s.z(), s.n(), 2, 0, 1 << 20);
        assertNotNull(coarse);
        assertTrue(coarse.triangles() * 2 < exact.triangles(), coarse.triangles() + " vs " + exact.triangles());
        assertEquals(2, coarse.step(), 1e-9, "marked as coarse");
        java.util.Set<Long> blocks = new java.util.HashSet<>();
        for (int i = 0; i < s.n(); i++) {
            blocks.add(((long) (s.x()[i] + 4096) << 26) | ((long) (s.y()[i] + 4096) << 13) | (s.z()[i] + 4096));
            for (int k = 0; k < 3; k++) {
                int v = k == 0 ? s.x()[i] : k == 1 ? s.y()[i] : s.z()[i];
                assertTrue(v >= coarse.bounds()[k] - 1e-9 && v + 1 <= coarse.bounds()[k + 3] + 1e-9, "every block inside the skin's bounds");
            }
        }
        double[] t = coarse.tris();
        for (int tri = 0; tri < coarse.triangles(); tri++) {
            double cx = (t[tri * 9] + t[tri * 9 + 3] + t[tri * 9 + 6]) / 3, cy = (t[tri * 9 + 1] + t[tri * 9 + 4] + t[tri * 9 + 7]) / 3,
                    cz = (t[tri * 9 + 2] + t[tri * 9 + 5] + t[tri * 9 + 8]) / 3;
            boolean inside = cx != Math.floor(cx) && cy != Math.floor(cy) && cz != Math.floor(cz)
                    && blocks.contains(((long) ((int) Math.floor(cx) + 4096) << 26) | ((long) ((int) Math.floor(cy) + 4096) << 13) | ((int) Math.floor(cz) + 4096));
            assertTrue(!inside, "triangle " + tri + " cuts into a block");
        }
    }

    @Test
    void gridEdgeCases() {
        assertEquals(null, TriangleGrid.build(new double[6 * 10], 10), "too few triangles: no index");
        double[] b = new double[TriangleGrid.MIN_TRIANGLES * 6];
        for (int t = 0; t < TriangleGrid.MIN_TRIANGLES; t++) {
            b[t * 6] = t;
            b[t * 6 + 3] = t + 1;
            b[t * 6 + 5] = 1;
        }
        TriangleGrid g = TriangleGrid.build(b, TriangleGrid.MIN_TRIANGLES);
        assertNotNull(g);
        TriangleGrid.Scratch s = TriangleGrid.scratch();
        int n = g.query(10, 0, 0, 10, 0, 0, s);
        assertTrue(n >= 2, "a point on a shared edge returns both neighbours");
        assertTrue(contains(s.out(), n, 9) && contains(s.out(), n, 10));
        for (int i = 1; i < n; i++) {
            assertTrue(s.out()[i - 1] < s.out()[i], "ascending, unique");
        }
        assertEquals(0, g.query(0, 5, 0, 1, 6, 1, s), "a box above every triangle");
        assertEquals(TriangleGrid.ALL, g.query(Double.NaN, 0, 0, 1, 1, 1, s), "NaN: the caller uses the plain loop");
        int giant = g.query(-1e9, -1e9, -1e9, 1e9, 1e9, 1e9, s);
        assertTrue(giant == TriangleGrid.ALL || giant == TriangleGrid.MIN_TRIANGLES, "a giant box returns everything or ALL");
        double[] bad = b.clone();
        bad[3] = Double.POSITIVE_INFINITY;
        assertEquals(null, TriangleGrid.build(bad, TriangleGrid.MIN_TRIANGLES), "non-finite bounds: no index");
    }

    private static boolean contains(int[] a, int n, int v) {
        for (int i = 0; i < n; i++) {
            if (a[i] == v) {
                return true;
            }
        }
        return false;
    }

    @Test
    @Tag("perf")
    void report() {
        StringBuilder out = new StringBuilder("\n[hull-bench] geometry (block faces merged; render offset 0.01, collision 0)\n");
        out.append(String.format(Locale.ROOT, "%-14s %7s %7s %7s %9s %9s %8s %8s %9s%n", "ship", "blocks", "faces", "tris",
                "area", "buildMs", "fit1500", "fit4000", "coarseTri"));
        for (ShipFixtures.Ship s : ShipFixtures.all()) {
            HullSkinMesher.Mesh m = ShipFixtures.glued(s, 0, 1 << 20);
            long best = Long.MAX_VALUE;
            for (int i = 0; i < 6; i++) {
                long t0 = System.nanoTime();
                HullSkinMesher.Solid solid = HullSkinMesher.Solid.of(s.x(), s.y(), s.z(), s.n());
                HullSkinMesher.blockFaces(solid, 0.01, 8192);
                HullSkinMesher.blockFaces(solid, 0, 4000);
                best = Math.min(best, System.nanoTime() - t0);
            }
            out.append(String.format(Locale.ROOT, "%-14s %7d %7d %7d %9.0f %9.2f %8s %8s %9d%n", s.name(), s.n(), ShipFixtures.exposedFaces(s),
                    m.triangles(), m.area(), best / 1e6, m.triangles() <= 1500 ? "yes" : "NO", m.triangles() <= 4000 ? "yes" : "NO",
                    coarseTriangles(s)));
        }
        out.append("\n[hull-bench] collision (box tests and ns per query; same hits checked)\n");
        out.append(String.format(Locale.ROOT, "%-14s %-11s %7s %9s %9s %9s %9s %9s %7s%n", "ship", "workload", "tris", "plainTst",
                "gridTst", "gridMax", "plainNs", "gridNs", "speedup"));
        for (ShipFixtures.Ship s : ShipFixtures.all()) {
            HullSkinMesher.Mesh m = ShipFixtures.glued(s, 0, 1 << 20);
            List<HullCollisionSim.Tri> tris = HullCollisionSim.tris(m);
            long g0 = System.nanoTime();
            TriangleGrid grid = TriangleGrid.build(HullCollisionSim.bounds(tris), tris.size());
            long gridBuild = System.nanoTime() - g0;
            for (HullCollisionSim.Workload w : List.of(HullCollisionSim.projectiles(s, 4000, 11), HullCollisionSim.nearby(s, m, 4000, 12),
                    HullCollisionSim.explosions(s, 8, 13))) {
                double[] plain = run(tris, null, w), indexed = run(tris, grid, w);
                long[] maxC = {0};
                for (double[][] seg : w.segments()) {
                    long[] c = {0};
                    HullCollisionSim.Box q = HullCollisionSim.queryBox(seg[0], seg[1], SG_INFLATE);
                    HullCollisionSim.clip(HullCollisionSim.candidates(tris, grid, q), seg[0], seg[1], q, c);
                    maxC[0] = Math.max(maxC[0], c[0]);
                }
                out.append(String.format(Locale.ROOT, "%-14s %-11s %7d %9.0f %9.1f %9d %9.0f %9.0f %6.1fx%n", s.name(), w.name(), tris.size(),
                        plain[0], indexed[0], maxC[0], plain[1], indexed[1], plain[1] / indexed[1]));
            }
            out.append(String.format(Locale.ROOT, "%-14s grid: cell %.2f, %d cells, %d entries, built in %.2f ms%n", s.name(),
                    grid == null ? 0 : grid.cell(), grid == null ? 0 : grid.cells(), grid == null ? 0 : grid.entries(), gridBuild / 1e6));
        }
        System.out.println(out);
    }

    private static double[] run(List<HullCollisionSim.Tri> tris, TriangleGrid grid, HullCollisionSim.Workload w) {
        double bestNs = Double.MAX_VALUE;
        long tests = 0;
        long sink = 0;
        for (int pass = 0; pass < 7; pass++) {
            long[] c = {0};
            long t0 = System.nanoTime();
            for (double[][] seg : w.segments()) {
                HullCollisionSim.Box q = HullCollisionSim.queryBox(seg[0], seg[1], SG_INFLATE);
                sink += HullCollisionSim.clip(grid == null ? tris.iterator() : HullCollisionSim.candidates(tris, grid, q), seg[0], seg[1], q, c);
            }
            long dt = System.nanoTime() - t0;
            if (pass >= 2) {
                bestNs = Math.min(bestNs, (double) dt / w.segments().size());
            }
            tests = c[0];
        }
        if (sink == 42) {
            System.out.print("");
        }
        return new double[]{(double) tests / w.segments().size(), bestNs};
    }

    private static int coarseTriangles(ShipFixtures.Ship s) {
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.List<int[]> l = new java.util.ArrayList<>();
        for (int i = 0; i < s.n(); i++) {
            int x = Math.floorDiv(s.x()[i], 2), y = Math.floorDiv(s.y()[i], 2), z = Math.floorDiv(s.z()[i], 2);
            if (seen.add(((long) (x + 4096) << 26) | ((long) (y + 4096) << 13) | (z + 4096))) {
                l.add(new int[]{x, y, z});
            }
        }
        int[] xs = new int[l.size()], ys = new int[l.size()], zs = new int[l.size()];
        for (int i = 0; i < l.size(); i++) {
            xs[i] = l.get(i)[0];
            ys[i] = l.get(i)[1];
            zs[i] = l.get(i)[2];
        }
        HullSkinMesher.Mesh m = HullSkinMesher.blockFaces(HullSkinMesher.Solid.of(xs, ys, zs, l.size()), 0, 1 << 20);
        return m == null ? -1 : m.triangles();
    }
}
