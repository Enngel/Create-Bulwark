package com.en001.bulwark.core;

public final class PassageMath {
    public static final double PUSH = 0.25;

    private PassageMath() {
    }

    public static final double OUTGOING_COS = 1.0e-3;

    public static boolean incoming(double mx, double my, double mz, double nx, double ny, double nz) {
        double len2 = mx * mx + my * my + mz * mz;
        if (!(len2 > 0) || !Double.isFinite(len2)) {
            return true;
        }
        double nlen2 = nx * nx + ny * ny + nz * nz;
        if (nlen2 <= 1.0e-12) {
            return true;
        }
        double dot = mx * nx + my * ny + mz * nz;
        return dot <= OUTGOING_COS * Math.sqrt(len2 * nlen2);
    }

    public static boolean outgoing(double mx, double my, double mz, double nx, double ny, double nz) {
        return !incoming(mx, my, mz, nx, ny, nz);
    }

    public static double[] bounce(double vx, double vy, double vz, double nx, double ny, double nz, boolean incoming) {
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1.0e-9) {
            return new double[]{-vx * 0.5, -vy * 0.5, -vz * 0.5};
        }
        double s = incoming ? 1.0 / len : -1.0 / len;
        double bx = nx * s, by = ny * s, bz = nz * s;
        double along = vx * bx + vy * by + vz * bz;
        double tx = vx - bx * along, ty = vy - by * along, tz = vz - bz * along;
        return new double[]{tx * 0.5 + bx * PUSH, ty * 0.5 + by * PUSH, tz * 0.5 + bz * PUSH};
    }
}
