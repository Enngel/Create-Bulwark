package com.en001.bulwark.core.io;

import java.util.Locale;

public enum IoChannel {
    STANDBY(true),
    ENABLE(true),
    SIZE(true),
    STYLE(true),
    TYPE(true),
    INTEGRITY(false),
    ONLINE(false),
    STRAINED(false),
    CRITICAL(false),
    COLLAPSED(false),
    HIT(false),
    TEMPERATURE(false),
    CHARGE(false),
    HOSTILE(false),
    LANDING(true),
    GATE_FORE(true),
    GATE_AFT(true),
    GATE_PORT(true),
    GATE_STARBOARD(true),
    GATE_TOP(true),
    SECTORS_OPEN(false),
    WEAKEST_SECTOR(false),
    THREAT_SIDE(false),
    THREAT_DISTANCE(false),
    POWER(true),
    ENERGY(false),
    STARVED(false),
    OVERHEAT(false),
    PERK(false),
    BOOST_SIDE(true),
    PROTOCOL(true),
    CELLS(false),
    FALLING(false);

    private final boolean input;

    IoChannel(boolean input) {
        this.input = input;
    }

    public boolean input() {
        return input;
    }

    public boolean analog() {
        return this == SIZE || this == STYLE || this == TYPE || this == INTEGRITY || this == TEMPERATURE || this == CHARGE
                || this == SECTORS_OPEN || this == WEAKEST_SECTOR || this == THREAT_SIDE || this == THREAT_DISTANCE || this == POWER
                || this == ENERGY || this == PERK || this == BOOST_SIDE
                || this == PROTOCOL || this == CELLS || this == FALLING;
    }

    public boolean reshapes() {
        return input && this != STANDBY && this != ENABLE && this != BOOST_SIDE && this != PROTOCOL;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "create_bulwark.link.channel." + id();
    }

    public static IoChannel byId(int ordinal) {
        IoChannel[] v = values();
        return ordinal >= 0 && ordinal < v.length ? v[ordinal] : STANDBY;
    }
}
