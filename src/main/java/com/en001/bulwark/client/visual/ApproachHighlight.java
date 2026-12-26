package com.en001.bulwark.client.visual;

final class ApproachHighlight {
    static final double REACH = 7, FARTHEST = 120;
    static final double WARNING_TICKS = 32;
    private static final double SMOOTHING_TICKS = 4;
    private static final double JUMP = 24;

    private double lastX, lastY, lastZ, lastTime = Double.NaN;
    private double vx, vy, vz;

    void follow(double x, double y, double z, double now) {
        double dt = now - lastTime;
        if (dt > 0 && dt < 10) {
            double nx = (x - lastX) / dt, ny = (y - lastY) / dt, nz = (z - lastZ) / dt;
            if (nx * nx + ny * ny + nz * nz < JUMP * JUMP) {
                double k = 1 - Math.exp(-dt / SMOOTHING_TICKS);
                vx += (nx - vx) * k;
                vy += (ny - vy) * k;
                vz += (nz - vz) * k;
            } else {
                vx = vy = vz = 0;
            }
        } else if (dt != 0) {
            vx = vy = vz = 0;
        }
        lastX = x;
        lastY = y;
        lastZ = z;
        lastTime = now;
    }

    double closing(double[] shell, double distance) {
        if (distance < 1.0e-3) {
            return 0;
        }
        return (vx * (shell[0] - lastX) + vy * (shell[1] - lastY) + vz * (shell[2] - lastZ)) / distance;
    }

    double[] aim(double distance, double closing) {
        double ticks = closing < 0.02 ? 0 : Math.min(WARNING_TICKS, distance / closing);
        return new double[]{lastX + vx * ticks, lastY + vy * ticks, lastZ + vz * ticks};
    }

    static double reach(double closing) {
        return Math.min(FARTHEST, REACH + Math.max(0, closing) * WARNING_TICKS);
    }

    static double strength(double distance, double closing) {
        double t = Math.max(0, Math.min(1, (1 - distance / reach(closing)) / 0.6));
        double speed = Math.min(1, Math.max(0, closing) / 0.15);
        return t * t * (3 - 2 * t) * (0.35 + 0.65 * speed);
    }

    static double radius(double distance) {
        return Math.min(48, 5 + distance * 0.6);
    }
}
