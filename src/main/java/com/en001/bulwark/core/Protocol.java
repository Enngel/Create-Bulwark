package com.en001.bulwark.core;

import java.util.Locale;

public enum Protocol {
    BALANCED(1.0, 1.0, 1.0),
    CONSERVATION(0.6, 1.2, 0.75),
    FORTIFY(1.6, 0.75, 0.4),
    RECOVERY(1.15, 1.25, 1.0),
    AUTOMATIC(1.0, 1.0, 1.0);

    public static final double RECOVERY_BOOST = 2.0;
    public static final int RECOVERY_CALM = 60;

    private final double upkeep, damage, regen;

    Protocol(double upkeep, double damage, double regen) {
        this.upkeep = upkeep;
        this.damage = damage;
        this.regen = regen;
    }

    public double upkeep() {
        return upkeep;
    }

    public double damage() {
        return damage;
    }

    public double regen(long ticksSinceHit) {
        return this == RECOVERY && ticksSinceHit > RECOVERY_CALM ? RECOVERY_BOOST : regen;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Protocol parse(String s, Protocol fallback) {
        if (s != null) {
            for (Protocol p : values()) {
                if (p.id().equalsIgnoreCase(s.trim())) {
                    return p;
                }
            }
        }
        return fallback;
    }

    public static Protocol byOrdinal(int i) {
        Protocol[] v = values();
        return i >= 0 && i < v.length ? v[i] : BALANCED;
    }
}
