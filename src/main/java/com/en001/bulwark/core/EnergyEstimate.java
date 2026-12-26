package com.en001.bulwark.core;

public final class EnergyEstimate {
    private EnergyEstimate() {
    }

    public static double afterArea(double upkeepNow, double area0, double area, double size0, double size, double power0, double power,
                                   double areaExponent, double powerExponent) {
        if (!(area0 > 0) || !(area > 0)) {
            return after(upkeepNow, size0, size, power0, power, areaExponent, powerExponent);
        }
        double f = Math.pow(area / area0, areaExponent)
                * Math.pow(EnergyModel.clampPower(power) / EnergyModel.clampPower(power0), powerExponent);
        return Math.max(0, upkeepNow) * f;
    }

    public static double after(double upkeepNow, double size0, double size, double power0, double power,
                               double areaExponent, double powerExponent) {
        double f = Math.pow(Math.max(0.05, size) / Math.max(0.05, size0), 2.0 * areaExponent)
                * Math.pow(EnergyModel.clampPower(power) / EnergyModel.clampPower(power0), powerExponent);
        return Math.max(0, upkeepNow) * f;
    }
}
