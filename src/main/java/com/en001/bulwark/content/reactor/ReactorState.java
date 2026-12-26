package com.en001.bulwark.content.reactor;

import java.util.Locale;

public enum ReactorState {
    OFF,
    NO_FUEL,
    WARMING,
    RUNNING,
    STANDBY,
    TRIPPED,
    LOCKED;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "create_bulwark.reactor.state." + id();
    }

    public static ReactorState byOrdinal(int i) {
        return i >= 0 && i < values().length ? values()[i] : OFF;
    }

    public boolean reacting() {
        return this == RUNNING;
    }
}
