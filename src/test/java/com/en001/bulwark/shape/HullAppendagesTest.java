package com.en001.bulwark.shape;

import org.junit.jupiter.api.Test;

import java.util.BitSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HullAppendagesTest {
    private static final int FAR = 1 << 20;

    private static final class Blocks {
        final Set<Long> set = new LinkedHashSet<>();
        final Set<Long> fittings = new HashSet<>();

        Blocks fitting(int x, int y, int z) {
            fittings.add(key(x, y, z));
            return add(x, y, z);
        }

        BitSet bits() {
            BitSet b = new BitSet();
            int i = 0;
            for (long k : set) {
                if (fittings.contains(k)) {
                    b.set(i);
                }
                i++;
            }
            return b;
        }

        Blocks box(int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int x = x0; x < x1; x++) {
                for (int y = y0; y < y1; y++) {
                    for (int z = z0; z < z1; z++) {
                        set.add(key(x, y, z));
                    }
                }
            }
            return this;
        }

        Blocks add(int x, int y, int z) {
            return box(x, y, z, x + 1, y + 1, z + 1);
        }

        int[][] arrays() {
            int[][] a = new int[3][set.size()];
            int i = 0;
            for (long k : set) {
                a[0][i] = x(k);
                a[1][i] = y(k);
                a[2][i] = z(k);
                i++;
            }
            return a;
        }

        Set<Long> dropped(int gx, int gy, int gz) {
            int[][] a = arrays();
            int[] keep = HullAppendages.hull(a[0], a[1], a[2], set.size(), bits(), gx, gy, gz);
            Set<Long> out = new HashSet<>(set);
            if (keep == null) {
                out.clear();
                return out;
            }
            for (int i : keep) {
                out.remove(key(a[0][i], a[1][i], a[2][i]));
            }
            return out;
        }

        Set<Long> dropped() {
            return dropped(FAR, FAR, FAR);
        }
    }

    static long key(int x, int y, int z) {
        return ((long) (x + 4096) << 26) | ((long) (y + 4096) << 13) | (z + 4096);
    }

    static int x(long k) {
        return (int) (k >> 26) - 4096;
    }

    static int y(long k) {
        return (int) ((k >> 13) & 8191) - 4096;
    }

    static int z(long k) {
        return (int) (k & 8191) - 4096;
    }

    private static Blocks body() {
        return new Blocks().box(0, 0, 0, 8, 4, 6);
    }

    @Test
    void taggedDrillBankLeavesAnIntactShieldOnTheBackingPlate() {
        Blocks blocks = body().box(8, 1, 2, 9, 3, 5);
        int[][] a = blocks.arrays();
        int body = 8 * 4 * 6;
        BitSet clearance = new BitSet();
        clearance.set(body, body + 6);
        int[] keep = HullAppendages.hull(a[0], a[1], a[2], body + 6, null, clearance, null, 0, 0, 0);
        assertNotNull(keep);
        assertEquals(body, keep.length);
        HullSkinMesher.Solid hull = HullSkinMesher.Solid.of(HullAppendages.pick(a[0], keep),
                HullAppendages.pick(a[1], keep), HullAppendages.pick(a[2], keep), keep.length);
        assertNotNull(hull);
        assertTrue(hull.solid(7, 1, 3));
        assertEquals(2 * (8 * 4 + 8 * 6 + 4 * 6), HullSkinMesher.blockFaces(hull, 0, 8000).area(), 1e-6);
    }

    @Test
    void embeddedWorkingPartsCannotCutThroughTheCabinWall() {
        Blocks cabin = new Blocks();
        BitSet clearance = new BitSet();
        for (int x = 0; x < 6; x++) {
            for (int y = 0; y < 5; y++) {
                for (int z = 0; z < 5; z++) {
                    if (x == 0 || x == 5 || y == 0 || y == 4 || z == 0 || z == 4) {
                        if (x == 5 && y > 0 && y < 4 && z > 0 && z < 4) {
                            clearance.set(cabin.set.size());
                        }
                        cabin.add(x, y, z);
                    }
                }
            }
        }
        int[][] a = cabin.arrays();
        assertNull(HullAppendages.hull(a[0], a[1], a[2], cabin.set.size(), null, clearance, null, 0, 0, 0));
    }

    @Test
    void structuralOverrideAndGeneratorWinAndChangingTagsInvalidatesTheSkin() {
        Blocks blocks = body().add(1, 4, 1).add(5, 4, 4).add(7, 4, 3);
        int[][] a = blocks.arrays();
        int n = blocks.set.size();
        BitSet clearance = new BitSet(), fixed = new BitSet();
        clearance.set(n - 3, n);
        fixed.set(n - 2);
        int[] keep = HullAppendages.hull(a[0], a[1], a[2], n, null, clearance, fixed, 1, 4, 1);
        assertNotNull(keep);
        assertEquals(n - 1, keep.length);
        assertEquals(n - 2, keep[keep.length - 1]);
        var tagged = new Measure(a[0], a[1], a[2], n, false, null, null, clearance, fixed);
        var standard = new Measure(a[0], a[1], a[2], n, false);
        var overridden = new Measure(a[0], a[1], a[2], n, false, null, null, clearance, null);
        org.junit.jupiter.api.Assertions.assertNotEquals(standard.fingerprint(), overridden.fingerprint());
        org.junit.jupiter.api.Assertions.assertNotEquals(tagged.fingerprint(), overridden.fingerprint());
    }

    @Test
    void solidHullAloneIsWrappedWhole() {
        int[][] a = body().arrays();
        assertNull(HullAppendages.hull(a[0], a[1], a[2], 8 * 4 * 6, null, FAR, FAR, FAR));
    }

    @Test
    void antennaAndBarrelStickOut() {
        Blocks b = body();
        for (int y = 4; y < 9; y++) {
            b.add(3, y, 2);
        }
        for (int x = 8; x < 12; x++) {
            b.add(x, 1, 3);
        }
        Set<Long> d = b.dropped();
        assertEquals(9, d.size());
        assertTrue(d.contains(key(3, 8, 2)) && d.contains(key(3, 4, 2)));
        assertTrue(d.contains(key(8, 1, 3)) && d.contains(key(11, 1, 3)));
    }

    @Test
    void loneWheelMountsStickOut() {
        Blocks b = body();
        b.fitting(0, -1, 0).fitting(7, -1, 0).fitting(0, -1, 5).fitting(7, -1, 5).fitting(-1, 1, 2);
        assertEquals(5, b.dropped().size());
    }

    @Test
    void lonePlainBlockIsAStaircaseStep() {
        Blocks b = body();
        b.add(-1, 1, 2);
        b.add(3, 4, 2).add(3, 5, 2);
        assertEquals(Set.of(key(3, 4, 2), key(3, 5, 2)), b.dropped());
    }

    @Test
    void oneBlockThickWingsAndFinsAreHull() {
        Blocks b = new Blocks().box(0, 0, 0, 10, 2, 2);
        b.box(3, 1, -6, 6, 2, 8);
        b.box(8, 2, 0, 10, 4, 1);
        assertTrue(b.dropped().isEmpty());
    }

    @Test
    void rowsOnTheHullAndLowWallsAreHull() {
        Blocks b = body();
        b.add(2, 4, 2).add(3, 4, 2);
        b.box(0, 4, 0, 8, 5, 1);
        assertTrue(b.dropped().isEmpty());
    }

    @Test
    void openBoatKeepsItsGunwales() {
        Blocks b = new Blocks().box(0, 0, 0, 12, 1, 7);
        b.box(0, 1, 0, 12, 3, 1).box(0, 1, 6, 12, 3, 7);
        b.box(0, 1, 0, 1, 3, 7).box(11, 1, 0, 12, 3, 7);
        b.fitting(5, 1, 3);
        Set<Long> d = b.dropped();
        assertEquals(Set.of(key(5, 1, 3)), d);
    }

    @Test
    void enclosedFittingsCountAsHull() {
        Blocks b = new Blocks();
        for (int x = 0; x < 7; x++) {
            for (int y = 0; y < 5; y++) {
                for (int z = 0; z < 7; z++) {
                    if (x == 0 || x == 6 || y == 0 || y == 4 || z == 0 || z == 6) {
                        b.add(x, y, z);
                    }
                }
            }
        }
        b.add(3, 1, 3).add(3, 2, 3);
        assertTrue(b.dropped().isEmpty());
    }

    @Test
    void generatorIsAlwaysWrapped() {
        Blocks b = body();
        b.fitting(3, 4, 2);
        b.fitting(6, 4, 4);
        Set<Long> d = b.dropped(3, 4, 2);
        assertEquals(Set.of(key(6, 4, 4)), d);
    }

    @Test
    void allThinShipIsWrappedWhole() {
        Blocks b = new Blocks();
        for (int x = 0; x < 30; x++) {
            b.add(x, 0, 0);
        }
        b.box(0, 0, 0, 2, 2, 1);
        assertTrue(b.dropped().isEmpty());
    }

    @Test
    void largeShipLosesExactlyItsMastsYardsRailsAndGuns() {
        ShipFixtures.Ship s = ShipFixtures.largeShip();
        BitSet fittings = new BitSet();
        for (int i = 0; i < s.n(); i++) {
            if (rail(s.x()[i], s.y()[i], s.z()[i]) || gunBlock(s.x()[i], s.y()[i], s.z()[i])) {
                fittings.set(i);
            }
        }
        int[] keep = HullAppendages.hull(s.x(), s.y(), s.z(), s.n(), fittings, FAR, FAR, FAR);
        assertNotNull(keep);
        Set<Long> kept = new HashSet<>();
        for (int i : keep) {
            kept.add(key(s.x()[i], s.y()[i], s.z()[i]));
        }
        int dropped = 0;
        for (int i = 0; i < s.n(); i++) {
            int x = s.x()[i], y = s.y()[i], z = s.z()[i];
            boolean mast = (x == 20 || x == 32) && y >= 9 && (z == 0 || y == 20);
            boolean rail = rail(x, y, z);
            boolean gun = gunBlock(x, y, z) && Math.abs(z) > Math.floor(halfWidth(x) * Math.sqrt(7 / 8.0));
            boolean bump = x == 40 && y == 8 && Math.abs(z) == 7;
            boolean appendage = mast || rail || gun || bump;
            assertEquals(!appendage, kept.contains(key(x, y, z)), "block " + x + " " + y + " " + z);
            if (appendage) {
                dropped++;
            }
        }
        assertEquals(s.n() - keep.length, dropped);
        assertEquals(2 * 26 + 58 + 20 + 2, dropped);
    }

    @Test
    void planesAndCabinsKeepEveryBlock() {
        for (ShipFixtures.Ship s : new ShipFixtures.Ship[]{ShipFixtures.smallPlane(), ShipFixtures.mediumPlane(),
                ShipFixtures.cabin(1, 2), ShipFixtures.cabin(3, 3)}) {
            assertNull(HullAppendages.hull(s.x(), s.y(), s.z(), s.n(), null, FAR, FAR, FAR), s.name());
        }
    }

    @Test
    void wrappedSkinStillClosesAroundTheHull() {
        ShipFixtures.Ship s = ShipFixtures.largeShip();
        int[] keep = HullAppendages.hull(s.x(), s.y(), s.z(), s.n(), null, FAR, FAR, FAR);
        int[] xs = HullAppendages.pick(s.x(), keep), ys = HullAppendages.pick(s.y(), keep), zs = HullAppendages.pick(s.z(), keep);
        HullSkinMesher.Mesh all = HullSkinMesher.blockFaces(HullSkinMesher.Solid.of(s.x(), s.y(), s.z(), s.n()), 0, 8000);
        HullSkinMesher.Mesh hull = HullSkinMesher.blockFaces(HullSkinMesher.Solid.of(xs, ys, zs, keep.length), 0, 8000);
        assertNotNull(all);
        assertNotNull(hull);
        assertTrue(hull.triangles() < all.triangles(), hull.triangles() + " vs " + all.triangles());
        assertTrue(hull.area() < all.area());
        assertTrue(hull.bounds()[4] <= 18.0, "the masts (up to 25) no longer raise the skin: top " + hull.bounds()[4]);
    }

    private static boolean gunBlock(int x, int y, int z) {
        return y == 6 && (x == 14 || x == 20 || x == 26 || x == 32 || x == 38 || x == 44)
                && Math.abs(z) > Math.floor(halfWidth(x) * Math.sqrt(6 / 8.0));
    }

    private static boolean rail(int x, int y, int z) {
        return y == 9 && x % 2 == 0 && x >= 4 && x < 62 && Math.abs(z) == (int) Math.floor(halfWidth(x));
    }

    private static double halfWidth(int x) {
        double u = (x - 40) / 40.0;
        return 7.0 * Math.sqrt(Math.max(0, 1 - u * u));
    }
}
