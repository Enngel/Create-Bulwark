package com.en001.bulwark.shape;

import java.util.Arrays;

public final class HullSkinMesher {
    static final long MAX_SAMPLES = 8_000_000L;

    public record Mesh(double[] tris, int triangles, double area, double[] bounds, double step, double offset) {
    }

    private HullSkinMesher() {
    }

    public static Mesh build(int[] xs, int[] ys, int[] zs, int count, double offset, int maxTris, double minStep) {
        if (count <= 0) {
            return null;
        }
        Solid solid = Solid.of(xs, ys, zs, count);
        if (solid == null) {
            return null;
        }
        double area = solid.exposedFaces() * 1.1;
        double h = Math.max(Math.max(0.05, minStep), 0.85 * Math.sqrt(2.0 * area / Math.max(1, maxTris)));
        for (int attempt = 0; attempt < 12; attempt++) {
            double d = Math.max(offset, h * 0.5 + 1.0e-3);
            Mesh m = surfaceNets(solid, d, h, maxTris);
            if (m != null && m.triangles() <= maxTris) {
                return m;
            }
            h *= 1.1;
        }
        return null;
    }

    static final class Solid {
        static final long MAX_SEALED_CELLS = 16_000_000L;
        final int x0, y0, z0, nx, ny, nz;
        final int seal;
        final boolean[] cell;

        private Solid(int x0, int y0, int z0, int nx, int ny, int nz, int seal) {
            this.x0 = x0;
            this.y0 = y0;
            this.z0 = z0;
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;
            this.seal = seal;
            this.cell = new boolean[nx * ny * nz];
        }

        static Solid of(int[] xs, int[] ys, int[] zs, int count) {
            return of(xs, ys, zs, count, 0);
        }

        static Solid of(int[] xs, int[] ys, int[] zs, int count, int seal) {
            int mnx = Integer.MAX_VALUE, mny = Integer.MAX_VALUE, mnz = Integer.MAX_VALUE;
            int mxx = Integer.MIN_VALUE, mxy = Integer.MIN_VALUE, mxz = Integer.MIN_VALUE;
            for (int i = 0; i < count; i++) {
                mnx = Math.min(mnx, xs[i]);
                mny = Math.min(mny, ys[i]);
                mnz = Math.min(mnz, zs[i]);
                mxx = Math.max(mxx, xs[i]);
                mxy = Math.max(mxy, ys[i]);
                mxz = Math.max(mxz, zs[i]);
            }
            int margin = 2 + Math.max(0, seal);
            long nx = (long) mxx - mnx + 1 + 2L * margin, ny = (long) mxy - mny + 1 + 2L * margin,
                    nz = (long) mxz - mnz + 1 + 2L * margin;
            if (nx * ny * nz > (seal > 0 ? MAX_SEALED_CELLS : 40_000_000L)) {
                return null;
            }
            Solid s = new Solid(mnx - margin, mny - margin, mnz - margin, (int) nx, (int) ny, (int) nz, Math.max(0, seal));
            for (int i = 0; i < count; i++) {
                s.cell[s.idx(xs[i] - s.x0, ys[i] - s.y0, zs[i] - s.z0)] = true;
            }
            s.close(s.seal);
            s.fillInterior();
            return s;
        }

        void close(int r) {
            if (r <= 0) {
                return;
            }
            boolean[] original = cell.clone();
            boolean[] tmp = new boolean[cell.length];
            boolean[] a = cell, b = tmp;
            for (int pass = 0; pass < 6; pass++) {
                spread(a, b, pass % 3, r, pass < 3);
                boolean[] swap = a;
                a = b;
                b = swap;
            }
            if (a != cell) {
                System.arraycopy(a, 0, cell, 0, cell.length);
            }
            for (int i = 0; i < cell.length; i++) {
                cell[i] |= original[i];
            }
        }

        private void spread(boolean[] in, boolean[] out, int axis, int r, boolean dilate) {
            int len = axis == 0 ? nx : axis == 1 ? ny : nz;
            int stride = axis == 0 ? ny * nz : axis == 1 ? nz : 1;
            int linesA = axis == 0 ? ny : nx, linesB = axis == 2 ? ny : nz;
            for (int la = 0; la < linesA; la++) {
                for (int lb = 0; lb < linesB; lb++) {
                    int base = axis == 0 ? idx(0, la, lb) : axis == 1 ? idx(la, 0, lb) : idx(la, lb, 0);
                    int solid = 0;
                    for (int k = 0; k < Math.min(r, len); k++) {
                        if (in[base + k * stride]) {
                            solid++;
                        }
                    }
                    for (int i = 0; i < len; i++) {
                        int enter = i + r, leave = i - r - 1;
                        if (enter < len && in[base + enter * stride]) {
                            solid++;
                        }
                        if (leave >= 0 && in[base + leave * stride]) {
                            solid--;
                        }
                        int window = Math.min(len - 1, i + r) - Math.max(0, i - r) + 1;
                        boolean full = window == 2 * r + 1 && solid == window;
                        out[base + i * stride] = dilate ? solid > 0 : full;
                    }
                }
            }
        }

        int idx(int i, int j, int k) {
            return (i * ny + j) * nz + k;
        }

        boolean solid(int bx, int by, int bz) {
            int i = bx - x0, j = by - y0, k = bz - z0;
            return i >= 0 && j >= 0 && k >= 0 && i < nx && j < ny && k < nz && cell[idx(i, j, k)];
        }

        private void fillInterior() {
            boolean[] outside = new boolean[cell.length];
            IntQueue queue = new IntQueue();
            int seed = idx(0, 0, 0);
            outside[seed] = true;
            queue.add(seed);
            while (!queue.isEmpty()) {
                int id = queue.remove();
                int k = id % nz;
                int j = id / nz % ny;
                int i = id / (ny * nz);
                if (i > 0) enqueue(id - ny * nz, outside, queue);
                if (i + 1 < nx) enqueue(id + ny * nz, outside, queue);
                if (j > 0) enqueue(id - nz, outside, queue);
                if (j + 1 < ny) enqueue(id + nz, outside, queue);
                if (k > 0) enqueue(id - 1, outside, queue);
                if (k + 1 < nz) enqueue(id + 1, outside, queue);
            }
            for (int id = 0; id < cell.length; id++) {
                if (!outside[id]) {
                    cell[id] = true;
                }
            }
        }

        private void enqueue(int id, boolean[] outside, IntQueue queue) {
            if (!outside[id] && !cell[id]) {
                outside[id] = true;
                queue.add(id);
            }
        }

        private static final class IntQueue {
            private int[] values = new int[1024];
            private int head;
            private int tail;

            boolean isEmpty() {
                return head == tail;
            }

            int remove() {
                return values[head++];
            }

            void add(int value) {
                if (tail == values.length) {
                    if (head > 0) {
                        int size = tail - head;
                        System.arraycopy(values, head, values, 0, size);
                        head = 0;
                        tail = size;
                    } else {
                        values = Arrays.copyOf(values, values.length * 2);
                    }
                }
                values[tail++] = value;
            }
        }

        int exposedFaces() {
            int n = 0;
            for (int i = 0; i < nx; i++) {
                for (int j = 0; j < ny; j++) {
                    for (int k = 0; k < nz; k++) {
                        if (!cell[idx(i, j, k)]) {
                            continue;
                        }
                        if (i == 0 || !cell[idx(i - 1, j, k)]) n++;
                        if (i == nx - 1 || !cell[idx(i + 1, j, k)]) n++;
                        if (j == 0 || !cell[idx(i, j - 1, k)]) n++;
                        if (j == ny - 1 || !cell[idx(i, j + 1, k)]) n++;
                        if (k == 0 || !cell[idx(i, j, k - 1)]) n++;
                        if (k == nz - 1 || !cell[idx(i, j, k + 1)]) n++;
                    }
                }
            }
            return n;
        }

        private boolean[] near;
        private int nearReach = -1;

        private void dilate(int reach) {
            boolean[] cur = cell.clone();
            for (int axis = 0; axis < 3; axis++) {
                boolean[] next = new boolean[cur.length];
                for (int i = 0; i < nx; i++) {
                    for (int j = 0; j < ny; j++) {
                        for (int k = 0; k < nz; k++) {
                            if (!cur[idx(i, j, k)]) {
                                continue;
                            }
                            for (int r = -reach; r <= reach; r++) {
                                int a = i + (axis == 0 ? r : 0), b = j + (axis == 1 ? r : 0), c = k + (axis == 2 ? r : 0);
                                if (a >= 0 && b >= 0 && c >= 0 && a < nx && b < ny && c < nz) {
                                    next[idx(a, b, c)] = true;
                                }
                            }
                        }
                    }
                }
                cur = next;
            }
            near = cur;
            nearReach = reach;
        }

        private boolean nearSolid(int bx, int by, int bz) {
            int i = bx - x0, j = by - y0, k = bz - z0;
            return i >= 0 && j >= 0 && k >= 0 && i < nx && j < ny && k < nz && near[idx(i, j, k)];
        }

        double distance(double px, double py, double pz, int reach) {
            int bx = (int) Math.floor(px), by = (int) Math.floor(py), bz = (int) Math.floor(pz);
            if (solid(bx, by, bz)) {
                return 0;
            }
            if (nearReach != reach) {
                dilate(reach);
            }
            if (!nearSolid(bx, by, bz)) {
                return reach + 1.0;
            }
            double best2 = Double.MAX_VALUE;
            for (int x = bx - reach; x <= bx + reach; x++) {
                double dx = px < x ? x - px : px > x + 1 ? px - x - 1 : 0;
                for (int y = by - reach; y <= by + reach; y++) {
                    double dy = py < y ? y - py : py > y + 1 ? py - y - 1 : 0;
                    for (int z = bz - reach; z <= bz + reach; z++) {
                        if (!solid(x, y, z)) {
                            continue;
                        }
                        double dz = pz < z ? z - pz : pz > z + 1 ? pz - z - 1 : 0;
                        double d2 = dx * dx + dy * dy + dz * dz;
                        if (d2 < best2) {
                            best2 = d2;
                            if (d2 == 0) {
                                return 0;
                            }
                        }
                    }
                }
            }
            return best2 == Double.MAX_VALUE ? reach + 1.0 : Math.sqrt(best2);
        }
    }

    static Mesh blockFaces(Solid solid, double offset, int maxTris) {
        if (solid == null || maxTris < 2 || !Double.isFinite(offset) || offset < 0) {
            return null;
        }
        MeshBuilder mesh = new MeshBuilder(maxTris);
        double[] p00 = new double[3], p10 = new double[3], p11 = new double[3], p01 = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            int axisSize = axis == 0 ? solid.nx : axis == 1 ? solid.ny : solid.nz;
            int uSize = axis == 0 ? solid.ny : axis == 1 ? solid.nz : solid.nx;
            int vSize = axis == 0 ? solid.nz : axis == 1 ? solid.nx : solid.ny;
            int planeOrigin = axis == 0 ? solid.x0 : axis == 1 ? solid.y0 : solid.z0;
            int uOrigin = axis == 0 ? solid.y0 : axis == 1 ? solid.z0 : solid.x0;
            int vOrigin = axis == 0 ? solid.z0 : axis == 1 ? solid.x0 : solid.y0;
            boolean[] mask = new boolean[uSize * vSize];
            for (int sign : new int[]{-1, 1}) {
                for (int plane = 0; plane <= axisSize; plane++) {
                    Arrays.fill(mask, false);
                    int cellAxis = sign > 0 ? plane - 1 : plane;
                    int neighborAxis = sign > 0 ? plane : plane - 1;
                    if (cellAxis < 0 || cellAxis >= axisSize) {
                        continue;
                    }
                    for (int v = 0; v < vSize; v++) {
                        for (int u = 0; u < uSize; u++) {
                            if (solidAt(solid, axis, cellAxis, u, v)
                                    && !solidAt(solid, axis, neighborAxis, u, v)) {
                                mask[u * vSize + v] = true;
                            }
                        }
                    }
                    double facePlane = planeOrigin + plane + sign * offset;
                    for (int u = 0; u < uSize; u++) {
                        for (int v = 0; v < vSize; v++) {
                            if (!mask[u * vSize + v]) {
                                continue;
                            }
                            int width = 1;
                            while (u + width < uSize && mask[(u + width) * vSize + v]) {
                                width++;
                            }
                            int height = 1;
                            boolean extend = true;
                            while (v + height < vSize && extend) {
                                for (int x = 0; x < width; x++) {
                                    if (!mask[(u + x) * vSize + v + height]) {
                                        extend = false;
                                        break;
                                    }
                                }
                                if (extend) {
                                    height++;
                                }
                            }
                            for (int x = 0; x < width; x++) {
                                for (int y = 0; y < height; y++) {
                                    mask[(u + x) * vSize + v + y] = false;
                                }
                            }
                            point(axis, facePlane, uOrigin + u, uOrigin + u + width,
                                    vOrigin + v, vOrigin + v + height, p00, p10, p11, p01);
                            if (!mesh.addQuad(p00, p10, p11, p01, sign)) {
                                return null;
                            }
                        }
                    }
                }
            }
        }
        return mesh.finish(offset);
    }

    static Mesh partialBlockFaces(Solid full, int[] xs, int[] ys, int[] zs, int count, byte[] profiles,
                                  double offset, int maxTris) {
        if (full == null) {
            return null;
        }
        int nx = full.nx * 2 - 4, ny = full.ny * 2 - 4, nz = full.nz * 2 - 4;
        if ((long) nx * ny * nz > 4_000_000L) {
            return null;
        }
        Solid half = new Solid(full.x0 * 2 + 2, full.y0 * 2 + 2, full.z0 * 2 + 2, nx, ny, nz, full.seal * 2);
        for (int i = 0; i < count; i++) {
            int x = xs[i] * 2 - half.x0, y = ys[i] * 2 - half.y0, z = zs[i] * 2 - half.z0;
            int mask = profiles[i] & 255;
            while (mask != 0) {
                int octant = Integer.numberOfTrailingZeros(mask);
                half.cell[half.idx(x + (octant >> 2), y + ((octant >> 1) & 1), z + (octant & 1))] = true;
                mask &= mask - 1;
            }
        }
        half.close(half.seal);
        half.fillInterior();
        return scaled(blockFaces(half, offset * 2, maxTris), 0.5, 0, offset);
    }

    public static Mesh coarseBlockFaces(int[] xs, int[] ys, int[] zs, int count, int factor, double offset, int maxTris) {
        return coarseBlockFaces(xs, ys, zs, count, factor, offset, maxTris, 0);
    }

    public static Mesh coarseBlockFaces(int[] xs, int[] ys, int[] zs, int count, int factor, double offset, int maxTris,
                                        int seal) {
        if (count <= 0 || factor < 2) {
            return null;
        }
        java.util.HashSet<Long> seen = new java.util.HashSet<>();
        int[] cx = new int[count], cy = new int[count], cz = new int[count];
        int n = 0;
        for (int i = 0; i < count; i++) {
            int x = Math.floorDiv(xs[i], factor), y = Math.floorDiv(ys[i], factor), z = Math.floorDiv(zs[i], factor);
            if (seen.add(((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF))) {
                cx[n] = x;
                cy[n] = y;
                cz[n] = z;
                n++;
            }
        }
        int coarseSeal = (Math.max(0, seal) + factor - 1) / factor;
        Solid solid = Solid.of(cx, cy, cz, n, coarseSeal);
        if (solid == null && coarseSeal > 0) {
            solid = Solid.of(cx, cy, cz, n);
        }
        return scaled(blockFaces(solid, offset / factor, maxTris), factor, factor, offset);
    }

    private static Mesh scaled(Mesh m, double factor, double step, double offset) {
        if (m == null) {
            return null;
        }
        double[] t = m.tris().clone();
        for (int i = 0; i < t.length; i++) {
            t[i] *= factor;
        }
        double[] b = m.bounds().clone();
        for (int i = 0; i < b.length; i++) {
            b[i] *= factor;
        }
        return new Mesh(t, m.triangles(), m.area() * factor * factor, b, step, offset);
    }

    private static boolean solidAt(Solid solid, int axis, int a, int u, int v) {
        int i = axis == 0 ? a : axis == 1 ? v : u;
        int j = axis == 0 ? u : axis == 1 ? a : v;
        int k = axis == 0 ? v : axis == 1 ? u : a;
        return i >= 0 && j >= 0 && k >= 0 && i < solid.nx && j < solid.ny && k < solid.nz
                && solid.cell[solid.idx(i, j, k)];
    }

    private static void point(int axis, double plane, double u0, double u1, double v0, double v1,
                              double[] p00, double[] p10, double[] p11, double[] p01) {
        if (axis == 0) {
            set(p00, plane, u0, v0);
            set(p10, plane, u1, v0);
            set(p11, plane, u1, v1);
            set(p01, plane, u0, v1);
        } else if (axis == 1) {
            set(p00, v0, plane, u0);
            set(p10, v0, plane, u1);
            set(p11, v1, plane, u1);
            set(p01, v1, plane, u0);
        } else {
            set(p00, u0, v0, plane);
            set(p10, u1, v0, plane);
            set(p11, u1, v1, plane);
            set(p01, u0, v1, plane);
        }
    }

    private static void set(double[] p, double x, double y, double z) {
        p[0] = x;
        p[1] = y;
        p[2] = z;
    }

    private static final class MeshBuilder {
        private final int maxTris;
        private double[] tris = new double[4096];
        private int triangles;
        private double area;
        private final double[] bounds = {
                Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE,
                -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE
        };

        private MeshBuilder(int maxTris) {
            this.maxTris = maxTris;
        }

        private boolean addQuad(double[] p00, double[] p10, double[] p11, double[] p01, int sign) {
            if (triangles + 2 > maxTris) {
                return false;
            }
            if (sign > 0) {
                addTriangle(p00, p10, p11);
                addTriangle(p00, p11, p01);
            } else {
                addTriangle(p00, p11, p10);
                addTriangle(p00, p01, p11);
            }
            return true;
        }

        private void addTriangle(double[] a, double[] b, double[] c) {
            int end = (triangles + 1) * 9;
            if (end > tris.length) {
                tris = Arrays.copyOf(tris, Math.min(maxTris * 9, Math.max(end, tris.length * 2)));
            }
            double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
            double vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
            double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            area += Math.sqrt(nx * nx + ny * ny + nz * nz) * 0.5;
            int offset = triangles * 9;
            System.arraycopy(a, 0, tris, offset, 3);
            System.arraycopy(b, 0, tris, offset + 3, 3);
            System.arraycopy(c, 0, tris, offset + 6, 3);
            for (int axis = 0; axis < 3; axis++) {
                bounds[axis] = Math.min(bounds[axis], Math.min(a[axis], Math.min(b[axis], c[axis])));
                bounds[axis + 3] = Math.max(bounds[axis + 3], Math.max(a[axis], Math.max(b[axis], c[axis])));
            }
            triangles++;
        }

        private Mesh finish(double offset) {
            return triangles == 0 ? null : new Mesh(Arrays.copyOf(tris, triangles * 9), triangles, area, bounds, 0, offset);
        }
    }

    private static Mesh surfaceNets(Solid s, double d, double h, int maxTris) {
        double ox = s.x0 + 2 - d - h, oy = s.y0 + 2 - d - h, oz = s.z0 + 2 - d - h;
        int gx = (int) Math.ceil((s.nx - 4 + 2 * (d + h)) / h) + 1;
        int gy = (int) Math.ceil((s.ny - 4 + 2 * (d + h)) / h) + 1;
        int gz = (int) Math.ceil((s.nz - 4 + 2 * (d + h)) / h) + 1;
        if ((long) gx * gy * gz > MAX_SAMPLES) {
            return null;
        }
        int reach = (int) Math.ceil(d + h) + 1;
        float[] f = new float[gx * gy * gz];
        for (int i = 0; i < gx; i++) {
            for (int j = 0; j < gy; j++) {
                for (int k = 0; k < gz; k++) {
                    f[(i * gy + j) * gz + k] = (float) (s.distance(ox + i * h, oy + j * h, oz + k * h, reach) - d);
                }
            }
        }
        int cx = gx - 1, cy = gy - 1, cz = gz - 1;
        int[] vid = new int[cx * cy * cz];
        Arrays.fill(vid, -1);
        double[] vx = new double[1024], vy = new double[1024], vz = new double[1024];
        int nv = 0;
        int[][] corner = {{0, 0, 0}, {1, 0, 0}, {0, 1, 0}, {1, 1, 0}, {0, 0, 1}, {1, 0, 1}, {0, 1, 1}, {1, 1, 1}};
        int[][] edge = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        double[] cv = new double[8];
        for (int i = 0; i < cx; i++) {
            for (int j = 0; j < cy; j++) {
                for (int k = 0; k < cz; k++) {
                    boolean neg = false, pos = false;
                    for (int c = 0; c < 8; c++) {
                        cv[c] = f[((i + corner[c][0]) * gy + j + corner[c][1]) * gz + k + corner[c][2]];
                        if (cv[c] < 0) {
                            neg = true;
                        } else {
                            pos = true;
                        }
                    }
                    if (!neg || !pos) {
                        continue;
                    }
                    double sx = 0, sy = 0, sz = 0;
                    int n = 0;
                    for (int[] e : edge) {
                        double a = cv[e[0]], b = cv[e[1]];
                        if ((a < 0) == (b < 0)) {
                            continue;
                        }
                        double t = a / (a - b);
                        sx += corner[e[0]][0] + t * (corner[e[1]][0] - corner[e[0]][0]);
                        sy += corner[e[0]][1] + t * (corner[e[1]][1] - corner[e[0]][1]);
                        sz += corner[e[0]][2] + t * (corner[e[1]][2] - corner[e[0]][2]);
                        n++;
                    }
                    if (nv == vx.length) {
                        vx = Arrays.copyOf(vx, nv * 2);
                        vy = Arrays.copyOf(vy, nv * 2);
                        vz = Arrays.copyOf(vz, nv * 2);
                    }
                    vx[nv] = ox + (i + sx / n) * h;
                    vy[nv] = oy + (j + sy / n) * h;
                    vz[nv] = oz + (k + sz / n) * h;
                    vid[(i * cy + j) * cz + k] = nv++;
                }
            }
        }
        double[] tris = new double[4096];
        int nt = 0;
        double area = 0;
        double[] b = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int axis = 0; axis < 3; axis++) {
            for (int i = axis == 0 ? 0 : 1; i < gx - 1; i++) {
                for (int j = axis == 1 ? 0 : 1; j < gy - 1; j++) {
                    for (int k = axis == 2 ? 0 : 1; k < gz - 1; k++) {
                        int i1 = i + (axis == 0 ? 1 : 0), j1 = j + (axis == 1 ? 1 : 0), k1 = k + (axis == 2 ? 1 : 0);
                        if (i1 >= gx || j1 >= gy || k1 >= gz) {
                            continue;
                        }
                        double a0 = f[(i * gy + j) * gz + k], a1 = f[(i1 * gy + j1) * gz + k1];
                        if ((a0 < 0) == (a1 < 0)) {
                            continue;
                        }
                        int[] q = new int[4];
                        boolean ok = true;
                        for (int c = 0; c < 4; c++) {
                            int du = (c == 1 || c == 2) ? 1 : 0, dv = c >= 2 ? 1 : 0;
                            int ci = i, cj = j, ck = k;
                            if (axis == 0) {
                                cj = j - du;
                                ck = k - dv;
                            } else if (axis == 1) {
                                ck = k - du;
                                ci = i - dv;
                            } else {
                                ci = i - du;
                                cj = j - dv;
                            }
                            if (ci < 0 || cj < 0 || ck < 0 || ci >= cx || cj >= cy || ck >= cz || vid[(ci * cy + cj) * cz + ck] < 0) {
                                ok = false;
                                break;
                            }
                            q[c] = vid[(ci * cy + cj) * cz + ck];
                        }
                        if (!ok) {
                            continue;
                        }
                        double nx = axis == 0 ? 1 : 0, ny = axis == 1 ? 1 : 0, nz = axis == 2 ? 1 : 0;
                        if (a0 >= 0) {
                            nx = -nx;
                            ny = -ny;
                            nz = -nz;
                        }
                        for (int[] t : new int[][]{{q[0], q[1], q[2]}, {q[0], q[2], q[3]}}) {
                            if ((nt + 1) * 9 > tris.length) {
                                tris = Arrays.copyOf(tris, tris.length * 2);
                            }
                            if (nt >= maxTris) {
                                return new Mesh(tris, nt + 1, area, b, h, d);
                            }
                            int p0 = t[0], p1 = t[1], p2 = t[2];
                            double ux = vx[p1] - vx[p0], uy = vy[p1] - vy[p0], uz = vz[p1] - vz[p0];
                            double wx = vx[p2] - vx[p0], wy = vy[p2] - vy[p0], wz = vz[p2] - vz[p0];
                            double tx = uy * wz - uz * wy, ty = uz * wx - ux * wz, tz = ux * wy - uy * wx;
                            double len = Math.sqrt(tx * tx + ty * ty + tz * tz);
                            if (len < 1.0e-12) {
                                continue;
                            }
                            if (tx * nx + ty * ny + tz * nz < 0) {
                                int sw = p1;
                                p1 = p2;
                                p2 = sw;
                            }
                            int o = nt * 9;
                            int[] ps = {p0, p1, p2};
                            for (int c = 0; c < 3; c++) {
                                tris[o + c * 3] = vx[ps[c]];
                                tris[o + c * 3 + 1] = vy[ps[c]];
                                tris[o + c * 3 + 2] = vz[ps[c]];
                                b[0] = Math.min(b[0], vx[ps[c]]);
                                b[1] = Math.min(b[1], vy[ps[c]]);
                                b[2] = Math.min(b[2], vz[ps[c]]);
                                b[3] = Math.max(b[3], vx[ps[c]]);
                                b[4] = Math.max(b[4], vy[ps[c]]);
                                b[5] = Math.max(b[5], vz[ps[c]]);
                            }
                            area += len / 2;
                            nt++;
                        }
                    }
                }
            }
        }
        if (nt == 0) {
            return null;
        }
        return new Mesh(Arrays.copyOf(tris, nt * 9), nt, area, b, h, d);
    }
}
