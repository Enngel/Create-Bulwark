package com.en001.bulwark.shape;

import java.util.Arrays;
import java.util.BitSet;

public final class Measure {
    private final int[] xs, ys, zs;
    private final int count;
    private final byte[] halfBlocks;
    private final BitSet fittings;
    private final BitSet clearance;
    private final BitSet structure;
    public final double minX, minY, minZ, maxX, maxY, maxZ;
    public final boolean truncated;

    public Measure(int[] xs, int[] ys, int[] zs, int count, boolean truncated) {
        this(xs, ys, zs, count, truncated, null);
    }

    Measure(int[] xs, int[] ys, int[] zs, int count, boolean truncated, byte[] halfBlocks) {
        this(xs, ys, zs, count, truncated, halfBlocks, null);
    }

    Measure(int[] xs, int[] ys, int[] zs, int count, boolean truncated, byte[] halfBlocks, BitSet fittings) {
        this(xs, ys, zs, count, truncated, halfBlocks, fittings, null, null);
    }

    Measure(int[] xs, int[] ys, int[] zs, int count, boolean truncated, byte[] halfBlocks,
            BitSet fittings, BitSet clearance, BitSet structure) {
        this.halfBlocks = halfBlocks;
        this.fittings = fittings;
        this.clearance = clearance;
        this.structure = structure;
        this.xs = xs;
        this.ys = ys;
        this.zs = zs;
        this.count = count;
        this.truncated = truncated;
        double a = Double.MAX_VALUE, b = Double.MAX_VALUE, c = Double.MAX_VALUE;
        double d = -Double.MAX_VALUE, e = -Double.MAX_VALUE, f = -Double.MAX_VALUE;
        for (int i = 0; i < count; i++) {
            a = Math.min(a, xs[i]);
            b = Math.min(b, ys[i]);
            c = Math.min(c, zs[i]);
            d = Math.max(d, xs[i] + 1);
            e = Math.max(e, ys[i] + 1);
            f = Math.max(f, zs[i] + 1);
        }
        if (count == 0) {
            a = b = c = 0;
            d = e = f = 1;
        }
        minX = a;
        minY = b;
        minZ = c;
        maxX = d;
        maxY = e;
        maxZ = f;
    }

    public static Measure box(int x0, int y0, int z0, int x1, int y1, int z1) {
        return new Measure(new int[]{x0, x1 - 1}, new int[]{y0, y1 - 1}, new int[]{z0, z1 - 1}, 2, true);
    }

    public int count() {
        return count;
    }

    boolean hasExactBlocks() {
        return !truncated && count > 0;
    }

    public int x(int i) {
        return xs[i];
    }

    public int y(int i) {
        return ys[i];
    }

    public int z(int i) {
        return zs[i];
    }

    byte[] halfBlocks() {
        return halfBlocks;
    }

    BitSet fittings() {
        return fittings;
    }

    BitSet clearance() {
        return clearance;
    }

    BitSet structure() {
        return structure;
    }

    public double centerX() {
        return (minX + maxX) / 2;
    }

    public double centerY() {
        return (minY + maxY) / 2;
    }

    public double centerZ() {
        return (minZ + maxZ) / 2;
    }

    public double sizeX() {
        return maxX - minX;
    }

    public double sizeY() {
        return maxY - minY;
    }

    public double sizeZ() {
        return maxZ - minZ;
    }

    public double coverage(ShapeSpec s) {
        if (count == 0) {
            return 1.0;
        }
        int in = 0;
        for (int i = 0; i < count; i++) {
            if (s.containsBlock(xs[i], ys[i], zs[i])) {
                in++;
            }
        }
        return (double) in / count;
    }

    public int[][] uncovered(ShapeSpec s, int max) {
        int[][] out = new int[max][];
        int n = 0;
        for (int i = 0; i < count && n < max; i++) {
            if (!s.containsBlock(xs[i], ys[i], zs[i])) {
                out[n++] = new int[]{xs[i], ys[i], zs[i]};
            }
        }
        return Arrays.copyOf(out, n);
    }

    public long fingerprint() {
        long h = count;
        for (int i = 0; i < count; i++) {
            long k = ((long) xs[i] * 73856093L) ^ ((long) ys[i] * 19349663L) ^ ((long) zs[i] * 83492791L);
            if (halfBlocks != null && (halfBlocks[i] & 255) != 255) {
                k ^= (halfBlocks[i] & 255L) * 0xD1B54A32D192ED03L;
            }
            if (fittings != null && fittings.get(i)) {
                k ^= 0x94D049BB133111EBL;
            }
            if (clearance != null && clearance.get(i)) {
                k ^= 0xBF58476D1CE4E5B9L;
            }
            if (structure != null && structure.get(i)) {
                k ^= 0xDB4F0B9175AE2165L;
            }
            h += k * 0x9E3779B97F4A7C15L ^ (k >>> 29);
        }
        return truncated ? ~h : h;
    }
}
