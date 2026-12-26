package com.en001.bulwark.core;

public final class WardRules {
    static final double CORE = 0.7;
    static final double READY = 0.5;

    private WardRules() {
    }

    public record Cut(double multiplier, double pulse) {
        public static final Cut NONE = new Cut(1, 0);
    }

    public static double weight(double distance, double radius) {
        if (!(radius > 0) || !(distance < radius)) {
            return 0;
        }
        double t = Math.max(0, (distance / radius - CORE) / (1 - CORE));
        return 1 - t * t * (3 - 2 * t);
    }

    public static Cut soften(double cost, double weight, double share, double price, double available) {
        double saved = cost * Math.max(0, Math.min(1, share)) * Math.max(0, Math.min(1, weight));
        if (!(saved > 0) || !(price > 0) || !(available > 0)) {
            return Cut.NONE;
        }
        double pulse = Math.min(saved * price, available);
        return new Cut(1 - pulse / price / cost, pulse);
    }

    public static double charge(double stored, double capacity, double rate, double price, double available) {
        double points = Math.min(rate, capacity - stored);
        return points > 0 && price > 0 && available > 0 ? Math.min(points, available / price) : 0;
    }

    public static boolean ready(double stored, double capacity) {
        return capacity > 0 && stored >= capacity * READY;
    }

    public static double fade(double capacity, int ticks) {
        return ticks > 0 ? capacity / ticks : capacity;
    }
}
