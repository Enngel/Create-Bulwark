package com.en001.bulwark.core;

import java.util.List;

public final class CardIcons {
    public static final List<String> PERKS = List.of(
            "create_bulwark:rim_bracing", "create_bulwark:blast_skirt", "create_bulwark:sentry_light",
            "create_bulwark:hearth", "create_bulwark:second_dawn",
            "create_bulwark:rebound", "create_bulwark:thermal_lining", "create_bulwark:elastic_shell",
            "create_bulwark:resonant_memory", "create_bulwark:feather_field",
            "create_bulwark:blast_baffles", "create_bulwark:ram_plating", "create_bulwark:slipstream",
            "create_bulwark:dock_crew", "create_bulwark:silent_running");
    public static final List<String> SHAPES = List.of(
            "create_bulwark:dome", "create_bulwark:bubble", "create_bulwark:hull_skin");
    private static final float STEP = 1f / 64f;

    private CardIcons() {
    }

    public static float property(List<String> ids, String id) {
        return id == null ? 0 : (ids.indexOf(id) + 1) * STEP;
    }
}
