package com.en001.bulwark.content.service;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ServiceConfig {
    public static ModConfigSpec.IntValue MOST_HOURS;

    private ServiceConfig() {
    }

    public static void define(ModConfigSpec.Builder b) {
        b.push("service");
        MOST_HOURS = b.comment("Hours of paid time a Service Meter can hold. When another payment no longer fits whole, it locks what stands on it.")
                .defineInRange("mostHours", 168, 1, 8760);
        b.pop();
    }
}
