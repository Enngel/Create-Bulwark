package com.en001.bulwark.shape;

public record ShapeMesh(int count,
                        float[] px, float[] py, float[] pz,
                        float[] vnx, float[] vny, float[] vnz,
                        float[] nx, float[] ny, float[] nz,
                        float[] tu, float[] tv) {
    public double area() {
        double a = 0;
        for (int t = 0; t < count; t++) {
            int i = t * 3;
            double ux = px[i + 1] - px[i], uy = py[i + 1] - py[i], uz = pz[i + 1] - pz[i];
            double vx = px[i + 2] - px[i], vy = py[i + 2] - py[i], vz = pz[i + 2] - pz[i];
            double cx = uy * vz - uz * vy, cy = uz * vx - ux * vz, cz = ux * vy - uy * vx;
            a += 0.5 * Math.sqrt(cx * cx + cy * cy + cz * cz);
        }
        return a;
    }

    static final class Builder {
        private float[] p = new float[3 * 3 * 64], n = new float[3 * 3 * 64], uv = new float[3 * 2 * 64];
        private int tris;

        int count() {
            return tris;
        }

        void add(double[] a, double[] b, double[] c, double[] na, double[] nb, double[] nc, double[] ta, double[] tb, double[] tc) {
            double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
            double vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
            double fx = uy * vz - uz * vy, fy = uz * vx - ux * vz, fz = ux * vy - uy * vx;
            double fl = fx * fx + fy * fy + fz * fz;
            if (fl < 1e-14) {
                return;
            }
            double sx = na[0] + nb[0] + nc[0], sy = na[1] + nb[1] + nc[1], sz = na[2] + nb[2] + nc[2];
            if (fx * sx + fy * sy + fz * sz < 0) {
                double[] t = b;
                b = c;
                c = t;
                t = nb;
                nb = nc;
                nc = t;
                t = tb;
                tb = tc;
                tc = t;
            }
            ensure();
            put(a, na, ta, 0);
            put(b, nb, tb, 1);
            put(c, nc, tc, 2);
            tris++;
        }

        private void put(double[] pos, double[] nor, double[] tex, int k) {
            int v = tris * 3 + k;
            p[v * 3] = (float) pos[0];
            p[v * 3 + 1] = (float) pos[1];
            p[v * 3 + 2] = (float) pos[2];
            n[v * 3] = (float) nor[0];
            n[v * 3 + 1] = (float) nor[1];
            n[v * 3 + 2] = (float) nor[2];
            uv[v * 2] = (float) tex[0];
            uv[v * 2 + 1] = (float) tex[1];
        }

        private void ensure() {
            if ((tris + 1) * 9 > p.length) {
                p = java.util.Arrays.copyOf(p, p.length * 2);
                n = java.util.Arrays.copyOf(n, n.length * 2);
                uv = java.util.Arrays.copyOf(uv, uv.length * 2);
            }
        }

        void append(ShapeMesh m) {
            for (int t = 0; t < m.count(); t++) {
                double[][] pos = new double[3][], nor = new double[3][], tex = new double[3][];
                for (int k = 0; k < 3; k++) {
                    int v = t * 3 + k;
                    pos[k] = new double[]{m.px()[v], m.py()[v], m.pz()[v]};
                    nor[k] = new double[]{m.vnx()[v], m.vny()[v], m.vnz()[v]};
                    tex[k] = new double[]{m.tu()[v], m.tv()[v]};
                }
                add(pos[0], pos[1], pos[2], nor[0], nor[1], nor[2], tex[0], tex[1], tex[2]);
            }
        }

        ShapeMesh build() {
            int v = tris * 3;
            float[] px = new float[v], py = new float[v], pz = new float[v], vnx = new float[v], vny = new float[v], vnz = new float[v];
            float[] tu = new float[v], tv = new float[v];
            float[] fx = new float[tris], fy = new float[tris], fz = new float[tris];
            for (int i = 0; i < v; i++) {
                px[i] = p[i * 3];
                py[i] = p[i * 3 + 1];
                pz[i] = p[i * 3 + 2];
                vnx[i] = n[i * 3];
                vny[i] = n[i * 3 + 1];
                vnz[i] = n[i * 3 + 2];
                tu[i] = uv[i * 2];
                tv[i] = uv[i * 2 + 1];
            }
            for (int t = 0; t < tris; t++) {
                int i = t * 3;
                double ux = px[i + 1] - px[i], uy = py[i + 1] - py[i], uz = pz[i + 1] - pz[i];
                double wx = px[i + 2] - px[i], wy = py[i + 2] - py[i], wz = pz[i + 2] - pz[i];
                double cx = uy * wz - uz * wy, cy = uz * wx - ux * wz, cz = ux * wy - uy * wx;
                double l = Math.sqrt(cx * cx + cy * cy + cz * cz);
                fx[t] = (float) (cx / l);
                fy[t] = (float) (cy / l);
                fz[t] = (float) (cz / l);
            }
            return new ShapeMesh(tris, px, py, pz, vnx, vny, vnz, fx, fy, fz, tu, tv);
        }
    }
}
