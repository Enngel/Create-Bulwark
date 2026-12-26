package com.en001.bulwark.core;

import java.util.Locale;

public enum CoreState {
    OFFLINE,
    STANDBY,
    ONLINE,
    STRAINED,
    CRITICAL,
    LOCKOUT,
    COLD_START;

    public static CoreState byId(int id) {
        CoreState[] v = values();
        return id >= 0 && id < v.length ? v[id] : OFFLINE;
    }

    public String key() {
        return "create_bulwark.state." + name().toLowerCase(Locale.ROOT);
    }

    public boolean projecting() {
        return this == ONLINE || this == STRAINED || this == CRITICAL || this == COLD_START;
    }
}
