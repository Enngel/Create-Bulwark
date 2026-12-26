package com.en001.bulwark.shape;

public final class ShapeMesher {
    private static final double TRI_AREA = Math.sqrt(3) / 4.0;

    private ShapeMesher() {
    }

    public static ShapeMesh mesh(ShapeSpec s, int maxTriangles, double minEdge) {
        if (s.kind() == ShapeKind.HULL) {
            return new ShapeMesh.Builder().build();
        }
        double area = Math.max(1.0, s.area());
        double edge = Math.max(minEdge, Math.sqrt(area / (TRI_AREA * Math.max(16, maxTriangles))) * 1.15);
        for (int attempt = 0; ; attempt++) {
            ShapeMesh.Builder b = new ShapeMesh.Builder();
            emit(s, edge, b);
            if (s.inner() > 0) {
                emit(s.scaled(s.inner()), edge, b);
            }
            if (b.count() <= maxTriangles || attempt >= 8) {
                return b.build();
            }
            edge *= 1.2;
        }
    }

    private static void emit(ShapeSpec s, double edge, ShapeMesh.Builder b) {
        double[] c = {s.cx(), s.cy(), s.cz()};
        switch (s.kind()) {
            case SPHERE -> revolve(b, c, new double[]{0, 1, 0}, arcProfile(s.ax(), -Math.PI / 2, Math.PI / 2, 0, edge), edge);
            case DOME -> revolve(b, c, new double[]{0, 1, 0}, arcProfile(s.ax(), 0, Math.PI / 2, 0, edge), edge);
            case CAP -> revolve(b, c, new double[]{s.dx(), s.dy(), s.dz()},
                    arcProfile(s.ax(), Math.PI / 2 - s.angle(), Math.PI / 2, 0, edge), edge);
            case CAPSULE -> revolve(b, c, new double[]{s.dx(), s.dy(), s.dz()}, capsuleProfile(s.r(), s.len(), edge), edge);
            case BAND -> revolve(b, c, new double[]{0, 1, 0}, bandProfile(s.ax(), s.ay(), edge), edge);
            case ROUNDED_BOX -> roundedBox(b, s, edge);
            case WALL -> wall(b, s, edge);
            case CONE -> revolve(b, c, new double[]{s.dx(), s.dy(), s.dz()}, coneProfile(s.r(), s.ax(), edge), edge);
            default -> {
            }
        }
    }

    private static double[][] arcProfile(double radius, double phi0, double phi1, double h0, double edge) {
        int m = Math.max(2, (int) Math.ceil(Math.abs(phi1 - phi0) * radius / edge));
        double[][] p = new double[m + 1][];
        for (int i = 0; i <= m; i++) {
            double phi = phi0 + (phi1 - phi0) * i / m;
            double cos = Math.cos(phi), sin = Math.sin(phi);
            p[i] = new double[]{Math.abs(cos) < 1e-12 ? 0 : radius * cos, h0 + radius * sin, cos, sin};
        }
        return p;
    }

    private static double[][] capsuleProfile(double r, double len, double edge) {
        double[][] bottom = arcProfile(r, -Math.PI / 2, 0, -len, edge);
        int m = Math.max(1, (int) Math.ceil(2 * len / edge));
        double[][] top = arcProfile(r, 0, Math.PI / 2, len, edge);
        double[][] p = new double[bottom.length + m - 1 + top.length][];
        int k = 0;
        for (double[] row : bottom) {
            p[k++] = row;
        }
        for (int i = 1; i < m; i++) {
            p[k++] = new double[]{r, -len + 2 * len * i / m, 1, 0};
        }
        for (double[] row : top) {
            p[k++] = row;
        }
        return p;
    }

    private static double[][] coneProfile(double r, double length, double edge) {
        double slant = Math.hypot(r, length);
        int m = Math.max(2, (int) Math.ceil(slant / edge));
        double nRho = length / slant, nH = r / slant;
        double[][] p = new double[m + 1][];
        for (int i = 0; i <= m; i++) {
            double f = (double) i / m;
            p[i] = new double[]{i == m ? 0 : r * (1 - f), length * f, nRho, nH};
        }
        return p;
    }

    private static double[][] bandProfile(double radius, double halfHeight, double edge) {
        int m = Math.max(1, (int) Math.ceil(2 * halfHeight / edge));
        double[][] p = new double[m + 1][];
        for (int i = 0; i <= m; i++) {
            p[i] = new double[]{radius, -halfHeight + 2 * halfHeight * i / m, 1, 0};
        }
        return p;
    }

    private static void revolve(ShapeMesh.Builder b, double[] c, double[] axis, double[][] prof, double edge) {
        double[] w = ShapeSpec.unit(axis);
        double[] helper = Math.abs(w[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
        double[] u = ShapeSpec.unit(ShapeSpec.cross(helper, w));
        double[] v = ShapeSpec.cross(w, u);
        double uRef = 0;
        for (double[] row : prof) {
            uRef = Math.max(uRef, row[0]);
        }
        double[] arc = new double[prof.length];
        for (int j = 1; j < prof.length; j++) {
            arc[j] = arc[j - 1] + Math.hypot(prof[j][0] - prof[j - 1][0], prof[j][1] - prof[j - 1][1]);
        }
        int[] segs = new int[prof.length];
        for (int j = 0; j < prof.length; j++) {
            segs[j] = prof[j][0] < 1e-9 ? 0 : Math.max(6, (int) Math.ceil(2 * Math.PI * prof[j][0] / edge));
        }
        for (int j = 0; j + 1 < prof.length; j++) {
            stitch(b, c, w, u, v, prof[j], segs[j], arc[j], prof[j + 1], segs[j + 1], arc[j + 1], uRef);
        }
    }

    private static void stitch(ShapeMesh.Builder b, double[] c, double[] w, double[] u, double[] v,
                               double[] ra, int na, double va, double[] rb, int nb, double vb, double uRef) {
        if (na == 0 && nb == 0) {
            return;
        }
        if (na == 0 || nb == 0) {
            boolean poleA = na == 0;
            double[] pole = poleA ? ra : rb;
            double[] ring = poleA ? rb : ra;
            int n = poleA ? nb : na;
            double vp = poleA ? va : vb, vr = poleA ? vb : va;
            for (int k = 0; k < n; k++) {
                double a0 = 2 * Math.PI * k / n, a1 = 2 * Math.PI * (k + 1) / n;
                double am = (a0 + a1) / 2;
                b.add(pos(c, w, u, v, pole, am), pos(c, w, u, v, ring, a0), pos(c, w, u, v, ring, a1),
                        nor(w, u, v, pole, am), nor(w, u, v, ring, a0), nor(w, u, v, ring, a1),
                        new double[]{am * uRef, vp}, new double[]{a0 * uRef, vr}, new double[]{a1 * uRef, vr});
            }
            return;
        }
        int i = 0, j = 0;
        while (i < na || j < nb) {
            boolean advanceA = i < na && (j >= nb || (double) (i + 1) / na <= (double) (j + 1) / nb);
            double ai = 2 * Math.PI * i / na, bj = 2 * Math.PI * j / nb;
            if (advanceA) {
                double ai1 = 2 * Math.PI * (i + 1) / na;
                b.add(pos(c, w, u, v, ra, ai), pos(c, w, u, v, rb, bj), pos(c, w, u, v, ra, ai1),
                        nor(w, u, v, ra, ai), nor(w, u, v, rb, bj), nor(w, u, v, ra, ai1),
                        new double[]{ai * uRef, va}, new double[]{bj * uRef, vb}, new double[]{ai1 * uRef, va});
                i++;
            } else {
                double bj1 = 2 * Math.PI * (j + 1) / nb;
                b.add(pos(c, w, u, v, ra, ai), pos(c, w, u, v, rb, bj), pos(c, w, u, v, rb, bj1),
                        nor(w, u, v, ra, ai), nor(w, u, v, rb, bj), nor(w, u, v, rb, bj1),
                        new double[]{ai * uRef, va}, new double[]{bj * uRef, vb}, new double[]{bj1 * uRef, vb});
                j++;
            }
        }
    }

    private static double[] pos(double[] c, double[] w, double[] u, double[] v, double[] row, double a) {
        double ca = Math.cos(a), sa = Math.sin(a);
        double rho = row[0], h = row[1];
        return new double[]{c[0] + w[0] * h + (u[0] * ca + v[0] * sa) * rho,
                c[1] + w[1] * h + (u[1] * ca + v[1] * sa) * rho,
                c[2] + w[2] * h + (u[2] * ca + v[2] * sa) * rho};
    }

    private static double[] nor(double[] w, double[] u, double[] v, double[] row, double a) {
        double ca = Math.cos(a), sa = Math.sin(a);
        return ShapeSpec.unit(new double[]{w[0] * row[3] + (u[0] * ca + v[0] * sa) * row[2],
                w[1] * row[3] + (u[1] * ca + v[1] * sa) * row[2],
                w[2] * row[3] + (u[2] * ca + v[2] * sa) * row[2]});
    }

    private static void roundedBox(ShapeMesh.Builder b, ShapeSpec s, double edge) {
        double[] h = {s.ax(), s.ay(), s.az()};
        double[] c = {s.cx(), s.cy(), s.cz()};
        double rr = s.r();
        int[] n = new int[3];
        for (int k = 0; k < 3; k++) {
            n[k] = Math.max(2, (int) Math.ceil(2 * h[k] / edge));
        }
        for (int k = 0; k < 3; k++) {
            int i = (k + 1) % 3, j = (k + 2) % 3;
            for (int sign = -1; sign <= 1; sign += 2) {
                double[][][] grid = new double[n[i] + 1][n[j] + 1][];
                double[][][] norm = new double[n[i] + 1][n[j] + 1][];
                for (int a = 0; a <= n[i]; a++) {
                    for (int bb = 0; bb <= n[j]; bb++) {
                        double[] q = new double[3];
                        q[k] = sign * h[k];
                        q[i] = -h[i] + 2 * h[i] * a / n[i];
                        q[j] = -h[j] + 2 * h[j] * bb / n[j];
                        double[] in = new double[3];
                        for (int m = 0; m < 3; m++) {
                            double lim = Math.max(0, h[m] - rr);
                            in[m] = Math.max(-lim, Math.min(lim, q[m]));
                        }
                        double ex = q[0] - in[0], ey = q[1] - in[1], ez = q[2] - in[2];
                        double l = Math.sqrt(ex * ex + ey * ey + ez * ez);
                        double[] nn;
                        double[] p;
                        if (l < 1e-9 || rr <= 0) {
                            nn = new double[3];
                            nn[k] = sign;
                            p = q;
                        } else {
                            nn = new double[]{ex / l, ey / l, ez / l};
                            p = new double[]{in[0] + rr * nn[0], in[1] + rr * nn[1], in[2] + rr * nn[2]};
                        }
                        grid[a][bb] = new double[]{c[0] + p[0], c[1] + p[1], c[2] + p[2], q[i], q[j]};
                        norm[a][bb] = nn;
                    }
                }
                for (int a = 0; a < n[i]; a++) {
                    for (int bb = 0; bb < n[j]; bb++) {
                        quad(b, grid[a][bb], grid[a + 1][bb], grid[a + 1][bb + 1], grid[a][bb + 1],
                                norm[a][bb], norm[a + 1][bb], norm[a + 1][bb + 1], norm[a][bb + 1]);
                    }
                }
            }
        }
    }

    private static void quad(ShapeMesh.Builder b, double[] p0, double[] p1, double[] p2, double[] p3,
                             double[] n0, double[] n1, double[] n2, double[] n3) {
        b.add(xyz(p0), xyz(p1), xyz(p2), n0, n1, n2, uv(p0), uv(p1), uv(p2));
        b.add(xyz(p0), xyz(p2), xyz(p3), n0, n2, n3, uv(p0), uv(p2), uv(p3));
    }

    private static double[] xyz(double[] g) {
        return new double[]{g[0], g[1], g[2]};
    }

    private static double[] uv(double[] g) {
        return new double[]{g[3], g[4]};
    }

    private static void wall(ShapeMesh.Builder b, ShapeSpec s, double edge) {
        double[] f = s.wallFrame();
        double[] n = {s.dx(), s.dy(), s.dz()};
        int nu = Math.max(1, (int) Math.ceil(2 * s.ax() / edge));
        int nv = Math.max(1, (int) Math.ceil(2 * s.ay() / edge));
        double[][][] g = new double[nu + 1][nv + 1][];
        for (int a = 0; a <= nu; a++) {
            for (int bb = 0; bb <= nv; bb++) {
                double uu = -s.ax() + 2 * s.ax() * a / nu, vv = -s.ay() + 2 * s.ay() * bb / nv;
                g[a][bb] = new double[]{s.cx() + f[0] * uu + f[3] * vv, s.cy() + f[1] * uu + f[4] * vv,
                        s.cz() + f[2] * uu + f[5] * vv, uu, -vv};
            }
        }
        for (int a = 0; a < nu; a++) {
            for (int bb = 0; bb < nv; bb++) {
                quad(b, g[a][bb], g[a + 1][bb], g[a + 1][bb + 1], g[a][bb + 1], n, n, n, n);
            }
        }
    }
}
