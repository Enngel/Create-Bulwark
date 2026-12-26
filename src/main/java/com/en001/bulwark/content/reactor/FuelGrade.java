package com.en001.bulwark.content.reactor;

import java.util.Locale;

public enum FuelGrade {
    CRUDE(20_000L, 3.0, 0.10, 0.015, 0.010, 0.00, 0.0020, 4.0, 100, 120, 0xFF9A3C),
    CLAD(640_000L, 9.0, 0.15, 0.040, 0.030, 0.05, 0.0002, 6.0, 250, 50, 0xFFC868),
    RESONANT(20_000_000L, 30.0, 0.25, 0.100, 0.080, 0.15, 0.0, 8.0, 250, 50, 0xE79BE8);

    public final long baseOutput;
    public final double heat;
    public final double minLevel;
    public final double risePerSecond, fallPerSecond;
    public final double decayShare;
    public final double foulingPerItem;
    public final double warmPerSecond;
    public final int chargeTicks;
    public final double warmItemSeconds;
    public final int glow;

    FuelGrade(long baseOutput, double heat, double minLevel, double risePerSecond, double fallPerSecond, double decayShare,
              double foulingPerItem, double warmPerSecond, int chargeTicks, double warmItemSeconds, int glow) {
        this.baseOutput = baseOutput;
        this.heat = heat;
        this.minLevel = minLevel;
        this.risePerSecond = risePerSecond;
        this.fallPerSecond = fallPerSecond;
        this.decayShare = decayShare;
        this.foulingPerItem = foulingPerItem;
        this.warmPerSecond = warmPerSecond;
        this.chargeTicks = chargeTicks;
        this.warmItemSeconds = warmItemSeconds;
        this.glow = glow;
    }

    public long output(int stages) {
        return Math.max(1L, Math.round(baseOutput * ReactorRules.stagePower(stages) * ReactorRules.outputScale));
    }

    public double heat(int stages) {
        return heat * ReactorRules.stageHeat(stages) * ReactorRules.heatScale;
    }

    public long itemEnergy() {
        return Math.max(1L, Math.round(output(ReactorRules.MAX_STAGES) * ReactorRules.fuelScale) * chargeTicks);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "create_bulwark.reactor.fuel." + id();
    }

    public static FuelGrade byId(String id) {
        for (FuelGrade g : values()) {
            if (g.id().equals(id)) {
                return g;
            }
        }
        return null;
    }
}
