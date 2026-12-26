package com.en001.bulwark.shape;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TriangleGridSegmentTest {
    private static final double PAD = 0.05;

    private static List<HullCollisionSim.Tri> dome(double radius, int around, int up) {
        int count = around * up * 2;
        double[] p = new double[count * 9];
        int o = 0;
        for (int j = 0; j < up; j++) {
            for (int i = 0; i < around; i++) {
                double[] a = onDome(radius, i, j, around, up), b = onDome(radius, i + 1, j, around, up),
                        c = onDome(radius, i + 1, j + 1, around, up), d = onDome(radius, i, j + 1, around, up);
                for (double[] corner : new double[][]{a, b, c, a, c, d}) {
                    System.arraycopy(corner, 0, p, o, 3);
                    o += 3;
                }
            }
        }
        List<HullCollisionSim.Tri> out = new ArrayList<>(count);
        for (int t = 0; t < count; t++) {
            out.add(new HullCollisionSim.Tri(p, t));
        }
        return out;
    }

    private static double[] onDome(double r, int i, int j, int around, int up) {
        double yaw = 2 * Math.PI * i / around, pitch = 0.5 * Math.PI * j / up;
        return new double[]{r * Math.cos(pitch) * Math.cos(yaw), r * Math.sin(pitch), r * Math.cos(pitch) * Math.sin(yaw)};
    }

    private static List<double[][]> blast(double radius, double reach, long seed) {
        Random r = new Random(seed);
        double yaw = r.nextDouble() * 2 * Math.PI, pitch = 0.1 + r.nextDouble() * 0.5;
        double out = radius + 0.75;
        double[] c = {out * Math.cos(pitch) * Math.cos(yaw), out * Math.sin(pitch), out * Math.cos(pitch) * Math.sin(yaw)};
        List<double[][]> segments = new ArrayList<>();
        int n = (int) Math.ceil(reach);
        for (int x = -n; x <= n; x++) {
            for (int y = -n; y <= n; y++) {
                for (int z = -n; z <= n; z++) {
                    if (x * x + y * y + z * z <= reach * reach) {
                        segments.add(new double[][]{c, {Math.floor(c[0]) + x + 0.5, Math.floor(c[1]) + y + 0.5, Math.floor(c[2]) + z + 0.5}});
                    }
                }
            }
        }
        return segments;
    }

    private static Iterator<HullCollisionSim.Tri> segmentCandidates(List<HullCollisionSim.Tri> all, TriangleGrid grid, double[] a, double[] b) {
        TriangleGrid.Scratch s = TriangleGrid.scratch();
        int n = grid.querySegment(a[0], a[1], a[2], b[0], b[1], b[2], PAD, s);
        if (n == TriangleGrid.ALL) {
            return all.iterator();
        }
        List<HullCollisionSim.Tri> picked = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            if (i > 0) {
                assertTrue(s.out()[i] > s.out()[i - 1], "ascending and unique");
            }
            picked.add(all.get(s.out()[i]));
        }
        return picked.iterator();
    }

    private static int assertSameHits(List<HullCollisionSim.Tri> tris, List<double[][]> segments) {
        TriangleGrid grid = TriangleGrid.build(HullCollisionSim.bounds(tris), tris.size());
        int hits = 0;
        for (double[][] seg : segments) {
            HullCollisionSim.Box box = HullCollisionSim.queryBox(seg[0], seg[1], PAD);
            long plain = HullCollisionSim.clip(tris.iterator(), seg[0], seg[1], box, new long[1]);
            long picked = HullCollisionSim.clip(segmentCandidates(tris, grid, seg[0], seg[1]), seg[0], seg[1], box, new long[1]);
            assertEquals(plain, picked, () -> "segment " + java.util.Arrays.toString(seg[0]) + " -> " + java.util.Arrays.toString(seg[1]));
            if (plain >= 0) {
                hits++;
            }
        }
        return hits;
    }

    @Test
    void blastRaysAtADomeHitTheSameTriangles() {
        List<HullCollisionSim.Tri> tris = dome(20, 32, 20);
        int hits = 0;
        for (int seed = 0; seed < 6; seed++) {
            hits += assertSameHits(tris, blast(20, 12, seed));
        }
        assertTrue(hits > 1000, "the workload really crosses the shell: " + hits);
    }

    @Test
    void everyShipWorkloadHitsTheSameTriangles() {
        for (ShipFixtures.Ship s : ShipFixtures.all()) {
            HullSkinMesher.Mesh m = ShipFixtures.glued(s, 0, 1 << 20);
            List<HullCollisionSim.Tri> tris = HullCollisionSim.tris(m);
            if (tris.size() < TriangleGrid.MIN_TRIANGLES) {
                continue;
            }
            assertSameHits(tris, HullCollisionSim.projectiles(s, 600, 21).segments());
            assertSameHits(tris, HullCollisionSim.nearby(s, m, 600, 22).segments());
            List<double[][]> boom = HullCollisionSim.explosions(s, 1, 23).segments();
            assertSameHits(tris, boom);
        }
    }

    @Test
    void awkwardSegmentsHitTheSameTriangles() {
        List<HullCollisionSim.Tri> tris = dome(20, 32, 20);
        Random r = new Random(5);
        List<double[][]> segments = new ArrayList<>();
        for (int i = 0; i < 3000; i++) {
            double[] a = {r.nextInt(61) - 30 + (r.nextBoolean() ? 0 : 0.5), r.nextInt(31) - 5, r.nextInt(61) - 30};
            double[] b = a.clone();
            b[i % 3] += r.nextInt(81) - 40;
            segments.add(new double[][]{a, b});
            HullCollisionSim.Tri t = tris.get(r.nextInt(tris.size()));
            segments.add(new double[][]{{t.a[0] * 0.7, t.a[1] * 0.7, t.a[2] * 0.7}, {t.a[0] * 1.3, t.a[1] * 1.3, t.a[2] * 1.3}});
        }
        assertSameHits(tris, segments);
    }

    private static List<HullCollisionSim.Tri> shape(ShapeSpec spec) {
        ShapeMesh m = ShapeMesher.mesh(spec, ShapeServer.COLLISION_TRIANGLES, 1.0);
        double[] p = new double[m.count() * 9];
        for (int v = 0; v < m.count() * 3; v++) {
            p[v * 3] = m.px()[v];
            p[v * 3 + 1] = m.py()[v];
            p[v * 3 + 2] = m.pz()[v];
        }
        List<HullCollisionSim.Tri> out = new ArrayList<>(m.count());
        for (int t = 0; t < m.count(); t++) {
            out.add(new HullCollisionSim.Tri(p, t));
        }
        return out;
    }

    private static boolean big(List<HullCollisionSim.Tri> tris) {
        return TriangleGrid.build(HullCollisionSim.bounds(tris), tris.size()).big();
    }

    @Test
    void onlyLargeSparseShieldsCountAsBig() {
        assertTrue(big(shape(ShapeSpec.sphere(0, 0, 0, 44))), "a radius 44 sphere");
        assertTrue(big(shape(ShapeSpec.sphere(0, 0, 0, 96))));
        assertTrue(big(shape(ShapeSpec.dome(0, 0, 0, 64))));
        assertTrue(big(shape(ShapeSpec.roundedBox(0, 0, 0, 48, 24, 48, 3))));
        assertTrue(!big(shape(ShapeSpec.sphere(0, 0, 0, 16))), "an ordinary sphere");
        assertTrue(!big(shape(ShapeSpec.dome(0, 0, 0, 24))));
        assertTrue(!big(shape(ShapeSpec.wall(0, 0, 0, new double[]{0.6, 0, 0.8}, 32, 16))));
        for (ShipFixtures.Ship s : ShipFixtures.all()) {
            List<HullCollisionSim.Tri> tris = HullCollisionSim.tris(ShipFixtures.glued(s, 0, 1 << 20));
            if (tris.size() >= TriangleGrid.MIN_TRIANGLES) {
                assertTrue(!big(tris), s.name() + ": many small triangles stay on the ray lookup");
            }
        }
    }

    @Test
    void wideCellsPackedWithTrianglesAreNotBig() {
        double[] b = new double[300 * 6];
        for (int t = 0; t < 300; t++) {
            double x = t % 3 * 100;
            System.arraycopy(new double[]{x, 0, 0, x + 20, 0.5, 20}, 0, b, t * 6, 6);
        }
        TriangleGrid g = TriangleGrid.build(b, 300);
        assertTrue(g.cell() >= TriangleGrid.BIG_CELL, "cell " + g.cell());
        assertTrue(!g.big());
    }

    @Test
    void bigShieldsHitTheSameTriangles() {
        for (double radius : new double[]{64, 116}) {
            List<HullCollisionSim.Tri> tris = shape(ShapeSpec.dome(0, 0, 0, radius));
            assertTrue(big(tris), "radius " + radius);
            int hits = 0;
            for (int seed = 0; seed < 3; seed++) {
                hits += assertSameHits(tris, blast(radius, 12, seed));
            }
            assertTrue(hits > 100, "the workload really crosses the shell: " + hits);
        }
    }

    @Test
    void invalidAndDistantSegments() {
        List<HullCollisionSim.Tri> tris = dome(20, 32, 20);
        TriangleGrid grid = TriangleGrid.build(HullCollisionSim.bounds(tris), tris.size());
        TriangleGrid.Scratch s = TriangleGrid.scratch();
        assertEquals(TriangleGrid.ALL, grid.querySegment(Double.NaN, 0, 0, 1, 1, 1, PAD, s), "NaN: the caller uses the plain loop");
        assertEquals(TriangleGrid.ALL, grid.querySegment(0, 0, 0, 1, 1, 1, Double.POSITIVE_INFINITY, s));
        assertEquals(0, grid.querySegment(100, 100, 100, 200, 100, 100, PAD, s), "far from every triangle");
        assertEquals(0, grid.querySegment(0, 5, 0, 1, 5, 0, PAD, s), "inside the dome, away from the shell");
    }

    @Test
    @Tag("perf")
    void report() {
        for (int round = 0; round < 3; round++) {
            for (int reach : new int[]{6, 12, 20}) {
                for (double radius : new double[]{8, 20}) {
                    time(radius, reach, round == 2);
                }
            }
        }
    }

    private static void time(double radius, int reach, boolean print) {
        List<HullCollisionSim.Tri> tris = dome(radius, 32, 20);
        TriangleGrid grid = TriangleGrid.build(HullCollisionSim.bounds(tris), tris.size());
        List<double[][]> segments = new ArrayList<>();
        for (int seed = 0; seed < 4; seed++) {
            segments.addAll(blast(radius, reach, seed));
        }
        double[] best = {Double.MAX_VALUE, Double.MAX_VALUE};
        long[][] tests = {new long[1], new long[1]};
        long sink = 0;
        for (int pass = 0; pass < 12; pass++) {
            for (int mode = 0; mode < 2; mode++) {
                tests[mode][0] = 0;
                long t0 = System.nanoTime();
                for (double[][] seg : segments) {
                    HullCollisionSim.Box box = HullCollisionSim.queryBox(seg[0], seg[1], PAD);
                    Iterator<HullCollisionSim.Tri> it = mode == 0 ? HullCollisionSim.candidates(tris, grid, box)
                            : picked(tris, grid, seg[0], seg[1]);
                    sink += HullCollisionSim.clip(it, seg[0], seg[1], box, tests[mode]);
                }
                if (pass >= 4) {
                    best[mode] = Math.min(best[mode], (double) (System.nanoTime() - t0) / segments.size());
                }
            }
        }
        if (print) {
            System.out.printf(Locale.ROOT, "%n[segment-bench] dome radius %.0f, %d tris, %d rays up to %d blocks: box %.0f ns/ray (%.1f tests), segment %.0f ns/ray (%.1f tests), %.1fx%s%n",
                    radius, tris.size(), segments.size(), reach, best[0], (double) tests[0][0] / segments.size(), best[1],
                    (double) tests[1][0] / segments.size(), best[0] / best[1], sink == 42 ? " " : "");
        }
    }

    private static Iterator<HullCollisionSim.Tri> picked(List<HullCollisionSim.Tri> all, TriangleGrid grid, double[] a, double[] b) {
        TriangleGrid.Scratch s = TriangleGrid.scratch();
        int n = grid.querySegment(a[0], a[1], a[2], b[0], b[1], b[2], PAD, s);
        if (n == TriangleGrid.ALL) {
            return all.iterator();
        }
        int[] idx = s.out();
        return new Iterator<>() {
            int i;

            @Override
            public boolean hasNext() {
                return i < n;
            }

            @Override
            public HullCollisionSim.Tri next() {
                return all.get(idx[i++]);
            }
        };
    }
}
