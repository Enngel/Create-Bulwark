package com.en001.bulwark.client.screen;

import java.util.Locale;

public final class OverviewModel {
    private OverviewModel() {
    }

    public static double integrityFraction(float integrity, float max) {
        return max <= 0 ? 0 : Math.max(0, Math.min(1, integrity / max));
    }

    public static double overchargeFraction(float integrity, float max) {
        return max <= 0 ? 0 : Math.max(0, (integrity - max) / max);
    }

    public static double heatScale(float overheatAt) {
        return Math.max(1, overheatAt * 1.25);
    }

    public static String duration(float seconds) {
        if (seconds < 0 || Float.isNaN(seconds)) {
            return null;
        }
        long s = Math.round(seconds);
        if (s < 60) {
            return s + " s";
        }
        if (s < 3600) {
            return String.format(Locale.ROOT, "%d m %02d s", s / 60, s % 60);
        }
        return String.format(Locale.ROOT, "%d h %02d m", s / 3600, (s % 3600) / 60);
    }

    public static double[] balance(double draw, double intake) {
        double scale = Math.max(1e-6, Math.max(draw, intake));
        return new double[]{Math.max(0, draw) / scale, Math.max(0, intake) / scale};
    }

    public static String signed(Locale loc, double v) {
        String s = String.format(loc, "%,.0f", Math.abs(v));
        return v > 0.5 ? "+" + s : (v < -0.5 ? "-" + s : "0");
    }
}
