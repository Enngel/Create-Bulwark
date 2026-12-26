package com.en001.bulwark.shape;

public record ShapeSpec(ShapeKind kind,
                        double cx, double cy, double cz,
                        double ax, double ay, double az,
                        double r, double len,
                        double dx, double dy, double dz,
                        double angle, double inner) {

    public enum Zone {BODY, RIM, CAP_END, CORNER, EDGE}

    private static final double EPS = 1.0e-6;

    public static ShapeSpec sphere(double cx, double cy, double cz, double radius) {
        return new ShapeSpec(ShapeKind.SPHERE, cx, cy, cz, radius, radius, radius, 0, 0, 0, 1, 0, 0, 0);
    }

    public static ShapeSpec dome(double cx, double cy, double cz, double radius) {
        return new ShapeSpec(ShapeKind.DOME, cx, cy, cz, radius, radius, radius, 0, 0, 0, 1, 0, 0, 0);
    }

    public static ShapeSpec capsule(double cx, double cy, double cz, double[] axis, double halfLen, double radius) {
        double[] a = unit(axis);
        return new ShapeSpec(ShapeKind.CAPSULE, cx, cy, cz, radius + halfLen, radius, radius, radius, halfLen, a[0], a[1], a[2], 0, 0);
    }

    public static ShapeSpec roundedBox(double cx, double cy, double cz, double hx, double hy, double hz, double corner) {
        double rr = Math.max(0.0, Math.min(corner, Math.min(hx, Math.min(hy, hz))));
        return new ShapeSpec(ShapeKind.ROUNDED_BOX, cx, cy, cz, hx, hy, hz, rr, 0, 0, 1, 0, 0, 0);
    }

    public static ShapeSpec band(double cx, double cy, double cz, double radius, double halfHeight) {
        return new ShapeSpec(ShapeKind.BAND, cx, cy, cz, radius, halfHeight, radius, 0, 0, 0, 1, 0, 0, 0);
    }

    public static ShapeSpec cap(double cx, double cy, double cz, double radius, double[] dir, double halfAngle) {
        double[] d = unit(dir);
        double a = Math.max(0.05, Math.min(Math.PI, halfAngle));
        return new ShapeSpec(ShapeKind.CAP, cx, cy, cz, radius, radius, radius, 0, 0, d[0], d[1], d[2], a, 0);
    }

    public static ShapeSpec wall(double cx, double cy, double cz, double[] normal, double halfWidth, double halfHeight) {
        double[] n = unit(normal);
        return new ShapeSpec(ShapeKind.WALL, cx, cy, cz, halfWidth, halfHeight, 0, 0, 0, n[0], n[1], n[2], 0, 0);
    }

    public static ShapeSpec cone(double cx, double cy, double cz, double[] dir, double length, double baseRadius) {
        double[] d = unit(dir);
        double l = Math.max(0.5, length), rr = Math.max(0.5, baseRadius);
        return new ShapeSpec(ShapeKind.CONE, cx, cy, cz, l, l, l, rr, 0, d[0], d[1], d[2], Math.atan2(rr, l), 0);
    }

    public static ShapeSpec hull() {
        return new ShapeSpec(ShapeKind.HULL, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0);
    }

    public ShapeSpec withInner(double factor) {
        return new ShapeSpec(kind, cx, cy, cz, ax, ay, az, r, len, dx, dy, dz, angle, Math.max(0.0, Math.min(0.95, factor)));
    }

    public ShapeSpec translated(double x, double y, double z) {
        if (kind == ShapeKind.HULL || (x == 0 && y == 0 && z == 0)) {
            return this;
        }
        return new ShapeSpec(kind, cx + x, cy + y, cz + z, ax, ay, az, r, len, dx, dy, dz, angle, inner);
    }

    public ShapeSpec scaled(double f) {
        return new ShapeSpec(kind, cx, cy, cz, ax * f, ay * f, az * f, r * f, len * f, dx, dy, dz, angle, 0);
    }

    public boolean contains(double x, double y, double z) {
        double px = x - cx, py = y - cy, pz = z - cz;
        switch (kind) {
            case SPHERE:
                return px * px + py * py + pz * pz <= ax * ax + EPS;
            case DOME:
                return py >= -EPS && px * px + py * py + pz * pz <= ax * ax + EPS;
            case CAPSULE: {
                double t = clamp(px * dx + py * dy + pz * dz, -len, len);
                double qx = px - dx * t, qy = py - dy * t, qz = pz - dz * t;
                return qx * qx + qy * qy + qz * qz <= r * r + EPS;
            }
            case ROUNDED_BOX: {
                double qx = Math.abs(px), qy = Math.abs(py), qz = Math.abs(pz);
                if (qx > ax + EPS || qy > ay + EPS || qz > az + EPS) {
                    return false;
                }
                double ex = Math.max(0, qx - (ax - r)), ey = Math.max(0, qy - (ay - r)), ez = Math.max(0, qz - (az - r));
                return ex * ex + ey * ey + ez * ez <= r * r + EPS;
            }
            case BAND:
                return px * px + pz * pz <= ax * ax + EPS && Math.abs(py) <= ay + EPS;
            case CAP: {
                double l2 = px * px + py * py + pz * pz;
                if (l2 > ax * ax + EPS) {
                    return false;
                }
                if (l2 < EPS) {
                    return true;
                }
                double cos = (px * dx + py * dy + pz * dz) / Math.sqrt(l2);
                return cos >= Math.cos(angle) - EPS;
            }
            case CONE: {
                double t = px * dx + py * dy + pz * dz;
                if (t < -EPS || t > ax + EPS) {
                    return false;
                }
                double rho2 = Math.max(0, px * px + py * py + pz * pz - t * t);
                double allowed = r * (1 - Math.max(0, t) / ax);
                return rho2 <= allowed * allowed + EPS;
            }
            case WALL: {
                double[] f = wallFrame();
                double s = px * dx + py * dy + pz * dz;
                double u = px * f[0] + py * f[1] + pz * f[2];
                double v = px * f[3] + py * f[4] + pz * f[5];
                return s <= EPS && Math.abs(u) <= ax + EPS && Math.abs(v) <= ay + EPS;
            }
            default:
                return false;
        }
    }

    public boolean containsBlock(int x, int y, int z) {
        for (int i = 0; i < 8; i++) {
            if (!contains(x + (i & 1), y + ((i >> 1) & 1), z + ((i >> 2) & 1))) {
                return false;
            }
        }
        return true;
    }

    public Zone zone(double x, double y, double z) {
        double px = x - cx, py = y - cy, pz = z - cz;
        switch (kind) {
            case DOME:
                return py < 0.2 * ax ? Zone.RIM : Zone.BODY;
            case CAP: {
                double l = Math.sqrt(px * px + py * py + pz * pz);
                if (l < EPS) {
                    return Zone.BODY;
                }
                double a = Math.acos(clamp((px * dx + py * dy + pz * dz) / l, -1, 1));
                return a > 0.8 * angle ? Zone.RIM : Zone.BODY;
            }
            case CAPSULE:
                return Math.abs(px * dx + py * dy + pz * dz) > len ? Zone.CAP_END : Zone.BODY;
            case ROUNDED_BOX: {
                double m = Math.max(0.5, r);
                int near = (Math.abs(px) > ax - m ? 1 : 0) + (Math.abs(py) > ay - m ? 1 : 0) + (Math.abs(pz) > az - m ? 1 : 0);
                return near >= 2 ? Zone.CORNER : Zone.BODY;
            }
            case WALL: {
                double[] f = wallFrame();
                double u = Math.abs(px * f[0] + py * f[1] + pz * f[2]);
                double v = Math.abs(px * f[3] + py * f[4] + pz * f[5]);
                return u > 0.85 * ax || v > 0.85 * ay ? Zone.EDGE : Zone.BODY;
            }
            case BAND:
                return py > 0.7 * ay ? Zone.RIM : Zone.BODY;
            case CONE: {
                double t = (px * dx + py * dy + pz * dz) / Math.max(EPS, ax);
                return t < 0.2 ? Zone.RIM : t > 0.8 ? Zone.CAP_END : Zone.BODY;
            }
            default:
                return Zone.BODY;
        }
    }

    public double[] wallFrame() {
        double[] up = Math.abs(dy) > 0.9 ? new double[]{0, 0, 1} : new double[]{0, 1, 0};
        double[] right = unit(cross(up, new double[]{dx, dy, dz}));
        double[] u2 = cross(new double[]{dx, dy, dz}, right);
        return new double[]{right[0], right[1], right[2], u2[0], u2[1], u2[2]};
    }

    public double[] bounds() {
        switch (kind) {
            case SPHERE:
                return box(cx, cy, cz, ax, ax, ax);
            case DOME:
                return new double[]{cx - ax, cy, cz - ax, cx + ax, cy + ax, cz + ax};
            case CAPSULE: {
                double ex = Math.abs(dx) * len + r, ey = Math.abs(dy) * len + r, ez = Math.abs(dz) * len + r;
                return box(cx, cy, cz, ex, ey, ez);
            }
            case ROUNDED_BOX:
                return box(cx, cy, cz, ax, ay, az);
            case BAND:
                return box(cx, cy, cz, ax, ay, ax);
            case CAP:
                return box(cx, cy, cz, ax, ax, ax);
            case CONE: {
                double[] b = new double[6];
                double[] c0 = {cx, cy, cz}, d0 = {dx, dy, dz};
                for (int i = 0; i < 3; i++) {
                    double ext = r * Math.sqrt(Math.max(0, 1 - d0[i] * d0[i]));
                    double tip = c0[i] + d0[i] * ax;
                    b[i] = Math.min(c0[i] - ext, tip);
                    b[i + 3] = Math.max(c0[i] + ext, tip);
                }
                return b;
            }
            case WALL: {
                double[] f = wallFrame();
                double ex = Math.abs(f[0]) * ax + Math.abs(f[3]) * ay + 0.05;
                double ey = Math.abs(f[1]) * ax + Math.abs(f[4]) * ay + 0.05;
                double ez = Math.abs(f[2]) * ax + Math.abs(f[5]) * ay + 0.05;
                return box(cx, cy, cz, ex, ey, ez);
            }
            default:
                return box(cx, cy, cz, 0.5, 0.5, 0.5);
        }
    }

    public double[] closest(double x, double y, double z) {
        double px = x - cx, py = y - cy, pz = z - cz;
        switch (kind) {
            case SPHERE:
                return radial(0, 0, 0, px, py, pz, ax);
            case DOME: {
                if (py >= 0) {
                    return radial(0, 0, 0, px, py, pz, ax);
                }
                double h = Math.sqrt(px * px + pz * pz);
                double ux = h < EPS ? 1 : px / h, uz = h < EPS ? 0 : pz / h;
                return new double[]{cx + ux * ax, cy, cz + uz * ax, ux, 0, uz};
            }
            case CAPSULE: {
                double t = clamp(px * dx + py * dy + pz * dz, -len, len);
                return radial(dx * t, dy * t, dz * t, px, py, pz, r);
            }
            case ROUNDED_BOX:
                return closestOnBox(px, py, pz);
            default:
                return null;
        }
    }

    private double[] radial(double ox, double oy, double oz, double px, double py, double pz, double radius) {
        double ux = px - ox, uy = py - oy, uz = pz - oz;
        double l = Math.sqrt(ux * ux + uy * uy + uz * uz);
        if (l < EPS) {
            double[] side = kind == ShapeKind.CAPSULE && Math.abs(dy) > 0.9 ? new double[]{1, 0, 0} : new double[]{0, 1, 0};
            ux = side[0];
            uy = side[1];
            uz = side[2];
            l = 1;
        }
        ux /= l;
        uy /= l;
        uz /= l;
        return new double[]{cx + ox + ux * radius, cy + oy + uy * radius, cz + oz + uz * radius, ux, uy, uz};
    }

    private double[] closestOnBox(double px, double py, double pz) {
        double ix = ax - r, iy = ay - r, iz = az - r;
        double sx = px < 0 ? -1 : 1, sy = py < 0 ? -1 : 1, sz = pz < 0 ? -1 : 1;
        double qx = Math.abs(px) - ix, qy = Math.abs(py) - iy, qz = Math.abs(pz) - iz;
        if (qx <= 0 && qy <= 0 && qz <= 0) {
            if (qx >= qy && qx >= qz) {
                return new double[]{cx + sx * ax, cy + py, cz + pz, sx, 0, 0};
            }
            if (qy >= qz) {
                return new double[]{cx + px, cy + sy * ay, cz + pz, 0, sy, 0};
            }
            return new double[]{cx + px, cy + py, cz + sz * az, 0, 0, sz};
        }
        double ex = Math.max(0, qx), ey = Math.max(0, qy), ez = Math.max(0, qz);
        double l = Math.sqrt(ex * ex + ey * ey + ez * ez);
        double nx = sx * ex / l, ny = sy * ey / l, nz = sz * ez / l;
        return new double[]{cx + sx * Math.min(Math.abs(px), ix) + nx * r, cy + sy * Math.min(Math.abs(py), iy) + ny * r,
                cz + sz * Math.min(Math.abs(pz), iz) + nz * r, nx, ny, nz};
    }

    public double surfaceDistance(double x, double y, double z) {
        double[] c = closest(x, y, z);
        if (c != null) {
            double ex = x - c[0], ey = y - c[1], ez = z - c[2];
            return Math.sqrt(ex * ex + ey * ey + ez * ez);
        }
        double[] b = bounds();
        double ex = Math.max(0, Math.max(b[0] - x, x - b[3]));
        double ey = Math.max(0, Math.max(b[1] - y, y - b[4]));
        double ez = Math.max(0, Math.max(b[2] - z, z - b[5]));
        return Math.sqrt(ex * ex + ey * ey + ez * ez);
    }

    public double topAt(double x, double z) {
        double[] b = bounds();
        double low = kind == ShapeKind.DOME ? b[1] : (b[1] + b[4]) / 2, high = b[4];
        if (!contains(x, low, z)) {
            return low;
        }
        for (int i = 0; i < 16; i++) {
            double mid = (low + high) / 2;
            if (contains(x, mid, z)) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return low;
    }

    public boolean footprint(double x, double z) {
        return contains(x, cy, z);
    }

    public double reach() {
        double[] b = bounds();
        return Math.max((b[3] - b[0]) / 2, Math.max(kind == ShapeKind.DOME ? b[4] - b[1] : (b[4] - b[1]) / 2, (b[5] - b[2]) / 2));
    }

    public double area() {
        double a = singleArea();
        if (inner > 0) {
            a += singleArea() * inner * inner;
        }
        return a;
    }

    private double singleArea() {
        switch (kind) {
            case SPHERE:
                return 4 * Math.PI * ax * ax;
            case DOME:
                return 2 * Math.PI * ax * ax;
            case CAPSULE:
                return 4 * Math.PI * r * r + 2 * Math.PI * r * (2 * len);
            case ROUNDED_BOX: {
                double ix = ax - r, iy = ay - r, iz = az - r;
                return 8 * (ix * iy + iy * iz + ix * iz) + 4 * Math.PI * r * (ix + iy + iz) + 4 * Math.PI * r * r;
            }
            case BAND:
                return 2 * Math.PI * ax * 2 * ay;
            case CAP:
                return 2 * Math.PI * ax * ax * (1 - Math.cos(angle));
            case WALL:
                return 4 * ax * ay;
            case CONE:
                return Math.PI * r * Math.sqrt(r * r + ax * ax);
            default:
                return 0;
        }
    }

    public long key() {
        long h = kind.ordinal();
        double[] v = {cx, cy, cz, ax, ay, az, r, len, dx, dy, dz, angle, inner};
        for (double d : v) {
            h = h * 1_000_003L + Math.round(d * 64.0);
        }
        return h;
    }

    public float[] toArray() {
        return new float[]{(float) cx, (float) cy, (float) cz, (float) ax, (float) ay, (float) az, (float) r, (float) len,
                (float) dx, (float) dy, (float) dz, (float) angle, (float) inner};
    }

    public static ShapeSpec fromArray(ShapeKind kind, float[] a) {
        if (a.length < 13) {
            return null;
        }
        return new ShapeSpec(kind, a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], a[9], a[10], a[11], a[12]);
    }

    static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    static double[] unit(double[] v) {
        double l = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return l < 1e-9 ? new double[]{0, 1, 0} : new double[]{v[0] / l, v[1] / l, v[2] / l};
    }

    static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double[] box(double x, double y, double z, double ex, double ey, double ez) {
        return new double[]{x - ex, y - ey, z - ez, x + ex, y + ey, z + ez};
    }
}
