package com.en001.bulwark.core;

import java.util.Locale;

public enum Tuning {
    BALANCED, KINETIC, EXPLOSIVE, ENERGY;

    public static final double STRONG = 0.65;
    public static final double WEAK = 1.20;

    public static Tuning byId(int id) {
        Tuning[] v = values();
        return id >= 0 && id < v.length ? v[id] : BALANCED;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Tuning next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static Tuning family(String damageTypeId) {
        if (damageTypeId == null) {
            return null;
        }
        String t = damageTypeId.substring(damageTypeId.indexOf(':') + 1);
        return switch (t) {
            case "kinetic", "piercing", "shrapnel", "impact" -> KINETIC;
            case "explosive" -> EXPLOSIVE;
            case "energy", "thermal", "arcane" -> ENERGY;
            default -> null;
        };
    }

    public double multiplier(String damageTypeId) {
        if (this == BALANCED) {
            return 1.0;
        }
        Tuning f = family(damageTypeId);
        if (f == null) {
            return 1.0;
        }
        return f == this ? STRONG : WEAK;
    }
}
