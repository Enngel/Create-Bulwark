package com.en001.bulwark.shape;

import java.util.Arrays;

public final class TriangleGrid {
    public static final int MIN_TRIANGLES = 256;
    static final double MIN_CELL = 1.0;
    static final int MAX_CELLS = 1 << 20;
    static final long MAX_ENTRIES = 4_000_000L;
    static final double BIG_CELL = 6.0;
    static final int BIG_MAX_PER_CELL = 10;
    static final int MAX_QUERY_CELLS = 4096;

    public static final int ALL = -1;

    private final int count;
    private final double ox, oy, oz, cell, inv;
    private final int nx, ny, nz;
    private final int[] start;
    private final int[] items;
    private final double[] bounds;
    private final boolean big;

    private TriangleGrid(int count, double ox, double oy, double oz, double cell, int nx, int ny, int nz,
                         int[] start, int[] items, double[] bounds) {
        this.bounds = bounds;
        this.count = count;
        int filled = 0;
        for (int c = 0; c + 1 < start.length; c++) {
            if (start[c + 1] > start[c]) {
                filled++;
            }
        }
        this.big = cell >= BIG_CELL && items.length <= (long) BIG_MAX_PER_CELL * filled;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.cell = cell;
        this.inv = 1.0 / cell;
        this.nx = nx;
        this.ny = ny;
        this.nz = nz;
        this.start = start;
        this.items = items;
    }

    public int count() {
        return count;
    }

    public boolean big() {
        return big;
    }

    public double cell() {
        return cell;
    }

    public int cells() {
        return nx * ny * nz;
    }

    public int entries() {
        return items.length;
    }

    public static TriangleGrid build(double[] bounds, int count) {
        if (count < MIN_TRIANGLES || bounds == null || bounds.length < count * 6) {
            return null;
        }
        double mnx = Double.MAX_VALUE, mny = Double.MAX_VALUE, mnz = Double.MAX_VALUE;
        double mxx = -Double.MAX_VALUE, mxy = -Double.MAX_VALUE, mxz = -Double.MAX_VALUE;
        double extent = 0;
        for (int t = 0; t < count; t++) {
            int o = t * 6;
            for (int k = 0; k < 6; k++) {
                if (!Double.isFinite(bounds[o + k])) {
                    return null;
                }
            }
            mnx = Math.min(mnx, bounds[o]);
            mny = Math.min(mny, bounds[o + 1]);
            mnz = Math.min(mnz, bounds[o + 2]);
            mxx = Math.max(mxx, bounds[o + 3]);
            mxy = Math.max(mxy, bounds[o + 4]);
            mxz = Math.max(mxz, bounds[o + 5]);
            extent += Math.max(bounds[o + 3] - bounds[o], Math.max(bounds[o + 4] - bounds[o + 1], bounds[o + 5] - bounds[o + 2]));
        }
        double cell = Math.max(MIN_CELL, Math.min(8.0, extent / count));
        for (int attempt = 0; attempt < 16; attempt++, cell *= 1.5) {
            long cx = (long) Math.floor((mxx - mnx) / cell) + 1;
            long cy = (long) Math.floor((mxy - mny) / cell) + 1;
            long cz = (long) Math.floor((mxz - mnz) / cell) + 1;
            if (cx * cy * cz > MAX_CELLS) {
                continue;
            }
            int gx = (int) cx, gy = (int) cy, gz = (int) cz;
            double inv = 1.0 / cell;
            int[] start = new int[gx * gy * gz + 1];
            long entries = 0;
            for (int t = 0; t < count; t++) {
                int o = t * 6;
                int x0 = clamp((int) Math.floor((bounds[o] - mnx) * inv), gx), x1 = clamp((int) Math.floor((bounds[o + 3] - mnx) * inv), gx);
                int y0 = clamp((int) Math.floor((bounds[o + 1] - mny) * inv), gy), y1 = clamp((int) Math.floor((bounds[o + 4] - mny) * inv), gy);
                int z0 = clamp((int) Math.floor((bounds[o + 2] - mnz) * inv), gz), z1 = clamp((int) Math.floor((bounds[o + 5] - mnz) * inv), gz);
                entries += (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
                if (entries > MAX_ENTRIES) {
                    break;
                }
                for (int x = x0; x <= x1; x++) {
                    for (int y = y0; y <= y1; y++) {
                        for (int z = z0; z <= z1; z++) {
                            start[(x * gy + y) * gz + z + 1]++;
                        }
                    }
                }
            }
            if (entries > MAX_ENTRIES) {
                continue;
            }
            for (int c = 0; c < gx * gy * gz; c++) {
                start[c + 1] += start[c];
            }
            int[] items = new int[(int) entries];
            int[] fill = Arrays.copyOf(start, start.length - 1);
            for (int t = 0; t < count; t++) {
                int o = t * 6;
                int x0 = clamp((int) Math.floor((bounds[o] - mnx) * inv), gx), x1 = clamp((int) Math.floor((bounds[o + 3] - mnx) * inv), gx);
                int y0 = clamp((int) Math.floor((bounds[o + 1] - mny) * inv), gy), y1 = clamp((int) Math.floor((bounds[o + 4] - mny) * inv), gy);
                int z0 = clamp((int) Math.floor((bounds[o + 2] - mnz) * inv), gz), z1 = clamp((int) Math.floor((bounds[o + 5] - mnz) * inv), gz);
                for (int x = x0; x <= x1; x++) {
                    for (int y = y0; y <= y1; y++) {
                        for (int z = z0; z <= z1; z++) {
                            items[fill[(x * gy + y) * gz + z]++] = t;
                        }
                    }
                }
            }
            return new TriangleGrid(count, mnx, mny, mnz, cell, gx, gy, gz, start, items, Arrays.copyOf(bounds, count * 6));
        }
        return null;
    }

    private static int clamp(int v, int n) {
        return v < 0 ? 0 : v >= n ? n - 1 : v;
    }

    public static final class Scratch {
        int[] stamp = new int[0];
        int epoch;
        int[] out = new int[256];
        final double[] range = new double[2];

        public int[] out() {
            return out;
        }
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);

    public static Scratch scratch() {
        return SCRATCH.get();
    }

    public int query(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, Scratch s) {
        if (!(Double.isFinite(minX) && Double.isFinite(minY) && Double.isFinite(minZ)
                && Double.isFinite(maxX) && Double.isFinite(maxY) && Double.isFinite(maxZ))) {
            return ALL;
        }
        double gx1 = ox + nx * cell, gy1 = oy + ny * cell, gz1 = oz + nz * cell;
        if (maxX < ox || maxY < oy || maxZ < oz || minX > gx1 || minY > gy1 || minZ > gz1) {
            return 0;
        }
        int x0 = clamp((int) Math.floor((minX - ox) * inv), nx), x1 = clamp((int) Math.floor((maxX - ox) * inv), nx);
        int y0 = clamp((int) Math.floor((minY - oy) * inv), ny), y1 = clamp((int) Math.floor((maxY - oy) * inv), ny);
        int z0 = clamp((int) Math.floor((minZ - oz) * inv), nz), z1 = clamp((int) Math.floor((maxZ - oz) * inv), nz);
        long span = (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
        if (span > MAX_QUERY_CELLS) {
            return ALL;
        }
        if (s.stamp.length < count) {
            s.stamp = new int[count];
            s.epoch = 0;
        }
        if (++s.epoch == Integer.MAX_VALUE) {
            Arrays.fill(s.stamp, 0);
            s.epoch = 1;
        }
        int epoch = s.epoch;
        int n = 0;
        int[] out = s.out;
        boolean sorted = true;
        int last = -1;
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                int row = (x * ny + y) * nz;
                for (int z = z0; z <= z1; z++) {
                    int c = row + z;
                    for (int e = start[c], end = start[c + 1]; e < end; e++) {
                        int t = items[e];
                        if (s.stamp[t] == epoch) {
                            continue;
                        }
                        s.stamp[t] = epoch;
                        if (n == out.length) {
                            out = Arrays.copyOf(out, out.length * 2);
                            s.out = out;
                        }
                        out[n++] = t;
                        if (t < last) {
                            sorted = false;
                        }
                        last = t;
                    }
                }
            }
        }
        if (!sorted) {
            Arrays.sort(out, 0, n);
        }
        return n;
    }

    public int querySegment(double ax, double ay, double az, double bx, double by, double bz, double pad, Scratch s) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        if (!(Double.isFinite(ax) && Double.isFinite(ay) && Double.isFinite(az)
                && Double.isFinite(dx) && Double.isFinite(dy) && Double.isFinite(dz) && Double.isFinite(pad) && pad >= 0)) {
            return ALL;
        }
        double lx = Math.min(ax, bx) - pad, ly = Math.min(ay, by) - pad, lz = Math.min(az, bz) - pad;
        double hx = Math.max(ax, bx) + pad, hy = Math.max(ay, by) + pad, hz = Math.max(az, bz) + pad;
        if (big) {
            return query(lx, ly, lz, hx, hy, hz, s);
        }
        double gx1 = ox + nx * cell, gy1 = oy + ny * cell, gz1 = oz + nz * cell;
        if (hx < ox || hy < oy || hz < oz || lx > gx1 || ly > gy1 || lz > gz1) {
            return 0;
        }
        double ix = 1 / dx, iy = 1 / dy, iz = 1 / dz;
        newVisit(s);
        int epoch = s.epoch;
        int n = 0;
        int[] out = s.out;
        boolean sorted = true;
        int last = -1;
        int visited = 0;
        double[] t = s.range;
        int x0 = cellOf(lx, ox, nx), x1 = cellOf(hx, ox, nx);
        for (int x = x0; x <= x1; x++) {
            t[0] = 0;
            t[1] = 1;
            if (!clip(ax, dx, ox + x * cell - pad, ox + (x + 1) * cell + pad, t)) {
                continue;
            }
            double xFrom = t[0], xTo = t[1];
            double ya = ay + dy * xFrom, yb = ay + dy * xTo;
            if (Math.max(ya, yb) + pad < oy || Math.min(ya, yb) - pad > gy1) {
                continue;
            }
            int y0 = cellOf(Math.min(ya, yb) - pad, oy, ny), y1 = cellOf(Math.max(ya, yb) + pad, oy, ny);
            for (int y = y0; y <= y1; y++) {
                t[0] = xFrom;
                t[1] = xTo;
                if (!clip(ay, dy, oy + y * cell - pad, oy + (y + 1) * cell + pad, t)) {
                    continue;
                }
                double za = az + dz * t[0], zb = az + dz * t[1];
                if (Math.max(za, zb) + pad < oz || Math.min(za, zb) - pad > gz1) {
                    continue;
                }
                int z0 = cellOf(Math.min(za, zb) - pad, oz, nz), z1 = cellOf(Math.max(za, zb) + pad, oz, nz);
                visited += z1 - z0 + 1;
                if (visited > MAX_QUERY_CELLS) {
                    return ALL;
                }
                int row = (x * ny + y) * nz;
                for (int z = z0; z <= z1; z++) {
                    int c = row + z;
                    for (int e = start[c], end = start[c + 1]; e < end; e++) {
                        int i = items[e];
                        if (s.stamp[i] == epoch) {
                            continue;
                        }
                        s.stamp[i] = epoch;
                        int o = i * 6;
                        if (bounds[o] > hx || bounds[o + 3] < lx || bounds[o + 1] > hy || bounds[o + 4] < ly || bounds[o + 2] > hz
                                || bounds[o + 5] < lz || !reaches(o, ax, ay, az, dx, dy, dz, ix, iy, iz, pad)) {
                            continue;
                        }
                        if (n == out.length) {
                            out = Arrays.copyOf(out, out.length * 2);
                            s.out = out;
                        }
                        out[n++] = i;
                        if (i < last) {
                            sorted = false;
                        }
                        last = i;
                    }
                }
            }
        }
        if (!sorted) {
            Arrays.sort(out, 0, n);
        }
        return n;
    }

    private void newVisit(Scratch s) {
        if (s.stamp.length < count) {
            s.stamp = new int[count];
            s.epoch = 0;
        }
        if (++s.epoch == Integer.MAX_VALUE) {
            Arrays.fill(s.stamp, 0);
            s.epoch = 1;
        }
    }

    private int cellOf(double v, double origin, int cells) {
        return clamp((int) Math.floor((v - origin) * inv), cells);
    }

    private boolean reaches(int o, double ax, double ay, double az, double dx, double dy, double dz,
                            double ix, double iy, double iz, double pad) {
        double from = 0, to = 1;
        if (Math.abs(dx) >= 1.0e-12) {
            double u = (bounds[o] - pad - ax) * ix, v = (bounds[o + 3] + pad - ax) * ix;
            from = Math.max(from, Math.min(u, v));
            to = Math.min(to, Math.max(u, v));
        }
        if (Math.abs(dy) >= 1.0e-12) {
            double u = (bounds[o + 1] - pad - ay) * iy, v = (bounds[o + 4] + pad - ay) * iy;
            from = Math.max(from, Math.min(u, v));
            to = Math.min(to, Math.max(u, v));
        }
        if (Math.abs(dz) >= 1.0e-12) {
            double u = (bounds[o + 2] - pad - az) * iz, v = (bounds[o + 5] + pad - az) * iz;
            from = Math.max(from, Math.min(u, v));
            to = Math.min(to, Math.max(u, v));
        }
        return from <= to;
    }

    private static boolean clip(double a, double d, double lo, double hi, double[] t) {
        if (Math.abs(d) < 1.0e-12) {
            return a >= lo && a <= hi;
        }
        double u = (lo - a) / d, v = (hi - a) / d;
        if (u > v) {
            double w = u;
            u = v;
            v = w;
        }
        if (u > t[0]) {
            t[0] = u;
        }
        if (v < t[1]) {
            t[1] = v;
        }
        return t[0] <= t[1];
    }
}
