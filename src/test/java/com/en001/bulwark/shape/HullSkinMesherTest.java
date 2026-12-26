package com.en001.bulwark.shape;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullSkinMesherTest {
    private record Blocks(int[] x, int[] y, int[] z, int n) {
    }

    private static Blocks blocks(int[][] boxes) {
        List<int[]> l = new ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (int[] b : boxes) {
            for (int x = b[0]; x < b[3]; x++) {
                for (int y = b[1]; y < b[4]; y++) {
                    for (int z = b[2]; z < b[5]; z++) {
                        if (seen.add(((long) x << 40) ^ ((long) y << 20) ^ z)) {
                            l.add(new int[]{x, y, z});
                        }
                    }
                }
            }
        }
        int[] xs = new int[l.size()], ys = new int[l.size()], zs = new int[l.size()];
        for (int i = 0; i < l.size(); i++) {
            xs[i] = l.get(i)[0];
            ys[i] = l.get(i)[1];
            zs[i] = l.get(i)[2];
        }
        return new Blocks(xs, ys, zs, l.size());
    }

    private static Blocks plane() {
        return blocks(new int[][]{{0, 0, 0, 10, 2, 2}, {3, 1, -5, 6, 2, 7}, {8, 2, 0, 10, 4, 1}, {8, 1, -2, 10, 2, 4}});
    }

    private static HullSkinMesher.Mesh mesh(Blocks b, double offset, double step) {
        return HullSkinMesher.build(b.x, b.y, b.z, b.n, offset, 60000, step);
    }

    private static String key(double[] t, int o) {
        return Math.round(t[o] * 1e5) + "," + Math.round(t[o + 1] * 1e5) + "," + Math.round(t[o + 2] * 1e5);
    }

    @Test
    void theSkinIsClosedWithoutHolesEvenOnOneBlockWings() {
        HullSkinMesher.Mesh m = mesh(plane(), 0.25, 0.25);
        assertNotNull(m);
        Map<String, Integer> edges = new HashMap<>();
        for (int t = 0; t < m.triangles(); t++) {
            int o = t * 9;
            String[] v = {key(m.tris(), o), key(m.tris(), o + 3), key(m.tris(), o + 6)};
            for (int e = 0; e < 3; e++) {
                String a = v[e], b = v[(e + 1) % 3];
                String k = a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
                edges.merge(k, 1, Integer::sum);
            }
        }
        long open = edges.values().stream().filter(c -> c != 2).count();
        assertEquals(0, open, "every edge is shared by exactly two triangles (watertight)");
    }

    @Test
    void itSitsJustAboveTheBlocksAndNeverInsideThem() {
        Blocks b = plane();
        HullSkinMesher.Mesh m = mesh(b, 0.25, 0.25);
        HullSkinMesher.Solid s = HullSkinMesher.Solid.of(b.x, b.y, b.z, b.n);
        double worst = 0;
        for (int i = 0; i < m.triangles() * 3; i++) {
            double d = s.distance(m.tris()[i * 3], m.tris()[i * 3 + 1], m.tris()[i * 3 + 2], 3);
            assertTrue(d > 0, "a skin vertex is never inside a block");
            worst = Math.max(worst, Math.abs(d - m.offset()));
        }
        assertTrue(worst <= m.step(), "the skin follows the blocks within one grid step: " + worst);
        assertEquals(0.25, m.offset(), 1e-6, "super thin when the grid is fine enough");
    }

    @Test
    void partialRenderSkinFitsSlabsAtTheSameOffsetAndHonorsItsBudget() {
        Blocks b = blocks(new int[][]{{-3, 4, -2, -2, 5, -1}});
        HullSkinMesher.Solid solid = HullSkinMesher.Solid.of(b.x, b.y, b.z, b.n);
        byte[] slab = {(byte) 0x33};
        var detail = HullSkinMesher.partialBlockFaces(solid, b.x, b.y, b.z, b.n, slab, 0.004, 100);
        var full = HullSkinMesher.blockFaces(solid, 0.004, 100);

        assertNotNull(detail);
        assertNotNull(full);
        assertEquals(4.504, detail.bounds()[4], 1e-12);
        assertEquals(5.004, full.bounds()[4], 1e-12);
        assertEquals(-3.004, detail.bounds()[0], 1e-12);
        assertEquals(full.triangles(), detail.triangles());
        assertNull(HullSkinMesher.partialBlockFaces(solid, b.x, b.y, b.z, b.n, slab, 0.004, 10));
    }

    @Test
    void rotatingAPartialBlockChangesTheMeasuredMeshKey() {
        Blocks b = blocks(new int[][]{{0, 0, 0, 1, 1, 1}});
        var bottom = new Measure(b.x, b.y, b.z, b.n, false, new byte[]{0x33});
        var top = new Measure(b.x, b.y, b.z, b.n, false, new byte[]{(byte) 0xCC});
        var full = new Measure(b.x, b.y, b.z, b.n, false);
        var profiledFull = new Measure(b.x, b.y, b.z, b.n, false, new byte[]{(byte) 255});
        assertTrue(bottom.fingerprint() != top.fingerprint());
        assertEquals(full.fingerprint(), profiledFull.fingerprint());
    }

    @Test
    void normalsPointOutOfTheShip() {
        Blocks b = plane();
        HullSkinMesher.Mesh m = mesh(b, 0.25, 0.25);
        HullSkinMesher.Solid s = HullSkinMesher.Solid.of(b.x, b.y, b.z, b.n);
        int out = 0;
        for (int t = 0; t < m.triangles(); t++) {
            double[] p = m.tris();
            int o = t * 9;
            double ux = p[o + 3] - p[o], uy = p[o + 4] - p[o + 1], uz = p[o + 5] - p[o + 2];
            double wx = p[o + 6] - p[o], wy = p[o + 7] - p[o + 1], wz = p[o + 8] - p[o + 2];
            double nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
            double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
            double cx = (p[o] + p[o + 3] + p[o + 6]) / 3, cy = (p[o + 1] + p[o + 4] + p[o + 7]) / 3, cz = (p[o + 2] + p[o + 5] + p[o + 8]) / 3;
            double e = 0.1 / len;
            double outside = s.distance(cx + nx * e, cy + ny * e, cz + nz * e, 3);
            double inside = s.distance(cx - nx * e, cy - ny * e, cz - nz * e, 3);
            if (outside > inside) {
                out++;
            }
        }
        assertTrue(out >= m.triangles() * 0.99, out + " of " + m.triangles() + " face out");
    }

    @Test
    void aHollowCabinIsNotSkinnedInside() {
        List<int[]> walls = new ArrayList<>();
        Blocks full = blocks(new int[][]{{0, 0, 0, 7, 5, 7}});
        int[] xs = new int[full.n], ys = new int[full.n], zs = new int[full.n];
        int n = 0;
        for (int i = 0; i < full.n; i++) {
            boolean inner = full.x[i] >= 1 && full.x[i] <= 5 && full.y[i] >= 1 && full.y[i] <= 3 && full.z[i] >= 1 && full.z[i] <= 5;
            if (!inner) {
                xs[n] = full.x[i];
                ys[n] = full.y[i];
                zs[n] = full.z[i];
                n++;
            }
        }
        HullSkinMesher.Mesh hollow = HullSkinMesher.build(xs, ys, zs, n, 0.25, 60000, 0.25);
        HullSkinMesher.Mesh solid = HullSkinMesher.build(full.x, full.y, full.z, full.n, 0.25, 60000, 0.25);
        assertEquals(solid.triangles(), hollow.triangles(), "the cabin is filled: the same outer skin");
        assertEquals(solid.area(), hollow.area(), 1e-6);
    }

    @Test
    void theAreaIsCloseToTheGluedSurfaceAndMuchLessThanABubble() {
        Blocks b = blocks(new int[][]{{0, 0, 0, 10, 4, 6}});
        HullSkinMesher.Mesh m = mesh(b, 0.25, 0.25);
        double boxArea = 2 * (10 * 4 + 4 * 6 + 10 * 6);
        double offsetBox = 2 * (10.5 * 4.5 + 4.5 * 6.5 + 10.5 * 6.5);
        assertTrue(m.area() > boxArea && m.area() < offsetBox * 1.05, "area " + m.area());
    }

    @Test
    void aCoarserGridRaisesTheOffsetSoNothingIsSkipped() {
        HullSkinMesher.Mesh m = mesh(plane(), 0.25, 1.0);
        assertTrue(m.offset() >= 0.5, "offset " + m.offset());
    }

    @Test
    void closedAtEveryStepEvenWhenASampleFallsExactlyOnTheSkin() {
        Blocks b = blocks(new int[][]{{0, 0, 0, 12, 4, 6}});
        for (double step : new double[]{0.25, 0.3, 0.317, 0.35, 0.45, 0.6, 1.0}) {
            HullSkinMesher.Mesh m = HullSkinMesher.build(b.x, b.y, b.z, b.n, 0.25, 1_000_000, step);
            Map<String, Integer> edges = new HashMap<>();
            for (int t = 0; t < m.triangles(); t++) {
                int o = t * 9;
                String[] v = {key(m.tris(), o), key(m.tris(), o + 3), key(m.tris(), o + 6)};
                for (int e = 0; e < 3; e++) {
                    String x = v[e], y = v[(e + 1) % 3];
                    edges.merge(x.compareTo(y) < 0 ? x + "|" + y : y + "|" + x, 1, Integer::sum);
                }
            }
            assertEquals(0, edges.values().stream().filter(c -> c != 2).count(), "open edges at step " + step);
            double faces = 2 * (12 * 4 + 4 * 6 + 12 * 6);
            assertTrue(m.area() > faces * 0.95, "step " + step + ": area " + m.area());
        }
    }

    @Test
    void aBigShipStaysUnderTheSyncAndCollisionCapsAndIsStillClosed() {
        Blocks ship = blocks(new int[][]{{0, 0, 0, 60, 8, 16}, {10, 8, 3, 40, 14, 13}, {45, 8, 6, 50, 20, 10}});
        HullSkinMesher.Mesh render = HullSkinMesher.build(ship.x, ship.y, ship.z, ship.n, 0.25, 8000, 0.25);
        HullSkinMesher.Mesh collision = HullSkinMesher.build(ship.x, ship.y, ship.z, ship.n, 0.25, 1500, 0.5);
        assertTrue(render.triangles() <= 8000 && render.triangles() <= 8192, "render " + render.triangles());
        assertTrue(collision.triangles() <= 1500, "collision " + collision.triangles());
        for (HullSkinMesher.Mesh m : new HullSkinMesher.Mesh[]{render, collision}) {
            Map<String, Integer> edges = new HashMap<>();
            for (int t = 0; t < m.triangles(); t++) {
                int o = t * 9;
                String[] v = {key(m.tris(), o), key(m.tris(), o + 3), key(m.tris(), o + 6)};
                for (int e = 0; e < 3; e++) {
                    String x = v[e], y = v[(e + 1) % 3];
                    edges.merge(x.compareTo(y) < 0 ? x + "|" + y : y + "|" + x, 1, Integer::sum);
                }
            }
            assertEquals(0, edges.values().stream().filter(c -> c != 2).count(), "closed at step " + m.step());
        }
    }

    @Test
    void blockFaceSkinMergesFlatSurfacesAndKeepsTheExactHull() {
        Blocks box = blocks(new int[][]{{0, 0, 0, 10, 4, 6}});
        HullSkinMesher.Solid solid = HullSkinMesher.Solid.of(box.x, box.y, box.z, box.n);
        HullSkinMesher.Mesh render = HullSkinMesher.blockFaces(solid, 0.01, 100);
        HullSkinMesher.Mesh collision = HullSkinMesher.blockFaces(solid, 0, 100);

        assertNotNull(render);
        assertNotNull(collision);
        assertEquals(12, render.triangles(), "six planar faces should merge into six quads");
        assertEquals(248, collision.area(), 1e-9, "collision follows the exact block boundary");
        assertEquals(-0.01, render.bounds()[0], 1e-9);
        assertEquals(10.01, render.bounds()[3], 1e-9);
        assertEquals(0, collision.offset(), 1e-9);
        for (int t = 0; t < collision.triangles(); t++) {
            double[] p = collision.tris();
            int o = t * 9;
            double ux = p[o + 3] - p[o], uy = p[o + 4] - p[o + 1], uz = p[o + 5] - p[o + 2];
            double vx = p[o + 6] - p[o], vy = p[o + 7] - p[o + 1], vz = p[o + 8] - p[o + 2];
            double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
            double cx = (p[o] + p[o + 3] + p[o + 6]) / 3;
            double cy = (p[o + 1] + p[o + 4] + p[o + 7]) / 3;
            double cz = (p[o + 2] + p[o + 5] + p[o + 8]) / 3;
            assertTrue(solid.distance(cx + nx * 0.1 / len, cy + ny * 0.1 / len, cz + nz * 0.1 / len, 2)
                            > solid.distance(cx - nx * 0.1 / len, cy - ny * 0.1 / len, cz - nz * 0.1 / len, 2),
                    "collision faces must point outward");
        }
    }

    @Test
    void blockFaceSkinCoversTheExposedFacesWithoutDistanceFieldInflation() {
        Blocks b = plane();
        HullSkinMesher.Solid solid = HullSkinMesher.Solid.of(b.x, b.y, b.z, b.n);
        HullSkinMesher.Mesh mesh = HullSkinMesher.blockFaces(solid, 0, 30_000);

        assertNotNull(mesh);
        assertEquals(solid.exposedFaces(), mesh.area(), 1e-9);
        assertTrue(mesh.triangles() < solid.exposedFaces() * 2,
                "coplanar adjacent block faces should be merged before triangles are emitted");
        for (int i = 0; i < mesh.tris().length; i += 3) {
            assertEquals(0, solid.distance(mesh.tris()[i], mesh.tris()[i + 1], mesh.tris()[i + 2], 3), 1e-9,
                    "collision vertices stay on the block surface");
        }
    }

    private static final double CABIN_OUTSIDE = 2 * (7 * 5 + 7 * 7 + 7 * 5);

    @Test
    void sealingBridgesADoorSoTheRoomIsNotCoated() {
        ShipFixtures.Ship door = ShipFixtures.cabin(1, 2);
        HullSkinMesher.Mesh exact = ShipFixtures.glued(door, 0, 8192, 0);
        HullSkinMesher.Mesh sealed = ShipFixtures.glued(door, 0, 8192, 1);
        assertTrue(exact.area() > CABIN_OUTSIDE + 50, "without sealing the room's walls are coated: " + exact.area());
        assertEquals(CABIN_OUTSIDE, sealed.area(), 1e-9, "sealed: only the outside of the cabin");
        assertEquals(java.util.Arrays.toString(exact.bounds()), java.util.Arrays.toString(sealed.bounds()),
                "sealing never grows the skin past the blocks");
    }

    @Test
    void aWideOpeningStaysOpenUnlessTheSealIsWider() {
        ShipFixtures.Ship wide = ShipFixtures.cabin(3, 3);
        assertTrue(ShipFixtures.glued(wide, 0, 8192, 1).area() > CABIN_OUTSIDE + 50, "3 x 3 is wider than a seal of 1 bridges");
        assertEquals(CABIN_OUTSIDE, ShipFixtures.glued(wide, 0, 8192, 2).area(), 1e-9, "a seal of 2 bridges up to 4 blocks");
    }

    @Test
    void noSealKeepsTheExactSkin() {
        for (ShipFixtures.Ship ship : ShipFixtures.all()) {
            HullSkinMesher.Mesh before = ShipFixtures.glued(ship, 0.004, 8192);
            HullSkinMesher.Mesh none = ShipFixtures.glued(ship, 0.004, 8192, 0);
            assertEquals(before.triangles(), none.triangles(), ship.name());
            assertTrue(java.util.Arrays.equals(before.tris(), none.tris()), ship.name());
        }
    }

    @Test
    void sealingNeverCutsIntoABlockOrGrowsTheBounds() {
        for (ShipFixtures.Ship ship : ShipFixtures.all()) {
            HullSkinMesher.Solid exact = HullSkinMesher.Solid.of(ship.x(), ship.y(), ship.z(), ship.n());
            HullSkinMesher.Solid sealed = HullSkinMesher.Solid.of(ship.x(), ship.y(), ship.z(), ship.n(), 1);
            assertNotNull(sealed, ship.name());
            for (int i = 0; i < ship.n(); i++) {
                assertTrue(sealed.solid(ship.x()[i], ship.y()[i], ship.z()[i]), ship.name() + ": every block stays inside");
            }
            for (int x = exact.x0; x < exact.x0 + exact.nx; x++) {
                for (int y = exact.y0; y < exact.y0 + exact.ny; y++) {
                    for (int z = exact.z0; z < exact.z0 + exact.nz; z++) {
                        if (exact.solid(x, y, z)) {
                            assertTrue(sealed.solid(x, y, z), ship.name() + ": sealing only adds");
                        }
                    }
                }
            }
            assertEquals(java.util.Arrays.toString(ShipFixtures.glued(ship, 0, 8192, 0).bounds()),
                    java.util.Arrays.toString(ShipFixtures.glued(ship, 0, 8192, 1).bounds()), ship.name());
        }
    }

    @Test
    void theSlabAndCoarsePathsSealToo() {
        ShipFixtures.Ship door = ShipFixtures.cabin(1, 2);
        HullSkinMesher.Solid sealed = HullSkinMesher.Solid.of(door.x(), door.y(), door.z(), door.n(), 1);
        byte[] full = new byte[door.n()];
        java.util.Arrays.fill(full, (byte) 0xFF);
        HullSkinMesher.Mesh half = HullSkinMesher.partialBlockFaces(sealed, door.x(), door.y(), door.z(), door.n(), full, 0, 8192);
        assertNotNull(half);
        assertEquals(CABIN_OUTSIDE, half.area(), 1e-9, "full blocks on the half grid: the same sealed skin");
        HullSkinMesher.Mesh coarse = HullSkinMesher.coarseBlockFaces(door.x(), door.y(), door.z(), door.n(), 2, 0, 8192, 1);
        assertNotNull(coarse);
        double[] b = coarse.bounds();
        assertTrue(b[0] <= 0 && b[1] <= 0 && b[2] <= 0 && b[3] >= 7 && b[4] >= 5 && b[5] >= 7, "the coarse skin covers the cabin");
    }

    @Test
    void anEmptyShipHasNoSkin() {
        assertEquals(null, HullSkinMesher.build(new int[0], new int[0], new int[0], 0, 0.25, 1000, 0.25));
    }
}
