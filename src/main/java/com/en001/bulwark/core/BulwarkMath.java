package com.en001.bulwark.core;

public final class BulwarkMath {
    private BulwarkMath() {
    }

    public static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public static double storedAmount(double v) {
        return v > 0 && v < Double.POSITIVE_INFINITY ? v : 0.0;
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    public static double regenShape(double fraction, double floor) {
        double f = clamp(fraction, 0.0, 1.0);
        return Math.max(floor, 4.0 * f * (1.0 - f));
    }

    public static int lockoutTicks(int baseTicks, int perCollapseTicks, int maxTicks, int recentCollapses) {
        int extra = Math.max(0, recentCollapses - 1) * perCollapseTicks;
        return Math.min(maxTicks, baseTicks + extra);
    }

    public static double angleFactor(double vx, double vy, double vz, double nx, double ny, double nz, double min) {
        double vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (vl < 1.0e-9 || nl < 1.0e-9) {
            return 1.0;
        }
        double cos = Math.abs((vx * nx + vy * ny + vz * nz) / (vl * nl));
        return clamp(cos, min, 1.0);
    }

    public static int heatForSignal(int maxHeat, int signal) {
        if (maxHeat <= 0 || signal <= 0) {
            return 0;
        }
        long v = Math.round(maxHeat * (Math.min(15, signal) / 15.0));
        return (int) Math.max(1, Math.min(maxHeat, v));
    }

    public static int combinedHeat(int fuelHeat, int fcHeat, double resonance) {
        int hi = Math.max(fuelHeat, fcHeat);
        int lo = Math.min(fuelHeat, fcHeat);
        return (int) Math.min(100, Math.round(hi + lo * 0.5 * clamp(resonance, 0.0, 1.0)));
    }

    public static double kineticDamage(double k, double mass, double speed, double min, double max) {
        return clamp(k * 0.5 * mass * speed * speed, min, max);
    }

    public static double effectiveFinFaces(int faces, int maxFaces, double falloff) {
        int n = Math.max(0, Math.min(faces, Math.max(0, maxFaces)));
        double f = Double.isFinite(falloff) ? Math.max(0.0, Math.min(1.0, falloff)) : 1.0;
        if (f >= 1.0) {
            return n;
        }
        return (1 - Math.pow(f, n)) / (1 - f);
    }

    public static double steadyTemperature(double ambient, double heatPerSecond, double coefficient) {
        if (!(coefficient > 0)) {
            return Double.POSITIVE_INFINITY;
        }
        return ambient + 20.0 * Math.max(0, heatPerSecond) / coefficient;
    }

    public static double coolingPerSecond(double temperature, double ambient, double coefficient) {
        double diff = temperature - ambient;
        if (diff <= 0) {
            return 0.0;
        }
        return coefficient * diff / 20.0;
    }

    static double uncooledBeamShare(double heat, double capacityPerSecond, int ticks, double temperature, double operatingTemperature, double hot) {
        if (!(heat > 0.0)) {
            return 1.0;
        }
        double headroom = clamp((hot - temperature) / Math.max(1.0, hot - operatingTemperature), 0.0, 1.0);
        double handled = capacityPerSecond * ticks / 20.0 * headroom;
        return clamp(1.0 - handled / heat, 0.0, 1.0);
    }

    public static double integrityFeedMultiplier(double resonance, double resonantMultiplier) {
        return lerp(1.0, resonantMultiplier, clamp(resonance, 0.0, 1.0));
    }

    public static double regenFeedMultiplier(boolean fieldCharge, boolean fuel, double resonance,
                                             double fuelOnlyMultiplier, double resonantMultiplier) {
        if (!fieldCharge && fuel) {
            return fuelOnlyMultiplier;
        }
        if (fieldCharge && fuel) {
            return lerp(1.0, resonantMultiplier, clamp(resonance, 0.0, 1.0));
        }
        return 1.0;
    }
}
