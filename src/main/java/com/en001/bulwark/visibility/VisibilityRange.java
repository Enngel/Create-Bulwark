package com.en001.bulwark.visibility;

public final class VisibilityRange {
    public static final double MINIMUM = 112.0;
    static final double PER_RADIUS = 4.0;
    static final double FADE_START = 0.82;

    private VisibilityRange() {
    }

    public static double of(double radius, double limit) {
        double wanted = Math.max(MINIMUM, Math.max(0, radius) * PER_RADIUS);
        return Math.min(wanted, Math.max(16.0, limit));
    }

    public static double fade(double surfaceDistance, double range) {
        double from = range * FADE_START;
        double t = Math.max(0, Math.min(1, (surfaceDistance - from) / Math.max(1.0e-6, range - from)));
        return 1 - t * t * (3 - 2 * t);
    }
}
