package com.en001.bulwark.shape;

public final class SizeRange {
    public static final double MIN = 0.5, MAX = 3.0, STEP = 0.05;
    public static final double TABLE_STEP = 0.25;
    public static final int TABLE_POINTS = (int) Math.round((MAX - MIN) / TABLE_STEP) + 1;

    private SizeRange() {
    }

    public static double clamp(double s) {
        return Double.isFinite(s) ? Math.max(MIN, Math.min(MAX, Math.round(s * 20.0) / 20.0)) : 1.0;
    }

    public static double tableSize(int i) {
        return MIN + i * TABLE_STEP;
    }

    public static double interpolate(float[] table, double size) {
        if (table == null || table.length != TABLE_POINTS) {
            return Double.NaN;
        }
        double t = (clamp(size) - MIN) / TABLE_STEP;
        int i = Math.max(0, Math.min(TABLE_POINTS - 2, (int) Math.floor(t)));
        double f = t - i;
        double a = table[i], b = table[i + 1];
        if (!Double.isFinite(a) || !Double.isFinite(b)) {
            return Double.NaN;
        }
        return a + (b - a) * f;
    }
}
