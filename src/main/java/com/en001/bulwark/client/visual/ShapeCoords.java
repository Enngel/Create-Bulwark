package com.en001.bulwark.client.visual;

import com.en001.bulwark.shape.ShapeKind;
import com.en001.bulwark.shape.ShapeSpec;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ShapeCoords {
    public static final int HEIGHT = 0, AXIAL = 1, AZIMUTH = 2, POLAR = 3, ZONE = 4, EDGE = 5, EMITTER = 6, SHELL = 7,
            CONTACT = 8, COUNT = 9;
    public static final List<String> NAMES = List.of("height", "axial", "azimuth", "polar", "zone", "edge", "emitter",
            "shell", "contact");

    public float[][] c = new float[COUNT][0];
    public float[] au = new float[0], alen = new float[0];
    public final Strip strip = new Strip();
    public double groundY = Double.NaN;
    private int size;
    private boolean[] pole = new boolean[0];

    public static int coord(String name) {
        int i = NAMES.indexOf(name);
        return i < 0 ? HEIGHT : i;
    }

    public static final class Strip {
        public int count;
        public float[] px = new float[0], py = new float[0], pz = new float[0], nx = new float[0], ny = new float[0],
                nz = new float[0], alpha = new float[0];
        public byte[] kind = new byte[0];
        public int[] follow = new int[0];
        public int[] segment = new int[0];
        int cap;

        void clear() {
            count = 0;
        }

        void ensure(int tris) {
            int n = tris * 3;
            if (px.length >= n) {
                return;
            }
            int m = Math.max(n, px.length * 2);
            px = java.util.Arrays.copyOf(px, m);
            py = java.util.Arrays.copyOf(py, m);
            pz = java.util.Arrays.copyOf(pz, m);
            nx = java.util.Arrays.copyOf(nx, m);
            ny = java.util.Arrays.copyOf(ny, m);
            nz = java.util.Arrays.copyOf(nz, m);
            alpha = java.util.Arrays.copyOf(alpha, m);
            kind = java.util.Arrays.copyOf(kind, m);
            follow = java.util.Arrays.copyOf(follow, m);
            segment = java.util.Arrays.copyOf(segment, m);
        }

        void vertex(int i, double x, double y, double z, double nnx, double nny, double nnz, double a, int k, int f, int seg) {
            px[i] = (float) x;
            py[i] = (float) y;
            pz[i] = (float) z;
            nx[i] = (float) nnx;
            ny[i] = (float) nny;
            nz[i] = (float) nnz;
            alpha[i] = (float) a;
            kind[i] = (byte) k;
            follow[i] = f;
            segment[i] = seg;
        }

        void quad(double[] p0, double[] p1, double[] p2, double[] p3, int k, int seg) {
            ensure(count + 2);
            double[][] t = {p0, p1, p2, p0, p2, p3};
            for (int i = 0; i < 6; i++) {
                double[] p = t[i];
                vertex(count * 3 + i, p[0], p[1], p[2], p[3], p[4], p[5], p[6], k, (int) p[7], p.length > 8 ? (int) p[8] : seg);
            }
            count += 2;
        }
    }

    public void compute(int count, float[] px, float[] py, float[] pz, float[] vnx, float[] vny, float[] vnz,
                        ShapeSpec spec, DomeMesh.Fit dome, int weakZone, boolean onShip) {
        compute(count, px, py, pz, vnx, vny, vnz, spec, dome, weakZone, onShip, false);
    }

    private boolean closedHull;

    public void compute(int count, float[] px, float[] py, float[] pz, float[] vnx, float[] vny, float[] vnz,
                        ShapeSpec spec, DomeMesh.Fit dome, int weakZone, boolean onShip, boolean closedHull) {
        this.closedHull = closedHull;
        int n = count * 3;
        if (size < n) {
            for (int i = 0; i < COUNT; i++) {
                c[i] = new float[n];
            }
            au = new float[n];
            alen = new float[n];
            size = n;
        }
        double minX = 1e9, minY = 1e9, minZ = 1e9, maxX = -1e9, maxY = -1e9, maxZ = -1e9;
        for (int v = 0; v < n; v++) {
            minX = Math.min(minX, px[v]);
            minY = Math.min(minY, py[v]);
            minZ = Math.min(minZ, pz[v]);
            maxX = Math.max(maxX, px[v]);
            maxY = Math.max(maxY, py[v]);
            maxZ = Math.max(maxZ, pz[v]);
        }
        ShapeKind kind = spec == null ? (dome != null ? ShapeKind.DOME : ShapeKind.HULL) : spec.kind();
        double cx, cy, cz, ax = 0, ay = 1, az = 0, radius;
        if (spec != null) {
            cx = spec.cx();
            cy = spec.cy();
            cz = spec.cz();
            if (kind == ShapeKind.CAP || kind == ShapeKind.CAPSULE || kind == ShapeKind.CONE) {
                ax = spec.dx();
                ay = spec.dy();
                az = spec.dz();
            }
            radius = Math.max(0.5, Math.max(spec.ax(), Math.max(spec.ay(), spec.az())));
        } else if (dome != null) {
            cx = dome.cx();
            cy = dome.cy();
            cz = dome.cz();
            radius = dome.radius();
        } else {
            cx = (minX + maxX) / 2;
            cy = (minY + maxY) / 2;
            cz = (minZ + maxZ) / 2;
            radius = Math.max(0.5, Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ)) / 2);
        }
        double[] e1 = perpendicular(ax, ay, az);
        double e2x = ay * e1[2] - az * e1[1], e2y = az * e1[0] - ax * e1[2], e2z = ax * e1[1] - ay * e1[0];
        double[] wf = kind == ShapeKind.WALL && spec != null ? spec.wallFrame() : null;
        double h = Math.max(1e-3, maxY - minY);
        double maxEmit = 1e-3;
        float[] height = c[HEIGHT], axial = c[AXIAL], azim = c[AZIMUTH], polar = c[POLAR], zone = c[ZONE],
                emit = c[EMITTER], shell = c[SHELL];
        double innerScale = spec != null && spec.inner() > 0 ? (1 + 1 / spec.inner()) / 2 : 0;
        if (pole.length < n) {
            pole = new boolean[n];
        }
        ShapeSpec outer = spec != null && spec.inner() > 0 ? spec.withInner(0) : null;
        for (int v = 0; v < n; v++) {
            double qx = px[v] - cx, qy = py[v] - cy, qz = pz[v] - cz;
            height[v] = (float) ((py[v] - minY) / h);
            double along = qx * ax + qy * ay + qz * az;
            double rx = qx - along * ax, ry = qy - along * ay, rz = qz - along * az;
            double ang = Math.atan2(rx * e2x + ry * e2y + rz * e2z, rx * e1[0] + ry * e1[1] + rz * e1[2]);
            pole[v] = rx * rx + ry * ry + rz * rz < 1e-8 * radius * radius + 1e-10;
            double azimuth = ang / (2 * Math.PI) + 0.5;
            double len = Math.sqrt(qx * qx + qy * qy + qz * qz);
            double theta = len < 1e-6 ? 0 : Math.acos(Math.max(-1, Math.min(1, along / len)));
            double ax01, pol, arc;
            switch (kind) {
                case SPHERE -> {
                    ax01 = (along + radius) / (2 * radius);
                    pol = theta / Math.PI;
                    arc = theta * radius;
                }
                case DOME -> {
                    double r0 = spec != null ? spec.ax() : radius;
                    ax01 = along / r0;
                    pol = theta / (Math.PI / 2);
                    arc = theta * r0;
                }
                case CAP -> {
                    double r0 = spec.ax(), a0 = spec.angle();
                    double low = r0 * Math.cos(a0);
                    ax01 = (along - low) / Math.max(1e-3, r0 - low);
                    pol = theta / Math.max(1e-3, a0);
                    arc = theta * r0;
                }
                case CAPSULE -> {
                    double ext = spec.len() + spec.r();
                    ax01 = (along + ext) / (2 * ext);
                    pol = Math.abs(along) / ext;
                    arc = along + ext;
                }
                case CONE -> {
                    ax01 = along / Math.max(1e-3, spec.ax());
                    pol = 1 - ax01;
                    arc = spec.ax() - along;
                }
                case BAND -> {
                    ax01 = (along + spec.ay()) / (2 * spec.ay());
                    pol = 1 - ax01;
                    arc = along + spec.ay();
                }
                case ROUNDED_BOX -> {
                    ax01 = (qy + spec.ay()) / (2 * spec.ay());
                    pol = 1 - ax01;
                    arc = qy + spec.ay();
                }
                case WALL -> {
                    double u = qx * wf[0] + qy * wf[1] + qz * wf[2], w = qx * wf[3] + qy * wf[4] + qz * wf[5];
                    ax01 = (w + spec.ay()) / (2 * spec.ay());
                    azimuth = (u + spec.ax()) / (2 * spec.ax());
                    pol = 1 - Math.abs(u) / Math.max(1e-3, spec.ax());
                    arc = w + spec.ay();
                }
                default -> {
                    ax01 = height[v];
                    pol = 1 - height[v];
                    arc = py[v] - minY;
                }
            }
            axial[v] = (float) clamp01(ax01);
            polar[v] = (float) clamp01(pol);
            azim[v] = (float) (azimuth - Math.floor(azimuth));
            alen[v] = (float) arc;
            zone[v] = spec == null || weakZone < 0 ? 0f : (float) zoneWeight(spec, weakZone, px[v], py[v], pz[v]);
            double ex = px[v] - 0.5, ey = py[v] - 0.5, ez = pz[v] - 0.5;
            double ed = Math.sqrt(ex * ex + ey * ey + ez * ez);
            emit[v] = (float) ed;
            maxEmit = Math.max(maxEmit, ed);
            if (outer != null) {
                double sx = cx + qx * innerScale, sy = cy + qy * innerScale, sz = cz + qz * innerScale;
                shell[v] = outer.contains(sx, sy, sz) ? 1f : 0f;
            } else {
                shell[v] = 0f;
            }
        }
        for (int v = 0; v < n; v++) {
            emit[v] = (float) (emit[v] / maxEmit);
        }
        for (int t = 0; t < count; t++) {
            int a = t * 3;
            float lo = 2, hi = -1;
            for (int k = 0; k < 3; k++) {
                if (!pole[a + k]) {
                    lo = Math.min(lo, azim[a + k]);
                    hi = Math.max(hi, azim[a + k]);
                }
            }
            float sum = 0;
            int m = 0;
            for (int k = 0; k < 3; k++) {
                if (!pole[a + k]) {
                    au[a + k] = hi - lo > 0.5f && azim[a + k] < 0.5f ? azim[a + k] + 1f : azim[a + k];
                    sum += au[a + k];
                    m++;
                }
            }
            for (int k = 0; k < 3; k++) {
                if (pole[a + k]) {
                    au[a + k] = m > 0 ? sum / m : azim[a + k];
                }
            }
        }
        edgesAndContact(count, px, py, pz, vnx, vny, vnz, minY, radius, onShip, kind);
    }

    private static double clamp01(double x) {
        return Math.max(0, Math.min(1, x));
    }

    private static double smooth(double e0, double e1, double x) {
        double t = clamp01((x - e0) / (e1 - e0));
        return t * t * (3 - 2 * t);
    }

    private static double[] perpendicular(double ax, double ay, double az) {
        double ux = 0, uy = 0, uz = 1;
        if (Math.abs(az) > 0.9) {
            ux = 1;
            uz = 0;
        }
        double px = ay * uz - az * uy, py = az * ux - ax * uz, pz = ax * uy - ay * ux;
        double l = Math.sqrt(px * px + py * py + pz * pz);
        return new double[]{px / l, py / l, pz / l};
    }

    static double zoneWeight(ShapeSpec s, int weakZone, double x, double y, double z) {
        ShapeSpec.Zone want = ShapeSpec.Zone.values()[weakZone];
        double px = x - s.cx(), py = y - s.cy(), pz = z - s.cz();
        switch (s.kind()) {
            case DOME:
                return want == ShapeSpec.Zone.RIM ? 1 - smooth(0.12 * s.ax(), 0.26 * s.ax(), py) : 0;
            case CAP: {
                if (want != ShapeSpec.Zone.RIM) {
                    return 0;
                }
                double l = Math.sqrt(px * px + py * py + pz * pz);
                if (l < 1e-6) {
                    return 0;
                }
                double a = Math.acos(Math.max(-1, Math.min(1, (px * s.dx() + py * s.dy() + pz * s.dz()) / l)));
                return smooth(0.72 * s.angle(), 0.86 * s.angle(), a);
            }
            case CAPSULE:
                return want == ShapeSpec.Zone.CAP_END
                        ? smooth(s.len() - 0.15 * s.r(), s.len() + 0.35 * s.r(), Math.abs(px * s.dx() + py * s.dy() + pz * s.dz())) : 0;
            case ROUNDED_BOX: {
                if (want != ShapeSpec.Zone.CORNER) {
                    return 0;
                }
                double m = Math.max(0.5, s.r());
                double wx = smooth(s.ax() - m - 0.6, s.ax() - m * 0.4, Math.abs(px));
                double wy = smooth(s.ay() - m - 0.6, s.ay() - m * 0.4, Math.abs(py));
                double wz = smooth(s.az() - m - 0.6, s.az() - m * 0.4, Math.abs(pz));
                return Math.max(wx * wy, Math.max(wy * wz, wx * wz));
            }
            case WALL: {
                if (want != ShapeSpec.Zone.EDGE) {
                    return 0;
                }
                double[] f = s.wallFrame();
                double u = Math.abs(px * f[0] + py * f[1] + pz * f[2]);
                double v = Math.abs(px * f[3] + py * f[4] + pz * f[5]);
                return Math.max(smooth(0.76 * s.ax(), 0.9 * s.ax(), u), smooth(0.76 * s.ay(), 0.9 * s.ay(), v));
            }
            case BAND:
                return want == ShapeSpec.Zone.RIM ? smooth(0.58 * s.ay(), 0.8 * s.ay(), py) : 0;
            case CONE: {
                double t = (px * s.dx() + py * s.dy() + pz * s.dz()) / Math.max(1e-6, s.ax());
                if (want == ShapeSpec.Zone.RIM) {
                    return 1 - smooth(0.12, 0.26, t);
                }
                return want == ShapeSpec.Zone.CAP_END ? smooth(0.74, 0.88, t) : 0;
            }
            default:
                return 0;
        }
    }

    private void edgesAndContact(int count, float[] px, float[] py, float[] pz, float[] vnx, float[] vny, float[] vnz,
                                 double minY, double radius, boolean onShip, ShapeKind kind) {
        int n = count * 3;
        float[] edge = c[EDGE], contact = c[CONTACT];
        strip.clear();
        Map<Long, Long> uses = new HashMap<>(n * 2);
        long[] key = new long[n];
        for (int v = 0; v < n; v++) {
            key[v] = FieldRenderer.FieldMesh.weldKey(px[v], py[v], pz[v]);
        }
        for (int t = 0; t < count; t++) {
            for (int k = 0; k < 3; k++) {
                long e = edgeKey(key[t * 3 + k], key[t * 3 + (k + 1) % 3]);
                uses.merge(e, 1L, Long::sum);
            }
        }
        double width = Math.max(0.6, Math.min(2.5, 0.09 * radius));
        List<double[]> segs = new ArrayList<>();
        double ribbon = Math.max(0.22, Math.min(0.6, 0.035 * radius));
        double groundCut = onShip ? Double.NaN : Math.max(0.0, minY) + 0.04;
        boolean reachesGround = !onShip && minY <= 1.0;
        groundY = reachesGround ? groundCut : Double.NaN;
        Map<Long, Integer> openIndex = new HashMap<>();
        List<double[]> openNodes = new ArrayList<>();
        List<int[]> openEdges = new ArrayList<>();
        Map<Long, Integer> skirtIndex = new HashMap<>();
        List<double[]> skirtNodes = new ArrayList<>();
        List<int[]> skirtEdges = new ArrayList<>();
        for (int t = 0; t < count; t++) {
            for (int k = 0; k < 3; k++) {
                int a = t * 3 + k, b = t * 3 + (k + 1) % 3, o = t * 3 + (k + 2) % 3;
                if (closedHull || uses.get(edgeKey(key[a], key[b])) != 1L) {
                    continue;
                }
                segs.add(new double[]{px[a], py[a], pz[a], px[b], py[b], pz[b]});
                boolean onGround = reachesGround && py[a] <= groundCut + 0.02 && py[b] <= groundCut + 0.02;
                if (onGround) {
                    int sa = node(skirtIndex, skirtNodes, key[a], new double[]{px[a], py[a], pz[a], vnx[a], vny[a], vnz[a], a});
                    int sb = node(skirtIndex, skirtNodes, key[b], new double[]{px[b], py[b], pz[b], vnx[b], vny[b], vnz[b], b});
                    if (sa != sb) {
                        skirtEdges.add(new int[]{sa, sb});
                    }
                    continue;
                }
                double ex = px[b] - px[a], ey = py[b] - py[a], ez = pz[b] - pz[a];
                double el = Math.sqrt(ex * ex + ey * ey + ez * ez);
                if (el < 1e-5) {
                    continue;
                }
                ex /= el;
                ey /= el;
                ez /= el;
                double ox = px[o] - px[a], oy = py[o] - py[a], oz = pz[o] - pz[a];
                double d = ox * ex + oy * ey + oz * ez;
                double ix = ox - d * ex, iy = oy - d * ey, iz = oz - d * ez;
                double il = Math.sqrt(ix * ix + iy * iy + iz * iz);
                if (il < 1e-6) {
                    continue;
                }
                ix /= il;
                iy /= il;
                iz /= il;
                int na = node(openIndex, openNodes, key[a], new double[]{px[a], py[a], pz[a], vnx[a], vny[a], vnz[a], 0, 0, 0, a});
                int nb = node(openIndex, openNodes, key[b], new double[]{px[b], py[b], pz[b], vnx[b], vny[b], vnz[b], 0, 0, 0, b});
                if (na == nb) {
                    continue;
                }
                for (int nn : new int[]{na, nb}) {
                    double[] nd = openNodes.get(nn);
                    nd[6] += ix;
                    nd[7] += iy;
                    nd[8] += iz;
                }
                openEdges.add(new int[]{na, nb});
            }
        }
        for (double[] nd : openNodes) {
            double l = Math.sqrt(nd[6] * nd[6] + nd[7] * nd[7] + nd[8] * nd[8]);
            if (l > 1e-9) {
                nd[6] /= l;
                nd[7] /= l;
                nd[8] /= l;
            }
        }
        double[][] ribbonRows = {{-ribbon * 0.45, 0}, {0, 1}, {ribbon * 0.4, 0.35}, {ribbon, 0}};
        for (int[] e : openEdges) {
            double[] na = openNodes.get(e[0]), nb = openNodes.get(e[1]);
            for (int r = 0; r + 1 < ribbonRows.length; r++) {
                strip.quad(ribbonPoint(na, ribbonRows[r]), ribbonPoint(nb, ribbonRows[r]), ribbonPoint(nb, ribbonRows[r + 1]),
                        ribbonPoint(na, ribbonRows[r + 1]), 0, -1);
            }
        }
        skirtFloor = reachesGround ? Math.floor(minY) + 0.02 : Double.NaN;
        if (reachesGround && minY - Math.floor(minY) > 0.08) {
            for (int[] e : skirtEdges) {
                double[] na = skirtNodes.get(e[0]), nb = skirtNodes.get(e[1]);
                double[] a0 = pt(na[0], na[1], na[2], na[3], na[4], na[5], 0.45, (int) na[6]);
                double[] b0 = pt(nb[0], nb[1], nb[2], nb[3], nb[4], nb[5], 0.45, (int) nb[6]);
                double[] a1 = pt(na[0], skirtFloor, na[2], na[3], na[4], na[5], 0.75, -1);
                double[] b1 = pt(nb[0], skirtFloor, nb[2], nb[3], nb[4], nb[5], 0.75, -1);
                strip.quad(a0, b0, b1, a1, 2, -1);
            }
        }
        groundNodeCount = 0;
        if (reachesGround) {
            double g = groundCut;
            double flare = Math.max(0.6, Math.min(2.2, 0.1 * radius));
            Map<Long, Integer> gIndex = new HashMap<>();
            List<double[]> gNodes = new ArrayList<>();
            List<int[]> gEdges = new ArrayList<>();
            for (int t = 0; t < count; t++) {
                int base = t * 3;
                double[][] hits = new double[2][];
                int found = 0;
                for (int k = 0; k < 3 && found < 2; k++) {
                    int a = base + k, b = base + (k + 1) % 3;
                    double da = py[a] - g, db = py[b] - g;
                    if ((da < 0) == (db < 0)) {
                        continue;
                    }
                    double sp = da / (da - db);
                    hits[found++] = new double[]{px[a] + (px[b] - px[a]) * sp, pz[a] + (pz[b] - pz[a]) * sp,
                            vnx[a] + (vnx[b] - vnx[a]) * sp, vnz[a] + (vnz[b] - vnz[a]) * sp};
                }
                if (found < 2) {
                    continue;
                }
                double[] p = hits[0], q = hits[1];
                double ox = (p[2] + q[2]) / 2, oz = (p[3] + q[3]) / 2;
                double ol = Math.sqrt(ox * ox + oz * oz);
                if (ol < 1e-4) {
                    continue;
                }
                int np = node(gIndex, gNodes, FieldRenderer.FieldMesh.weldKey((float) p[0], (float) g, (float) p[1]),
                        new double[]{p[0], p[1], 0, 0});
                int nq = node(gIndex, gNodes, FieldRenderer.FieldMesh.weldKey((float) q[0], (float) g, (float) q[1]),
                        new double[]{q[0], q[1], 0, 0});
                if (np == nq) {
                    continue;
                }
                for (int nn : new int[]{np, nq}) {
                    double[] nd = gNodes.get(nn);
                    nd[2] += ox / ol;
                    nd[3] += oz / ol;
                }
                gEdges.add(new int[]{np, nq});
            }
            int nodes = gNodes.size();
            groundNodeCount = nodes;
            groundNX = new float[nodes];
            groundNZ = new float[nodes];
            int[] degree = new int[nodes];
            for (int[] e : gEdges) {
                degree[e[0]]++;
                degree[e[1]]++;
            }
            groundNeighbors = new int[nodes][];
            for (int i = 0; i < nodes; i++) {
                groundNeighbors[i] = new int[degree[i]];
                degree[i] = 0;
            }
            for (int[] e : gEdges) {
                groundNeighbors[e[0]][degree[e[0]]++] = e[1];
                groundNeighbors[e[1]][degree[e[1]]++] = e[0];
            }
            for (int i = 0; i < nodes; i++) {
                double[] nd = gNodes.get(i);
                double l = Math.sqrt(nd[2] * nd[2] + nd[3] * nd[3]);
                if (l > 1e-9) {
                    nd[2] /= l;
                    nd[3] /= l;
                }
                groundNX[i] = (float) nd[0];
                groundNZ[i] = (float) nd[1];
            }
            double[][] rows = {{-0.28, 0}, {0, 1}, {0.16, 0.58}, {0.42, 0.22}, {1, 0}};
            double y = g - 0.02;
            for (int[] e : gEdges) {
                double[] na = gNodes.get(e[0]), nb = gNodes.get(e[1]);
                for (int r = 0; r + 1 < rows.length; r++) {
                    strip.quad(flarePoint(na, rows[r], flare, y, e[0]), flarePoint(nb, rows[r], flare, y, e[1]),
                            flarePoint(nb, rows[r + 1], flare, y, e[1]), flarePoint(na, rows[r + 1], flare, y, e[0]), 1, -1);
                }
            }
        }
        flareSegments = groundNodeCount;
        Map<Long, List<double[]>> grid = new HashMap<>();
        double cell = Math.max(0.5, width);
        for (double[] s : segs) {
            int x0 = (int) Math.floor((Math.min(s[0], s[3]) - width) / cell), x1 = (int) Math.floor((Math.max(s[0], s[3]) + width) / cell);
            int y0 = (int) Math.floor((Math.min(s[1], s[4]) - width) / cell), y1 = (int) Math.floor((Math.max(s[1], s[4]) + width) / cell);
            int z0 = (int) Math.floor((Math.min(s[2], s[5]) - width) / cell), z1 = (int) Math.floor((Math.max(s[2], s[5]) + width) / cell);
            for (int x = x0; x <= x1; x++) {
                for (int y = y0; y <= y1; y++) {
                    for (int z = z0; z <= z1; z++) {
                        grid.computeIfAbsent(cellKey(x, y, z), kk -> new ArrayList<>()).add(s);
                    }
                }
            }
        }
        Map<Long, Float> done = new HashMap<>(n);
        double contactWidth = Math.max(0.8, Math.min(2.5, 0.12 * radius));
        for (int v = 0; v < n; v++) {
            Float cached = done.get(key[v]);
            float e;
            if (cached != null) {
                e = cached;
            } else {
                double best = width;
                List<double[]> near = grid.get(cellKey((int) Math.floor(px[v] / cell), (int) Math.floor(py[v] / cell),
                        (int) Math.floor(pz[v] / cell)));
                if (near != null) {
                    for (double[] s : near) {
                        best = Math.min(best, segmentDistance(px[v], py[v], pz[v], s));
                    }
                }
                e = (float) (1 - smooth(0, width, best));
                done.put(key[v], e);
            }
            edge[v] = e;
            contact[v] = reachesGround && py[v] >= groundCut - 0.1
                    ? (float) (1 - smooth(0, contactWidth, py[v] - groundCut)) : 0f;
        }
    }

    public int flareSegments;
    public int groundNodeCount;
    public float[] groundNX = new float[0], groundNZ = new float[0];
    public int[][] groundNeighbors = new int[0][];
    public double skirtFloor = Double.NaN;

    private static int node(Map<Long, Integer> index, List<double[]> nodes, long key, double[] data) {
        Integer i = index.get(key);
        if (i != null) {
            return i;
        }
        nodes.add(data);
        index.put(key, nodes.size() - 1);
        return nodes.size() - 1;
    }

    private static double[] ribbonPoint(double[] nd, double[] row) {
        return pt(nd[0] + nd[6] * row[0], nd[1] + nd[7] * row[0], nd[2] + nd[8] * row[0], nd[3], nd[4], nd[5], row[1], (int) nd[9]);
    }

    private static double[] flarePoint(double[] nd, double[] row, double flare, double y, int node) {
        return new double[]{nd[0] + nd[2] * row[0] * flare, y, nd[1] + nd[3] * row[0] * flare, 0, 1, 0, row[1], -1, node};
    }

    private static double[] pt(double x, double y, double z, double nx, double ny, double nz, double alpha, int follow) {
        return new double[]{x, y, z, nx, ny, nz, alpha, follow};
    }

    private static long edgeKey(long a, long b) {
        long lo = Math.min(a, b), hi = Math.max(a, b);
        return lo * 0x9E3779B97F4A7C15L ^ Long.rotateLeft(hi, 31);
    }

    private static long cellKey(int x, int y, int z) {
        return ((long) (x & 0x1FFFFF) << 42) | ((long) (y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }

    private static double segmentDistance(double x, double y, double z, double[] s) {
        double dx = s[3] - s[0], dy = s[4] - s[1], dz = s[5] - s[2];
        double l2 = dx * dx + dy * dy + dz * dz;
        double t = l2 < 1e-12 ? 0 : Math.max(0, Math.min(1, ((x - s[0]) * dx + (y - s[1]) * dy + (z - s[2]) * dz) / l2));
        double qx = s[0] + dx * t - x, qy = s[1] + dy * t - y, qz = s[2] + dz * t - z;
        return Math.sqrt(qx * qx + qy * qy + qz * qz);
    }
}
