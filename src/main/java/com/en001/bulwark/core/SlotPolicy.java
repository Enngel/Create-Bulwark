package com.en001.bulwark.core;

import com.en001.bulwark.content.module.ModuleType;

public final class SlotPolicy {
    private SlotPolicy() {
    }

    public static boolean carrier(ModuleType t) {
        return switch (t) {
            case ARCHITECT_TABLE, SHAPE_LENS, PATTERN_PROJECTOR, FREQUENCY_MODULATOR, SECTOR_DISTRIBUTOR -> true;
            default -> false;
        };
    }

    public static boolean countsTowardTotal(ModuleType t) {
        return !carrier(t) && t != ModuleType.FIELD_ANALYZER && t != ModuleType.SERVICE_METER
                && t != ModuleType.REACTOR_COUPLING;
    }

    public static boolean unique(ModuleType t) {
        return carrier(t);
    }
}
