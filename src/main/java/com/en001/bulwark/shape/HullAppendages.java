package com.en001.bulwark.shape;

import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.Set;

final class HullAppendages {
    static final int MIN_HULL = 8;

    private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private HullAppendages() {
    }

    static int[] hull(int[] xs, int[] ys, int[] zs, int count, BitSet fittings, int keepX, int keepY, int keepZ) {
        return hull(xs, ys, zs, count, fittings, null, null, keepX, keepY, keepZ);
    }

    static int[] hull(int[] xs, int[] ys, int[] zs, int count, BitSet fittings, BitSet clearance, BitSet structure,
                      int keepX, int keepY, int keepZ) {
        if (count <= 0) {
            return null;
        }
        HullSkinMesher.Solid solid = HullSkinMesher.Solid.of(xs, ys, zs, count);
        if (solid == null) {
            return null;
        }
        BitSet exposed = new BitSet();
        if (clearance != null && !clearance.isEmpty()) {
            BitSet mounts = new BitSet();
            BitSet equipment = new BitSet();
            for (int i = 0; i < count; i++) {
                boolean fixed = (structure != null && structure.get(i)) || xs[i] == keepX && ys[i] == keepY && zs[i] == keepZ;
                BitSet cells = clearance.get(i) && !fixed ? equipment : mounts;
                cells.set(solid.idx(xs[i] - solid.x0, ys[i] - solid.y0, zs[i] - solid.z0));
            }
            for (int i = clearance.nextSetBit(0); i >= 0 && i < count; i = clearance.nextSetBit(i + 1)) {
                if (exposedEquipment(solid, mounts, equipment, xs[i], ys[i], zs[i])) {
                    exposed.set(i);
                }
            }
        }
        boolean[] inHull = new boolean[count];
        Set<Long> thin = new HashSet<>();
        int hull = 0;
        for (int i = 0; i < count; i++) {
            inHull[i] = !exposed.get(i) && inSquare(solid, xs[i], ys[i], zs[i]);
            if (inHull[i]) {
                hull++;
            } else {
                thin.add(key(xs[i], ys[i], zs[i]));
            }
        }
        if (thin.isEmpty() || hull < MIN_HULL) {
            return null;
        }
        int[] kept = new int[count];
        int n = 0;
        for (int i = 0; i < count; i++) {
            boolean generator = xs[i] == keepX && ys[i] == keepY && zs[i] == keepZ;
            boolean fixed = structure != null && structure.get(i) || clearance != null && clearance.get(i) && !exposed.get(i);
            boolean step = !inHull[i] && !exposed.get(i) && (fittings == null || !fittings.get(i))
                    && loneOnHull(solid, thin, xs[i], ys[i], zs[i]);
            if (inHull[i] || generator || fixed || step) {
                kept[n++] = i;
            }
        }
        return n == count ? null : Arrays.copyOf(kept, n);
    }

    private static boolean exposedEquipment(HullSkinMesher.Solid s, BitSet mounts, BitSet equipment, int x, int y, int z) {
        if (!equipment.get(s.idx(x - s.x0, y - s.y0, z - s.z0))) {
            return false;
        }
        boolean outside = false;
        int supports = 0;
        for (int[] f : FACES) {
            int nx = x + f[0], ny = y + f[1], nz = z + f[2];
            if (!s.solid(nx, ny, nz)) {
                outside = true;
                continue;
            }
            int cell = s.idx(nx - s.x0, ny - s.y0, nz - s.z0);
            if (!equipment.get(cell) && (!mounts.get(cell) || ++supports > 1)) {
                return false;
            }
        }
        return outside;
    }

    static boolean inSquare(HullSkinMesher.Solid s, int x, int y, int z) {
        for (int a = -1; a <= 0; a++) {
            for (int b = -1; b <= 0; b++) {
                if (s.solid(x, y + a, z + b) && s.solid(x, y + a + 1, z + b)
                        && s.solid(x, y + a, z + b + 1) && s.solid(x, y + a + 1, z + b + 1)) {
                    return true;
                }
                if (s.solid(x + a, y, z + b) && s.solid(x + a + 1, y, z + b)
                        && s.solid(x + a, y, z + b + 1) && s.solid(x + a + 1, y, z + b + 1)) {
                    return true;
                }
                if (s.solid(x + a, y + b, z) && s.solid(x + a + 1, y + b, z)
                        && s.solid(x + a, y + b + 1, z) && s.solid(x + a + 1, y + b + 1, z)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean loneOnHull(HullSkinMesher.Solid s, Set<Long> thin, int x, int y, int z) {
        boolean touchesHull = false;
        for (int[] f : FACES) {
            int nx = x + f[0], ny = y + f[1], nz = z + f[2];
            if (!s.solid(nx, ny, nz)) {
                continue;
            }
            if (thin.contains(key(nx, ny, nz))) {
                return false;
            }
            touchesHull = true;
        }
        return touchesHull;
    }

    private static long key(int x, int y, int z) {
        return ((long) x << 42) ^ ((long) (y & 0x1FFFFF) << 21) ^ (z & 0x1FFFFF);
    }

    static int[] pick(int[] values, int[] indices) {
        int[] out = new int[indices.length];
        for (int i = 0; i < indices.length; i++) {
            out[i] = values[indices[i]];
        }
        return out;
    }

    static byte[] pick(byte[] values, int[] indices) {
        if (values == null) {
            return null;
        }
        byte[] out = new byte[indices.length];
        for (int i = 0; i < indices.length; i++) {
            out[i] = values[indices[i]];
        }
        return out;
    }
}
