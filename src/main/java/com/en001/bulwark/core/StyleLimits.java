package com.en001.bulwark.core;

public final class StyleLimits {
    public static final float OPACITY_MIN = 0.05f, OPACITY_MAX = 3f;
    public static final float SPEED_MIN = 0f, SPEED_MAX = 5f;
    public static final float SCALE_MIN = 0.1f, SCALE_MAX = 8f;
    public static final float DEFAULT = 1f;

    private StyleLimits() {
    }

    public static float opacity(float v) {
        return clamp(v, OPACITY_MIN, OPACITY_MAX);
    }

    public static float speed(float v) {
        return clamp(v, SPEED_MIN, SPEED_MAX);
    }

    public static float scale(float v) {
        return clamp(v, SCALE_MIN, SCALE_MAX);
    }

    public static int color(int c) {
        return c < 0 ? -1 : c & 0xFFFFFF;
    }

    private static float clamp(float v, float lo, float hi) {
        return Float.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : DEFAULT;
    }
}
