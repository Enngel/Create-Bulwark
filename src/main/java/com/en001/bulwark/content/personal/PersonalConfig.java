package com.en001.bulwark.content.personal;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class PersonalConfig {
    public static ModConfigSpec.BooleanValue ENABLED;
    public static ModConfigSpec.DoubleValue PULSE_PER_POINT;

    private PersonalConfig() {
    }

    public static void define(ModConfigSpec.Builder b) {
        b.push("personal");
        ENABLED = b.comment("Personal Field Units work: they protect their wearer, fill up and take cells. Off: they keep their charge and do nothing").define("enabled", true);
        PULSE_PER_POINT = b.comment("Pulse a Personal Field Unit pays per health point it takes (a full unit holds 40,000)")
                .defineInRange("pulsePerHealthPoint", 1000.0, 1.0, 40_000.0);
        b.pop();
    }
}
