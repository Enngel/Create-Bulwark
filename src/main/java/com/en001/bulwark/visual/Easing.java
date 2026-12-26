package com.en001.bulwark.visual;

import java.util.Locale;

public final class Easing {
    private Easing() {
    }

    public static boolean isKnown(String name) {
        try {
            apply(name, 0.5);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static double apply(String name, double t) {
        t = Math.max(0, Math.min(1, t));
        String n = name == null ? "linear" : name.toLowerCase(Locale.ROOT);
        if (n.equals("linear")) {
            return t;
        }
        if (n.equals("step")) {
            return t < 1 ? 0 : 1;
        }
        String mode;
        String curve;
        if (n.startsWith("ease_in_out_")) {
            mode = "in_out";
            curve = n.substring(12);
        } else if (n.startsWith("ease_in_")) {
            mode = "in";
            curve = n.substring(8);
        } else if (n.startsWith("ease_out_")) {
            mode = "out";
            curve = n.substring(9);
        } else {
            throw new IllegalArgumentException("unknown easing '" + name + "'");
        }
        return switch (mode) {
            case "in" -> in(curve, t);
            case "out" -> 1 - in(curve, 1 - t);
            default -> t < 0.5 ? in(curve, 2 * t) / 2 : 1 - in(curve, 2 - 2 * t) / 2;
        };
    }

    private static double in(String curve, double t) {
        return switch (curve) {
            case "sine" -> 1 - Math.cos(t * Math.PI / 2);
            case "quad" -> t * t;
            case "cubic" -> t * t * t;
            case "expo" -> t == 0 ? 0 : Math.pow(2, 10 * t - 10);
            case "back" -> 2.70158 * t * t * t - 1.70158 * t * t;
            case "elastic" -> t == 0 || t == 1 ? t : -Math.pow(2, 10 * t - 10) * Math.sin((t * 10 - 10.75) * (2 * Math.PI / 3));
            case "bounce" -> 1 - bounceOut(1 - t);
            default -> throw new IllegalArgumentException("unknown easing curve '" + curve + "'");
        };
    }

    private static double bounceOut(double t) {
        double n1 = 7.5625, d1 = 2.75;
        if (t < 1 / d1) {
            return n1 * t * t;
        } else if (t < 2 / d1) {
            t -= 1.5 / d1;
            return n1 * t * t + 0.75;
        } else if (t < 2.5 / d1) {
            t -= 2.25 / d1;
            return n1 * t * t + 0.9375;
        }
        t -= 2.625 / d1;
        return n1 * t * t + 0.984375;
    }
}
