package com.en001.bulwark.core;

public enum HeatBand {
    NORMAL, WARM, HOT, OVERHEAT, MELTDOWN;

    public static HeatBand of(double temperature, double warm, double hot, double overheat, double meltdown) {
        if (temperature >= meltdown) {
            return MELTDOWN;
        }
        if (temperature >= overheat) {
            return OVERHEAT;
        }
        if (temperature >= hot) {
            return HOT;
        }
        if (temperature >= warm) {
            return WARM;
        }
        return NORMAL;
    }

    public String key() {
        return "create_bulwark.heat." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
