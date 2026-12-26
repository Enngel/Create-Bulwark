package com.en001.bulwark.core;

public final class PulseModel {
    private PulseModel() {
    }

    public static double shotCost(double capacity, double capacityFraction) {
        return finiteProduct(capacity, Math.max(0.0, finite(capacityFraction)));
    }

    public static double outwardShotCost(double capacity, double damage, double referenceDamage, double baseFraction,
                                         double minimumFraction) {
        if (!(baseFraction > 0)) {
            return 0.0;
        }
        return mirrorCost(capacity, damage, 0, referenceDamage, baseFraction, 1.0, minimumFraction);
    }

    static int affordableShots(double spendable, double cost) {
        if (!(spendable > 0)) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(spendable / cost + 1e-12));
    }

    public static double mirrorCost(double capacity, double damage, int reflections, double referenceDamage,
                                    double baseFraction, double growth, double minimumFraction) {
        double cap = Math.max(0.0, finite(capacity));
        if (cap == 0.0) {
            return 0.0;
        }
        double d = Math.max(0.0, finite(damage));
        double reference = Math.max(1.0e-6, finite(referenceDamage));
        double multiplier = Math.pow(Math.max(1.0, finite(growth)), Math.max(0, reflections));
        double fraction = Math.max(Math.max(0.0, finite(minimumFraction)),
                Math.max(0.0, finite(baseFraction)) * d / reference * multiplier);
        return finiteProduct(cap, fraction);
    }

    public static boolean resonanceQualified(double stored, double capacity, boolean wasQualified) {
        double cap = Math.max(0.0, finite(capacity));
        if (cap == 0.0) {
            return false;
        }
        double threshold = wasQualified ? 0.20 : 0.25;
        return Math.max(0.0, finite(stored)) / cap >= threshold;
    }

    public static double actionHeat(double cost, double capacity, double heatPerFullCapacity) {
        double cap = Math.max(0.0, finite(capacity));
        if (cap == 0.0) {
            return 0.0;
        }
        return Math.max(0.0, finite(cost)) / cap * Math.max(0.0, finite(heatPerFullCapacity));
    }

    private static double finiteProduct(double a, double b) {
        double result = a * b;
        return Double.isFinite(result) ? result : Double.MAX_VALUE;
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? value : 0.0;
    }
}
