package com.en001.bulwark.content.sensor;

import com.en001.bulwark.core.io.FieldSignals;

import java.util.Locale;

public enum ImpactClass {
    ANY, SHOT, BLAST, RAM, ENERGY, HEAT,
    FALL;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "create_bulwark.sensor.class." + id();
    }

    public static ImpactClass byId(int ordinal) {
        return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : ANY;
    }

    public static ImpactClass parse(String category) {
        for (ImpactClass c : values()) {
            if (c != ANY && c != FALL && c.id().equals(category)) {
                return c;
            }
        }
        return SHOT;
    }

    public boolean hears(FieldSignals.Kind kind, ImpactClass type) {
        return switch (kind) {
            case HIT -> this == ANY || this == type && this != FALL;
            case BREAK -> this == ANY || this == FALL || this == type;
            case COLLAPSE, RESCUED -> this == ANY || this == FALL;
            case PROTOCOL -> false;
        };
    }
}
