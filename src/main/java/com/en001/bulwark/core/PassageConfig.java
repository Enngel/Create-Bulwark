package com.en001.bulwark.core;

import com.en001.bulwark.BulwarkConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class PassageConfig {
    public static ModConfigSpec.BooleanValue ENABLED;
    public static ModConfigSpec.IntValue ENTITY_CHECKS_PER_TICK;
    public static ModConfigSpec.IntValue GLOBAL_ENTITY_CHECKS_PER_TICK;
    public static ModConfigSpec.DoubleValue DEFAULT_REPEL;
    public static ModConfigSpec.DoubleValue REPEL_FC;
    public static ModConfigSpec.DoubleValue SHIP_RAM_DAMAGE;

    @SuppressWarnings("unused")
    private static final Object SPEC_INIT = BulwarkConfig.SPEC;

    private PassageConfig() {
    }

    public static void define(ModConfigSpec.Builder b) {
        b.comment("Passage rules (Field Architect's Table, Passage tab)").push("passage");
        ENABLED = b.comment("Master switch. Off: every field behaves like the base mod, whatever its rules say")
                .define("enabled", true);
        ENTITY_CHECKS_PER_TICK = b.comment("Most entity crossings tested per field per tick (players, mobs, items...). "
                        + "Projectiles are not counted: the base mod tests those")
                .defineInRange("entityChecksPerTick", 96, 0, 4096);
        GLOBAL_ENTITY_CHECKS_PER_TICK = b.comment("Most entity crossings tested per tick by ALL fields of a dimension together. The fields",
                        "take turns starting first, so a server with many fields shares the work fairly")
                .defineInRange("globalEntityChecksPerTick", 2048, 0, 1 << 20);
        DEFAULT_REPEL = b.comment("Repulsion of a field whose own setting is not set: how hard the passage rules push back ENTITIES they",
                        "refuse (players, mobs, items...). It does not touch projectiles; their bounce is",
                        "damage.projectiles.* (bounceStrength, shellBounceChance)")
                .defineInRange("defaultRepel", 0.35, 0.0, 1.0);
        REPEL_FC = b.comment("Pulse a field spends to throw back something moving at 1 block per tick at full Repel (scales with speed",
                        "and the Repel setting)")
                .defineInRange("repelPulsePerBounce", 40.0, 0.0, 1.0e6);
        SHIP_RAM_DAMAGE = b.comment("Impact damage a physics object (Aeronautics ship, block with physics) does when it rams a field",
                        "whose rules shut it out, per block/second of speed into the field and per block of its size (cube root of its volume)")
                .defineInRange("shipRamDamage", 2.0, 0.0, 1.0e6);
        b.comment("Field options (Passage tab, second page). Upkeep values are extra shares of the field's FE upkeep while",
                "the option is on and the field is up (0.5 = +50 %)").push("options");
        SOLID_UPKEEP = b.comment("Solid: nothing crosses either way").defineInRange("solidUpkeep", 0.5, 0.0, 100.0);
        SANCTUARY_UPKEEP = b.comment("Sanctuary: no hostile mob spawns inside").defineInRange("sanctuaryUpkeep", 0.25, 0.0, 100.0);
        TELEPORT_UPKEEP = b.comment("Teleport blocking").defineInRange("teleportUpkeep", 0.05, 0.0, 100.0);
        WEATHER_UPKEEP = b.comment("Weather: no rain or snow inside").defineInRange("weatherUpkeep", 0.05, 0.0, 100.0);
        FLUIDS_UPKEEP = b.comment("Fluid blocking (and the air pocket)").defineInRange("fluidsUpkeep", 0.1, 0.0, 100.0);
        FLUID_DEPTH_UPKEEP = b.comment("Extra share per block of water above an underwater field (deep fields cost more)")
                .defineInRange("fluidDepthUpkeep", 0.01, 0.0, 10.0);
        POCKET_COLUMNS = b.comment("Air pocket: columns of the field cleared of water per tick (higher = faster, more work)")
                .defineInRange("pocketColumnsPerTick", 16, 1, 1024);
        REPULSE_FC = b.comment("Hostile repulsion: Pulse per push").defineInRange("repulsePulsePerPush", 60.0, 0.0, 1.0e6);
        REPULSE_DAMAGE = b.comment("Hostile repulsion: damage a pushed mob takes (at most once a second per mob)")
                .defineInRange("repulseDamage", 1.0, 0.0, 1000.0);
        LIGHTNING_DAMAGE = b.comment("Weather: integrity damage when lightning strikes the field instead of the inside")
                .defineInRange("lightningDamage", 40.0, 0.0, 1.0e6);
        b.pop();
        b.pop();
    }

    public static ModConfigSpec.DoubleValue SOLID_UPKEEP, SANCTUARY_UPKEEP, TELEPORT_UPKEEP, WEATHER_UPKEEP, FLUIDS_UPKEEP, FLUID_DEPTH_UPKEEP,
            REPULSE_FC, REPULSE_DAMAGE, LIGHTNING_DAMAGE;
    public static ModConfigSpec.IntValue POCKET_COLUMNS;


    public static double extrasUpkeep(PassageRules r, int waterAbove) {
        if (r == null) {
            return 1.0;
        }
        double m = 1.0;
        if (r.has(PassageRules.Extra.SOLID)) {
            m += BulwarkConfig.get(SOLID_UPKEEP);
        }
        if (r.has(PassageRules.Extra.SANCTUARY)) {
            m += BulwarkConfig.get(SANCTUARY_UPKEEP);
        }
        if (r.has(PassageRules.Extra.TELEPORT)) {
            m += BulwarkConfig.get(TELEPORT_UPKEEP);
        }
        if (r.has(PassageRules.Extra.WEATHER)) {
            m += BulwarkConfig.get(WEATHER_UPKEEP);
        }
        if (r.blocksFluids()) {
            m += BulwarkConfig.get(FLUIDS_UPKEEP) + Math.max(0, waterAbove) * BulwarkConfig.get(FLUID_DEPTH_UPKEEP);
        }
        return m;
    }

    public static int pocketColumns() {
        return BulwarkConfig.get(POCKET_COLUMNS);
    }

    public static double repulseFc() {
        return BulwarkConfig.get(REPULSE_FC);
    }

    public static double repulseDamage() {
        return BulwarkConfig.get(REPULSE_DAMAGE);
    }

    public static double lightningDamage() {
        return BulwarkConfig.get(LIGHTNING_DAMAGE);
    }

    public static boolean enabled() {
        return BulwarkConfig.get(ENABLED);
    }

    public static double defaultRepel() {
        return BulwarkConfig.get(DEFAULT_REPEL);
    }

    public static double repelFc() {
        return BulwarkConfig.get(REPEL_FC);
    }

    public static double shipRamDamage() {
        return BulwarkConfig.get(SHIP_RAM_DAMAGE);
    }

    public static int globalEntityChecksPerTick() {
        return BulwarkConfig.get(GLOBAL_ENTITY_CHECKS_PER_TICK);
    }

    public static int rotationStart(long tick, int fields) {
        return fields <= 0 ? 0 : (int) Math.floorMod(tick, (long) fields);
    }

    public static int entityChecksPerTick() {
        return BulwarkConfig.get(ENTITY_CHECKS_PER_TICK);
    }
}
