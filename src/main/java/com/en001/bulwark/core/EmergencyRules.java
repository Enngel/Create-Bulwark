package com.en001.bulwark.core;

public final class EmergencyRules {
    public static final double PULSE_PER_POINT = 2.0;

    public record Rescue(double integrity, double pulse, double unused) {
    }

    private EmergencyRules() {
    }

    public static Rescue rescue(double charge, double excess, double maximum, double share, double room) {
        if (!(charge > 0) || !(maximum > 0) || !Double.isFinite(charge) || !Double.isFinite(excess)) {
            return null;
        }
        double left = charge - Math.max(0, excess) * PULSE_PER_POINT;
        if (left < PULSE_PER_POINT) {
            return null;
        }
        double points = Math.min(left / PULSE_PER_POINT, maximum * BulwarkMath.clamp(share, 0, 1));
        if (points < 1) {
            return null;
        }
        left -= points * PULSE_PER_POINT;
        double stored = Math.min(left, Math.max(0, room));
        return new Rescue(points, stored, left - stored);
    }

    public static double delivered(double charge, double distance, double range, double loss) {
        if (!(range > 0) || !(distance >= 0) || distance > range) {
            return 0;
        }
        return charge * (1.0 - BulwarkMath.clamp(loss, 0, 1) * distance / range);
    }

    public static double feed(double charge, double fePerPulse, double stored, double floor, double rate) {
        if (!(charge > 0) || !(fePerPulse > 0)) {
            return 0;
        }
        return Math.max(0, Math.min(Math.min(rate, floor - stored), charge * fePerPulse));
    }
}
