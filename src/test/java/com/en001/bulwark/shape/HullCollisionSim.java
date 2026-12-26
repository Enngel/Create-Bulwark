package com.en001.bulwark.shape;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;

public final class HullCollisionSim {
    private HullCollisionSim() {
    }

    public static final class Box {
        final double minX, minY, minZ, maxX, maxY, maxZ;

        Box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
        }

        boolean intersects(Box o) {
            return minX < o.maxX && maxX > o.minX && minY < o.maxY && maxY > o.minY && minZ < o.maxZ && maxZ > o.minZ;
        }
    }

    public static final class Tri {
        final double[] a, b, c;
        final Box bounds;
        final int index;

        Tri(double[] p, int t) {
            int o = t * 9;
            a = new double[]{p[o], p[o + 1], p[o + 2]};
            b = new double[]{p[o + 3], p[o + 4], p[o + 5]};
            c = new double[]{p[o + 6], p[o + 7], p[o + 8]};
            bounds = new Box(Math.min(a[0], Math.min(b[0], c[0])), Math.min(a[1], Math.min(b[1], c[1])), Math.min(a[2], Math.min(b[2], c[2])),
                    Math.max(a[0], Math.max(b[0], c[0])), Math.max(a[1], Math.max(b[1], c[1])), Math.max(a[2], Math.max(b[2], c[2])));
            index = t;
        }
    }

    public static List<Tri> tris(HullSkinMesher.Mesh m) {
        List<Tri> out = new ArrayList<>(m.triangles());
        for (int t = 0; t < m.triangles(); t++) {
            out.add(new Tri(m.tris(), t));
        }
        return List.copyOf(out);
    }

    public static double[] bounds(List<Tri> tris) {
        double[] b = new double[tris.size() * 6];
        for (int i = 0; i < tris.size(); i++) {
            Box x = tris.get(i).bounds;
            b[i * 6] = x.minX;
            b[i * 6 + 1] = x.minY;
            b[i * 6 + 2] = x.minZ;
            b[i * 6 + 3] = x.maxX;
            b[i * 6 + 4] = x.maxY;
            b[i * 6 + 5] = x.maxZ;
        }
        return b;
    }

    public static Box queryBox(double[] from, double[] to, double inflate) {
        return new Box(Math.min(from[0], to[0]) - inflate, Math.min(from[1], to[1]) - inflate, Math.min(from[2], to[2]) - inflate,
                Math.max(from[0], to[0]) + inflate, Math.max(from[1], to[1]) + inflate, Math.max(from[2], to[2]) + inflate);
    }

    public static long clip(Iterator<Tri> it, double[] from, double[] to, Box q, long[] tests) {
        Tri best = null;
        double bestT = Double.MAX_VALUE;
        while (it.hasNext()) {
            Tri t = it.next();
            tests[0]++;
            if (!t.bounds.intersects(q)) {
                continue;
            }
            double h = segmentTriangle(from, to, t);
            if (!Double.isNaN(h) && h < bestT) {
                bestT = h;
                best = t;
            }
        }
        return best == null ? -1 : best.index * 1_000_000L + Math.round(bestT * 1e5);
    }

    static double segmentTriangle(double[] from, double[] to, Tri t) {
        double dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
        double e1x = t.b[0] - t.a[0], e1y = t.b[1] - t.a[1], e1z = t.b[2] - t.a[2];
        double e2x = t.c[0] - t.a[0], e2y = t.c[1] - t.a[1], e2z = t.c[2] - t.a[2];
        double px = dy * e2z - dz * e2y, py = dz * e2x - dx * e2z, pz = dx * e2y - dy * e2x;
        double det = e1x * px + e1y * py + e1z * pz;
        if (Math.abs(det) < 1e-12) {
            return Double.NaN;
        }
        double inv = 1 / det;
        double sx = from[0] - t.a[0], sy = from[1] - t.a[1], sz = from[2] - t.a[2];
        double u = (sx * px + sy * py + sz * pz) * inv;
        if (u < 0 || u > 1) {
            return Double.NaN;
        }
        double qx = sy * e1z - sz * e1y, qy = sz * e1x - sx * e1z, qz = sx * e1y - sy * e1x;
        double v = (dx * qx + dy * qy + dz * qz) * inv;
        if (v < 0 || u + v > 1) {
            return Double.NaN;
        }
        double h = (e2x * qx + e2y * qy + e2z * qz) * inv;
        return h < 0 || h > 1 ? Double.NaN : h;
    }

    public static Iterator<Tri> candidates(List<Tri> all, TriangleGrid grid, Box q) {
        if (grid == null) {
            return all.iterator();
        }
        TriangleGrid.Scratch s = TriangleGrid.scratch();
        int n = grid.query(q.minX, q.minY, q.minZ, q.maxX, q.maxY, q.maxZ, s);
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
            public Tri next() {
                if (i >= n) {
                    throw new NoSuchElementException();
                }
                return all.get(idx[i++]);
            }
        };
    }

    public record Workload(String name, List<double[][]> segments) {
    }

    static List<int[]> exposed(ShipFixtures.Ship s) {
        java.util.Set<Long> set = new java.util.HashSet<>();
        for (int i = 0; i < s.n(); i++) {
            set.add(key(s.x()[i], s.y()[i], s.z()[i]));
        }
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < s.n(); i++) {
            for (int[] d : dirs) {
                if (!set.contains(key(s.x()[i] + d[0], s.y()[i] + d[1], s.z()[i] + d[2]))) {
                    out.add(new int[]{s.x()[i], s.y()[i], s.z()[i], d[0], d[1], d[2]});
                }
            }
        }
        return out;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 4096) << 26) | ((long) (y + 4096) << 13) | (z + 4096);
    }

    private static double[] facePoint(int[] f, Random r) {
        double[] p = {f[0] + r.nextDouble(), f[1] + r.nextDouble(), f[2] + r.nextDouble()};
        for (int k = 0; k < 3; k++) {
            if (f[3 + k] != 0) {
                p[k] = f[k] + (f[3 + k] > 0 ? 1 : 0);
            }
        }
        return p;
    }

    private static double[] hemisphere(int[] f, Random r) {
        double x, y, z;
        do {
            x = r.nextDouble() * 2 - 1;
            y = r.nextDouble() * 2 - 1;
            z = r.nextDouble() * 2 - 1;
        } while (x * x + y * y + z * z > 1 || x * x + y * y + z * z < 1e-4);
        double l = Math.sqrt(x * x + y * y + z * z);
        x /= l;
        y /= l;
        z /= l;
        if (x * f[3] + y * f[4] + z * f[5] < 0) {
            x = -x;
            y = -y;
            z = -z;
        }
        return new double[]{x, y, z};
    }

    public static Workload projectiles(ShipFixtures.Ship s, int count, long seed) {
        Random r = new Random(seed);
        List<int[]> faces = exposed(s);
        List<double[][]> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int[] f = faces.get(r.nextInt(faces.size()));
            double[] p = facePoint(f, r), d = hemisphere(f, r);
            double step = i % 2 == 0 ? 3 : 8, before = step * (0.2 + 0.6 * r.nextDouble());
            out.add(new double[][]{{p[0] + d[0] * before, p[1] + d[1] * before, p[2] + d[2] * before},
                    {p[0] - d[0] * (step - before), p[1] - d[1] * (step - before), p[2] - d[2] * (step - before)}});
        }
        return new Workload("projectiles", out);
    }

    public static Workload nearby(ShipFixtures.Ship s, HullSkinMesher.Mesh m, int count, long seed) {
        Random r = new Random(seed);
        double[] b = m.bounds();
        List<double[][]> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double[] p = {b[0] - 4 + r.nextDouble() * (b[3] - b[0] + 8), b[1] - 4 + r.nextDouble() * (b[4] - b[1] + 8),
                    b[2] - 4 + r.nextDouble() * (b[5] - b[2] + 8)};
            double[] d = hemisphere(new int[]{0, 0, 0, 0, 1, 0}, r);
            double step = 0.5 + 2.5 * r.nextDouble();
            out.add(new double[][]{p, {p[0] + d[0] * step, p[1] + d[1] * step * (r.nextBoolean() ? 1 : -1), p[2] + d[2] * step}});
        }
        return new Workload("nearby", out);
    }

    public static Workload explosions(ShipFixtures.Ship s, int count, long seed) {
        Random r = new Random(seed);
        List<int[]> faces = exposed(s);
        List<double[][]> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int[] f = faces.get(r.nextInt(faces.size()));
            double[] p = facePoint(f, r);
            double[] c = {p[0] + f[3] * 1.5, p[1] + f[4] * 1.5, p[2] + f[5] * 1.5};
            for (int x = -5; x <= 5; x++) {
                for (int y = -5; y <= 5; y++) {
                    for (int z = -5; z <= 5; z++) {
                        if (x * x + y * y + z * z <= 25 && (x | y | z) != 0) {
                            out.add(new double[][]{c, {Math.floor(c[0]) + x + 0.5, Math.floor(c[1]) + y + 0.5, Math.floor(c[2]) + z + 0.5}});
                        }
                    }
                }
            }
        }
        return new Workload("explosions", out);
    }
}
