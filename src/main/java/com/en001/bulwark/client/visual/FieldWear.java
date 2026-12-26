package com.en001.bulwark.client.visual;

final class FieldWear {
    static final double STARTS_AT = 0.4;

    private FieldWear() {
    }

    static double amount(double integrityPct) {
        if (!(integrityPct < STARTS_AT)) {
            return 0;
        }
        return Math.pow(1 - Math.max(0, integrityPct) / STARTS_AT, 0.6);
    }

    static int tint(boolean colorblind) {
        return colorblind ? 0xF5F5F5 : 0xFF3A3A;
    }

    static int emberColor(boolean colorblind) {
        return colorblind ? 0xFFFFFF : 0xFFB08A;
    }

    static double patchSize(double radius, double maxEdge) {
        return Math.max(1.5, Math.max(radius * 0.32, maxEdge * 3));
    }

    private static double threshold(double wear) {
        return 0.18 + 0.34 * wear;
    }

    static double thinning(double noise, double wear) {
        double t = threshold(wear);
        return Math.min(1, wear * 3) * (1 - smooth(t - 0.07, t, noise));
    }

    static double ember(double noise, double wear) {
        double d = (noise - threshold(wear)) / 0.035;
        return d * d > 16 ? 0 : Math.min(1, wear * 2) * Math.exp(-d * d);
    }

    static double noise(double x, double y, double z) {
        int xi = floor(x), yi = floor(y), zi = floor(z);
        double u = ease(x - xi), v = ease(y - yi), w = ease(z - zi);
        double a = mix(mix(hash(xi, yi, zi), hash(xi + 1, yi, zi), u), mix(hash(xi, yi + 1, zi), hash(xi + 1, yi + 1, zi), u), v);
        double b = mix(mix(hash(xi, yi, zi + 1), hash(xi + 1, yi, zi + 1), u),
                mix(hash(xi, yi + 1, zi + 1), hash(xi + 1, yi + 1, zi + 1), u), v);
        return mix(a, b, w);
    }

    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1103515245;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }

    private static int floor(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double smooth(double lo, double hi, double x) {
        double t = Math.max(0, Math.min(1, (x - lo) / (hi - lo)));
        return t * t * (3 - 2 * t);
    }
}
