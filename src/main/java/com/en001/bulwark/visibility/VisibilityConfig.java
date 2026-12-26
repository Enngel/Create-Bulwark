package com.en001.bulwark.visibility;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class VisibilityConfig {
    public enum MapAccess {
        OFF,
        ALLIES,
        NEARBY
    }

    private static ModConfigSpec.BooleanValue distantFields;
    private static ModConfigSpec.DoubleValue minimumRadius;
    private static ModConfigSpec.DoubleValue maximumRange;
    private static ModConfigSpec.BooleanValue buriedFields;
    private static ModConfigSpec.EnumValue<MapAccess> mapAccess;

    private VisibilityConfig() {
    }

    public static void define(ModConfigSpec.Builder b) {
        b.comment("Large fields seen from far away").push("visibility");
        distantFields = b.comment("Players also receive the look of a large field while its generator is outside the area their game has loaded.",
                "Off = such a field can be an invisible wall. No chunk is ever loaded for this").define("distantFields", true);
        minimumRadius = b.comment("Only fields at least this large (blocks of radius)").defineInRange("minimumRadius", 32.0, 1.0, 1024.0);
        maximumRange = b.comment("Farthest distance from the field's surface at which a player receives it. The range grows with the field",
                "(4 blocks per block of radius, at least 112)").defineInRange("maximumRange", 384.0, 16.0, 4096.0);
        buriedFields = b.comment("Also send fields that lie completely under the ground. Off keeps underground bases secret")
                .define("buriedFields", false);
        mapAccess = b.comment("Who may see large fields on Xaero's Minimap and World Map: OFF, ALLIES (the owner, trusted players and the",
                "owner's team) or NEARBY (everyone who is near enough to see the field in the world)").defineEnum("mapAccess", MapAccess.NEARBY);
        b.pop();
    }

    static boolean enabled() {
        return value(distantFields, true);
    }

    static double minimumRadius() {
        return value(minimumRadius, 32.0);
    }

    static double maximumRange() {
        return value(maximumRange, 384.0);
    }

    static boolean buriedFields() {
        return value(buriedFields, false);
    }

    static MapAccess mapAccess() {
        return value(mapAccess, MapAccess.NEARBY);
    }

    private static <T> T value(ModConfigSpec.ConfigValue<T> config, T fallback) {
        try {
            return config == null ? fallback : config.get();
        } catch (IllegalStateException notLoaded) {
            return fallback;
        }
    }
}
