package com.en001.bulwark.client.visual;

final class FieldMath {
    private FieldMath() {
    }

    static double fade(double life) {
        double a = Math.max(0, Math.min(1, life));
        return 1 - a * a * (3 - 2 * a);
    }

    static double band(double authored, double localEdge, double minEdges) {
        return Math.max(Math.max(0.05, authored), minEdges * Math.max(0, localEdge));
    }

    static float[] blurAlongRing(float[] w, int[][] neighbors, int passes) {
        float[] cur = w.clone();
        for (int p = 0; p < passes; p++) {
            float[] next = new float[cur.length];
            for (int i = 0; i < cur.length; i++) {
                double sum = 2 * cur[i];
                int[] nb = i < neighbors.length ? neighbors[i] : new int[0];
                for (int j : nb) {
                    sum += cur[j];
                }
                next[i] = (float) (sum / (2 + nb.length));
            }
            cur = next;
        }
        return cur;
    }

    static double powerGlow(double power) {
        return Math.pow(clampPower(power), 0.25);
    }

    static double powerFilm(double power) {
        return Math.pow(clampPower(power), 0.35);
    }

    private static double clampPower(double power) {
        return Double.isFinite(power) ? Math.max(0.5, Math.min(3, power)) : 1;
    }

    static double pow(double x, double p) {
        if (x <= 0) {
            return p == 0 ? 1 : 0;
        }
        if (p == 1) {
            return x;
        }
        if (p == 2) {
            return x * x;
        }
        if (p == 2.5) {
            return x * x * Math.sqrt(x);
        }
        if (p == 3) {
            return x * x * x;
        }
        if (p == 4) {
            double x2 = x * x;
            return x2 * x2;
        }
        if (p == 6) {
            double x3 = x * x * x;
            return x3 * x3;
        }
        return Math.pow(x, p);
    }
}
