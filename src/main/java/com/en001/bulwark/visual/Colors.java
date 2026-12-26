package com.en001.bulwark.visual;

public final class Colors {
    private Colors() {
    }

    public static int lerp(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) Math.round(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int g = (int) Math.round(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int bl = (int) Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    public static int scale(int c, double k) {
        int r = (int) Math.min(255, ((c >> 16) & 255) * k);
        int g = (int) Math.min(255, ((c >> 8) & 255) * k);
        int b = (int) Math.min(255, (c & 255) * k);
        return (r << 16) | (g << 8) | b;
    }

    public static int scaleEmission(int color, double gain) {
        int peak = Math.max((color >> 16) & 255, Math.max((color >> 8) & 255, color & 255));
        if (peak == 0) {
            return 0;
        }
        return scale(color, Math.min(gain, 255.0 / peak));
    }

    public static int multiply(int a, int b) {
        int r = ((a >> 16) & 255) * ((b >> 16) & 255) / 255;
        int g = ((a >> 8) & 255) * ((b >> 8) & 255) / 255;
        int bl = (a & 255) * (b & 255) / 255;
        return (r << 16) | (g << 8) | bl;
    }

    public static int parse(String hex, int def) {
        try {
            String h = hex.startsWith("#") ? hex.substring(1) : hex;
            return Integer.parseInt(h, 16) & 0xFFFFFF;
        } catch (Exception e) {
            return def;
        }
    }
}
