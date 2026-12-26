package com.en001.bulwark.shape;

import java.util.Locale;

public enum PerkAbility {
    NONE,
    REBOUND,
    HIT_CAP,
    DEEP_SKIRT,
    SENTRY,
    HEARTH,
    SECOND_DAWN,
    COOL_HITS,
    ELASTIC,
    MEMORY,
    FEATHER,
    CHAIN_BLAST,
    RAM_ENERGY,
    SLIPSTREAM,
    DOCK,
    SILENT;

    private static final PerkAbility[] ALL = values();

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static PerkAbility parse(String s) {
        for (PerkAbility a : ALL) {
            if (a.id().equals(s)) {
                return a;
            }
        }
        throw new IllegalArgumentException("unknown perk ability '" + s + "'");
    }

    public static PerkAbility byOrdinal(int i) {
        return i >= 0 && i < ALL.length ? ALL[i] : NONE;
    }
}
