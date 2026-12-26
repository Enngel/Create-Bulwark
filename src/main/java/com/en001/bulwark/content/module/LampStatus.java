package com.en001.bulwark.content.module;

import com.en001.bulwark.core.CoreState;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum LampStatus implements StringRepresentable {
    OFF, STANDBY, ACTIVE, STRAINED, CRITICAL, LOCKOUT;

    private static final LampStatus[] VALUES = values();

    public static LampStatus of(CoreState state, boolean linked) {
        return VALUES[com.en001.bulwark.core.ModuleDisplay.lamp(state, linked)];
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
