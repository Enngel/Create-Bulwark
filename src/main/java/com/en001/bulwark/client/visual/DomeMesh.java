package com.en001.bulwark.client.visual;

import java.util.ArrayList;
import java.util.List;

final class DomeMesh {
    static final int[] RINGS = {8, 12, 16, 24, 32};
    private static final int[] LOW_RINGS = {6, 8, 12, 16, 24};
    static final int COLLAPSE_RINGS = 16;
    private static final double EPS = 1.0e-9;

    private DomeMesh() {
    }

    record Fit(double cx, double cy, double cz, double radius) {
    }

    static Fit fit(MeshData m) {
        int n = m.count() * 3;
        if (m.count() < 16) {
            return null;
        }
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (int v = 0; v < n; v++) {
            minX = Math.min(minX, m.px()[v]);
            maxX = Math.max(maxX, m.px()[v]);
            minY = Math.min(minY, m.py()[v]);
            maxY = Math.max(maxY, m.py()[v]);
            minZ = Math.min(minZ, m.pz()[v]);
            maxZ = Math.max(maxZ, m.pz()[v]);
        }
        double radius = maxY - minY;
        if (radius < 0.5) {
            return null;
        }
        double boundsTol = Math.max(0.05, radius * 0.02);
        if (Math.abs((maxX - minX) * 0.5 - radius) > boundsTol || Math.abs((maxZ - minZ) * 0.5 - radius) > boundsTol) {
            return null;
        }
        double cx = (minX + maxX) * 0.5, cy = minY, cz = (minZ + maxZ) * 0.5;
        double tol = Math.max(0.02, radius * 0.005);
        for (int v = 0; v < n; v++) {
            double dx = m.px()[v] - cx, dy = m.py()[v] - cy, dz = m.pz()[v] - cz;
            if (dy < -tol || Math.abs(Math.sqrt(dx * dx + dy * dy + dz * dz) - radius) > tol) {
                return null;
            }
        }
        return new Fit(cx, cy, cz, radius);
    }

    static int ringSize(int rings, int i) {
        if (i == 0) {
            return 1;
        }
        double theta = Math.PI * 0.5 * i / rings;
        return Math.max(6, (int) Math.round(4.0 * rings * Math.sin(theta)));
    }

    static int triangleCount(int rings) {
        int total = ringSize(rings, 1);
        for (int i = 1; i < rings; i++) {
            total += ringSize(rings, i) + ringSize(rings, i + 1);
        }
        return total;
    }

    static MeshData build(Fit f, int rings, long version) {
        rings = Math.max(2, rings);
        double r = f.radius();
        List<double[]> pts = new ArrayList<>();
        int[] start = new int[rings + 1];
        int[] size = new int[rings + 1];
        for (int i = 0; i <= rings; i++) {
            start[i] = pts.size();
            size[i] = ringSize(rings, i);
            if (i == 0) {
                pts.add(new double[]{f.cx(), f.cy() + r, f.cz(), 0});
                continue;
            }
            double theta = Math.PI * 0.5 * i / rings;
            double h = i == rings ? r : Math.sin(theta) * r;
            double y = i == rings ? f.cy() : f.cy() + Math.cos(theta) * r;
            double offset = (i % 2 == 1 ? 0.5 : 0.0) * 2 * Math.PI / size[i];
            for (int j = 0; j < size[i]; j++) {
                double a = offset + 2 * Math.PI * j / size[i];
                pts.add(new double[]{f.cx() + Math.cos(a) * h, y, f.cz() + Math.sin(a) * h, a});
            }
        }
        List<int[]> tris = new ArrayList<>(triangleCount(rings));
        int ring1 = size[1];
        for (int j = 0; j < ring1; j++) {
            tris.add(new int[]{0, start[1] + j, start[1] + (j + 1) % ring1});
        }
        for (int i = 1; i < rings; i++) {
            int na = size[i], nb = size[i + 1];
            int ia = 0, ib = 0;
            while (ia < na || ib < nb) {
                int a0 = start[i] + ia % na;
                int b0 = start[i + 1] + ib % nb;
                double nextA = pts.get(a0)[3] + 2 * Math.PI * (ia / na) + 2 * Math.PI / na;
                double nextB = pts.get(b0)[3] + 2 * Math.PI * (ib / nb) + 2 * Math.PI / nb;
                if (ib >= nb || (ia < na && nextA <= nextB)) {
                    tris.add(new int[]{a0, start[i] + (ia + 1) % na, b0});
                    ia++;
                } else {
                    tris.add(new int[]{a0, start[i + 1] + (ib + 1) % nb, b0});
                    ib++;
                }
            }
        }
        int count = tris.size();
        float[] px = new float[count * 3], py = new float[count * 3], pz = new float[count * 3];
        float[] vnx = new float[count * 3], vny = new float[count * 3], vnz = new float[count * 3];
        float[] tu = new float[count * 3], tv = new float[count * 3];
        float[] nx = new float[count], ny = new float[count], nz = new float[count];
        for (int t = 0; t < count; t++) {
            int[] tri = tris.get(t);
            double[] a = pts.get(tri[0]), b = pts.get(tri[1]), c = pts.get(tri[2]);
            double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
            double wx = c[0] - a[0], wy = c[1] - a[1], wz = c[2] - a[2];
            double fx = uy * wz - uz * wy, fy = uz * wx - ux * wz, fz = ux * wy - uy * wx;
            double ox = (a[0] + b[0] + c[0]) / 3 - f.cx(), oy = (a[1] + b[1] + c[1]) / 3 - f.cy(), oz = (a[2] + b[2] + c[2]) / 3 - f.cz();
            if (fx * ox + fy * oy + fz * oz < 0) {
                double[] s = b;
                b = c;
                c = s;
                fx = -fx;
                fy = -fy;
                fz = -fz;
            }
            double fl = Math.max(EPS, Math.sqrt(fx * fx + fy * fy + fz * fz));
            nx[t] = (float) (fx / fl);
            ny[t] = (float) (fy / fl);
            nz[t] = (float) (fz / fl);
            double[][] corners = {a, b, c};
            for (int k = 0; k < 3; k++) {
                int v = t * 3 + k;
                double[] p = corners[k];
                px[v] = (float) p[0];
                py[v] = (float) p[1];
                pz[v] = (float) p[2];
                double dx = p[0] - f.cx(), dy = p[1] - f.cy(), dz = p[2] - f.cz();
                vnx[v] = (float) (dx / r);
                vny[v] = (float) (dy / r);
                vnz[v] = (float) (dz / r);
                double k2 = 2 * r / (r + Math.max(0, dy));
                tu[v] = (float) (dx * k2);
                tv[v] = (float) (dz * k2);
            }
        }
        return new MeshData(version, count, px, py, pz, nx, ny, nz, vnx, vny, vnz, tu, tv);
    }

    static double surfaceDistance(Fit f, double camX, double camY, double camZ) {
        double dx = camX - f.cx(), dy = camY - f.cy(), dz = camZ - f.cz();
        if (dy >= 0) {
            return Math.abs(Math.sqrt(dx * dx + dy * dy + dz * dz) - f.radius());
        }
        double horiz = Math.sqrt(dx * dx + dz * dz);
        return Math.sqrt(dy * dy + (horiz - f.radius()) * (horiz - f.radius()));
    }

    static final double VIEW_SHARE = 0.06;

    static double targetEdge(double surfaceDistance) {
        return Math.max(0.3, Math.min(6.0, Math.max(1.5, surfaceDistance) * VIEW_SHARE));
    }

    static int chooseRings(double radius, double surfaceDistance, int current) {
        return chooseRings(radius, surfaceDistance, current, false);
    }

    static int chooseRings(double radius, double surfaceDistance, int current, boolean lowGeometry) {
        int[] levels = lowGeometry ? LOW_RINGS : RINGS;
        int ceiling = lowGeometry && radius <= 24 ? 16 : levels[levels.length - 1];
        double edge = targetEdge(surfaceDistance) * (lowGeometry ? 1.65 : 1);
        double needed = Math.min(ceiling, Math.ceil(Math.PI * 0.5 * radius / edge));
        if (current >= levels[0] && current <= ceiling
                && current >= needed * 0.8 && current <= needed * 1.7) {
            return current;
        }
        for (int rings : levels) {
            if (rings >= needed) {
                return rings;
            }
        }
        return ceiling;
    }

    static double maxEdge(MeshData m) {
        double max = 0;
        for (int t = 0; t < m.count(); t++) {
            for (int k = 0; k < 3; k++) {
                int a = t * 3 + k, b = t * 3 + (k + 1) % 3;
                double dx = m.px()[a] - m.px()[b], dy = m.py()[a] - m.py()[b], dz = m.pz()[a] - m.pz()[b];
                max = Math.max(max, Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
        }
        return max;
    }
}
