package com.en001.bulwark.core;

public final class EnergyModel {
    public static final double MIN_POWER = 0.5;
    public static final double MAX_POWER = 3.0;
    public static final double REFERENCE_AREA = 64.0;

    private EnergyModel() {
    }

    public static double clampPower(double p) {
        return Double.isFinite(p) ? Math.max(MIN_POWER, Math.min(MAX_POWER, Math.round(p * 20.0) / 20.0)) : 1.0;
    }

    public static double upkeep(double area, double power, double typeSustain, double feBase, double areaExponent, double powerExponent) {
        if (area <= 0 || feBase <= 0) {
            return 0;
        }
        return feBase * Math.pow(area / REFERENCE_AREA, areaExponent) * Math.pow(clampPower(power), powerExponent)
                * Math.max(0, typeSustain);
    }

    public static double bufferCapacity(double upkeepPerTick, double seconds, double ticksPerSecond) {
        if (!Double.isFinite(upkeepPerTick) || !Double.isFinite(seconds) || !Double.isFinite(ticksPerSecond)) {
            return 0.0;
        }
        return Math.max(0.0, upkeepPerTick) * Math.max(0.0, seconds) * Math.max(0.0, ticksPerSecond);
    }

    public static double standbyUpkeep(double upkeepPerTick, double standbyFraction) {
        if (!Double.isFinite(upkeepPerTick) || !Double.isFinite(standbyFraction)) {
            return 0.0;
        }
        return Math.max(0.0, upkeepPerTick) * Math.max(0.0, standbyFraction);
    }

    public static double startupCost(double upkeepPerTick, double startupSeconds, double ticksPerSecond) {
        return bufferCapacity(upkeepPerTick, startupSeconds, ticksPerSecond);
    }

    public static double strengthFactor(int matrices, double refMatrices, double exponent, double min) {
        double ref = Double.isFinite(refMatrices) && refMatrices > 0 ? refMatrices : 8.0;
        double e = Double.isFinite(exponent) ? Math.max(0.0, exponent) : 1.0;
        double lo = Double.isFinite(min) ? Math.max(0.0, min) : 0.25;
        return Math.max(lo, Math.pow(Math.max(0, matrices) / ref, e));
    }

    public static double integrityFactor(double power) {
        return Math.pow(clampPower(power), 0.75);
    }

    public static double regenFactor(double power) {
        return clampPower(power);
    }

    public static double damageFactor(double power) {
        return Math.pow(clampPower(power), -0.35);
    }

    public static double paidFraction(double upkeep, double available) {
        if (upkeep <= 0) {
            return 1;
        }
        return Math.max(0, Math.min(1, available / upkeep));
    }

    public static double starveDrain(double maxIntegrity, double paid, double drainPctPerSecond) {
        return maxIntegrity * drainPctPerSecond / 100.0 / 20.0 * (1 - Math.max(0, Math.min(1, paid)));
    }

    public static double heatDrain(double maxIntegrity, double drainPctPerSecond) {
        return Math.max(0, maxIntegrity) * Math.max(0, drainPctPerSecond) / 100.0 / 20.0;
    }

    public static double rescaleIntegrity(double integrity, double prevState, double newState, double newMax) {
        if (!(integrity > 0) || !(newMax > 0)) {
            return Math.max(0.0, Math.min(Math.max(0.0, newMax), Double.isFinite(integrity) ? integrity : 0.0));
        }
        double v = integrity;
        if (prevState > 0 && newState > 0 && Double.isFinite(prevState) && Double.isFinite(newState)) {
            v *= newState / prevState;
        }
        return Math.max(0.0, Math.min(newMax, v));
    }

    public static double rampPower(double current, double target, double stepPerTick) {
        double t = clampPower(target);
        if (!Double.isFinite(current)) {
            return t;
        }
        double c = Math.max(MIN_POWER, Math.min(MAX_POWER, current));
        if (t <= c) {
            return t;
        }
        return Math.min(t, c + Math.max(0.0, stepPerTick));
    }

    public static double preserveIntegrity(double integrity, double previousMax, double newMax) {
        if (previousMax <= 0 || newMax <= 0 || integrity <= 0) {
            return integrity;
        }
        double fraction = Math.max(0.0, Math.min(1.0, integrity / previousMax));
        return fraction * newMax;
    }

    public static double fundedFraction(double actualPaid, int shortTicks, int graceTicks) {
        double actual = Math.max(0.0, Math.min(1.0, actualPaid));
        if (actual >= 0.999) {
            return 1.0;
        }
        return shortTicks <= Math.max(0, graceTicks) ? 1.0 : actual;
    }

    public record IntegrityUpgrade(int currentMatrices, int nextMatrices, double currentIntegrity, double nextIntegrity) {
        public double addedIntegrity() {
            return nextIntegrity - currentIntegrity;
        }
    }

    public static IntegrityUpgrade integrityUpgrade(int matrices, double integrityPerMatrix) {
        int current = Math.max(0, matrices);
        int next = current + 1;
        double base = Math.max(0.0, integrityPerMatrix);
        return new IntegrityUpgrade(current, next, current * base, next * base);
    }
}
