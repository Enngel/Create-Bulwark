package com.en001.bulwark.shape;

public final class ShapeFit {
    private ShapeFit() {
    }

    public static ShapeSpec ship(ShapeKind kind, Measure m, double pad, double[] facing, double capAngle) {
        double cx = m.centerX(), cy = m.centerY(), cz = m.centerZ();
        switch (kind) {
            case SPHERE:
                return ShapeSpec.sphere(cx, cy, cz, maxDistance(m, cx, cy, cz) + pad);
            case DOME:
                return ShapeSpec.dome(cx, m.minY, cz, maxDistance(m, cx, m.minY, cz) + pad);
            case CAP: {
                return ShapeSpec.cap(cx, cy, cz, maxDistance(m, cx, cy, cz) + pad, facing, capAngle);
            }
            case CAPSULE: {
                double[] axis = longestAxis(m);
                double half = (Math.abs(axis[0]) * m.sizeX() + Math.abs(axis[1]) * m.sizeY() + Math.abs(axis[2]) * m.sizeZ()) / 2;
                return ShapeSpec.capsule(cx, cy, cz, axis, half, maxPerpendicular(m, cx, cy, cz, axis) + pad);
            }
            case ROUNDED_BOX: {
                double hx = m.sizeX() / 2 + pad, hy = m.sizeY() / 2 + pad, hz = m.sizeZ() / 2 + pad;
                double corner = Math.min(2 * pad, 0.5 * Math.min(hx, Math.min(hy, hz)));
                return ShapeSpec.roundedBox(cx, cy, cz, hx, hy, hz, corner);
            }
            case BAND: {
                double r = 0;
                for (int i = 0; i < m.count(); i++) {
                    for (int k = 0; k < 4; k++) {
                        double x = m.x(i) + (k & 1) - cx, z = m.z(i) + ((k >> 1) & 1) - cz;
                        r = Math.max(r, x * x + z * z);
                    }
                }
                return ShapeSpec.band(cx, cy, cz, Math.sqrt(r) + pad, m.sizeY() / 2 + pad);
            }
            case WALL:
                return shipWall(m, pad, facing);
            case CONE: {
                double[] d = ShapeSpec.unit(facing);
                double base = maxPerpendicular(m, cx, cy, cz, d) + pad;
                double front = 0;
                for (int i = 0; i < m.count(); i++) {
                    for (int k = 0; k < 8; k++) {
                        double x = m.x(i) + (k & 1) - cx, y = m.y(i) + ((k >> 1) & 1) - cy, z = m.z(i) + ((k >> 2) & 1) - cz;
                        front = Math.max(front, x * d[0] + y * d[1] + z * d[2]);
                    }
                }
                double length = Math.max(base / Math.tan(Math.max(0.1, capAngle)), front + pad + 0.35 * base);
                return ShapeSpec.cone(cx, cy, cz, d, length, base);
            }
            default:
                return ShapeSpec.hull();
        }
    }

    private static ShapeSpec shipWall(Measure m, double pad, double[] facing) {
        double[] n = ShapeSpec.unit(facing);
        ShapeSpec probe = ShapeSpec.wall(0, 0, 0, n, 1, 1);
        double[] f = probe.wallFrame();
        double cx = m.centerX(), cy = m.centerY(), cz = m.centerZ();
        double sMax = -Double.MAX_VALUE, uMin = Double.MAX_VALUE, uMax = -Double.MAX_VALUE, vMin = Double.MAX_VALUE, vMax = -Double.MAX_VALUE;
        for (int i = 0; i < m.count(); i++) {
            for (int k = 0; k < 8; k++) {
                double x = m.x(i) + (k & 1) - cx, y = m.y(i) + ((k >> 1) & 1) - cy, z = m.z(i) + ((k >> 2) & 1) - cz;
                sMax = Math.max(sMax, x * n[0] + y * n[1] + z * n[2]);
                double u = x * f[0] + y * f[1] + z * f[2], v = x * f[3] + y * f[4] + z * f[5];
                uMin = Math.min(uMin, u);
                uMax = Math.max(uMax, u);
                vMin = Math.min(vMin, v);
                vMax = Math.max(vMax, v);
            }
        }
        double uMid = (uMin + uMax) / 2, vMid = (vMin + vMax) / 2, s = sMax + pad;
        return ShapeSpec.wall(cx + n[0] * s + f[0] * uMid + f[3] * vMid, cy + n[1] * s + f[1] * uMid + f[4] * vMid,
                cz + n[2] * s + f[2] * uMid + f[5] * vMid, n, (uMax - uMin) / 2 + pad, (vMax - vMin) / 2 + pad);
    }

    public static ShapeSpec ground(ShapeKind kind, double radius, double[] facing, double capAngle, double heightFrac) {
        double R = Math.max(1.0, radius);
        double gx = 0.5, gy = 0.5, gz = 0.5;
        switch (kind) {
            case SPHERE:
                return ShapeSpec.sphere(gx, gy, gz, R);
            case DOME:
                return ShapeSpec.dome(gx, 0.0, gz, R);
            case CAP:
                return ShapeSpec.cap(gx, gy, gz, R, facing, capAngle);
            case CAPSULE: {
                double[] axis = horizontalAxis(facing);
                return ShapeSpec.capsule(gx, gy + R * 0.25, gz, axis, R * 0.5, R * 0.5);
            }
            case ROUNDED_BOX:
                return ShapeSpec.roundedBox(gx, R / 2.0, gz, R, R / 2.0, R, Math.min(2.0, R / 4.0));
            case BAND: {
                double h = Math.max(2.0, R * heightFrac);
                return ShapeSpec.band(gx, h / 2.0, gz, R, h / 2.0);
            }
            case CONE:
                return ShapeSpec.cone(gx, gy, gz, facing, R, Math.max(1.0, R * Math.tan(Math.max(0.1, capAngle))));
            case WALL: {
                double[] n = horizontalAxis(facing);
                double d = Math.max(2.0, R / 3.0);
                return ShapeSpec.wall(gx + n[0] * d, R / 2.0, gz + n[2] * d, n, R, R / 2.0);
            }
            default:
                return ShapeSpec.hull();
        }
    }

    private static double maxDistance(Measure m, double cx, double cy, double cz) {
        double best = 0;
        for (int i = 0; i < m.count(); i++) {
            for (int k = 0; k < 8; k++) {
                double x = m.x(i) + (k & 1) - cx, y = m.y(i) + ((k >> 1) & 1) - cy, z = m.z(i) + ((k >> 2) & 1) - cz;
                best = Math.max(best, x * x + y * y + z * z);
            }
        }
        return Math.sqrt(best);
    }

    private static double maxPerpendicular(Measure m, double cx, double cy, double cz, double[] a) {
        double best = 0;
        for (int i = 0; i < m.count(); i++) {
            for (int k = 0; k < 8; k++) {
                double x = m.x(i) + (k & 1) - cx, y = m.y(i) + ((k >> 1) & 1) - cy, z = m.z(i) + ((k >> 2) & 1) - cz;
                double t = x * a[0] + y * a[1] + z * a[2];
                double px = x - a[0] * t, py = y - a[1] * t, pz = z - a[2] * t;
                best = Math.max(best, px * px + py * py + pz * pz);
            }
        }
        return Math.sqrt(best);
    }

    public static double[] longestAxis(Measure m) {
        double sx = m.sizeX(), sy = m.sizeY(), sz = m.sizeZ();
        if (sx >= sy && sx >= sz) {
            return new double[]{1, 0, 0};
        }
        return sz >= sy ? new double[]{0, 0, 1} : new double[]{0, 1, 0};
    }

    private static double[] horizontalAxis(double[] facing) {
        double x = facing[0], z = facing[2];
        if (Math.abs(x) < 1e-6 && Math.abs(z) < 1e-6) {
            return new double[]{1, 0, 0};
        }
        return ShapeSpec.unit(new double[]{x, 0, z});
    }
}
