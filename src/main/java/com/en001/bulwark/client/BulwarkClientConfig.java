package com.en001.bulwark.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class BulwarkClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue CUSTOM_RENDERER;
    public static final ModConfigSpec.ConfigValue<String> DEFAULT_STYLE;
    public static final ModConfigSpec.DoubleValue OPACITY;
    public static final ModConfigSpec.DoubleValue EFFECT_INTENSITY;
    public static final ModConfigSpec.BooleanValue REDUCED_FLASHING;
    public static final ModConfigSpec.BooleanValue COLORBLIND;
    public static final ModConfigSpec.IntValue MAX_RIPPLES;
    public static final ModConfigSpec.IntValue PARTICLES_PER_SECOND;
    public static final ModConfigSpec.DoubleValue LOD_NEAR;
    public static final ModConfigSpec.DoubleValue LOD_FAR;
    public static final ModConfigSpec.DoubleValue SHADER_GLOW;
    public static final ModConfigSpec.BooleanValue LOW_SHIELD_GEOMETRY;
    public static final ModConfigSpec.DoubleValue DISTANT_RANGE;
    public static final ModConfigSpec.BooleanValue HULL_SKIN_OUTSIDE_ONLY;
    public static final ModConfigSpec.BooleanValue APPROACH_HIGHLIGHT;
    public static final ModConfigSpec.BooleanValue MAP_MINIMAP;
    public static final ModConfigSpec.BooleanValue MAP_WORLD_MAP;
    public static final ModConfigSpec.BooleanValue MAP_FIELD_COLOR;
    public static final ModConfigSpec.IntValue MAP_COLOR;
    public static final ModConfigSpec.IntValue MAP_OUTLINE_OPACITY;
    public static final ModConfigSpec.IntValue MAP_FILL_OPACITY;
    public static final ModConfigSpec.BooleanValue CAMERA_SHAKE;
    public static final ModConfigSpec.BooleanValue CULL_OFF_SCREEN;
    public static final ModConfigSpec.BooleanValue JOIN_TRIANGLES;
    public static final ModConfigSpec.BooleanValue DEBUG_RENDER_STATS;
    public static final ModConfigSpec.DoubleValue HUM_VOLUME;
    public static final ModConfigSpec.BooleanValue REDUCED_MOTION;
    public static final ModConfigSpec.IntValue BLOCK_ANIMATION_DISTANCE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("visuals");
        CUSTOM_RENDERER = b.comment("Draw Bulwark-linked fields with Bulwark's data-driven renderer (false = base mod look)").define("customRenderer", true);
        DEFAULT_STYLE = b.comment("Style used when a field has no Pattern Projector").define("defaultStyle", com.en001.bulwark.visual.StyleIds.FALLBACK);
        OPACITY = b.comment("Global field opacity multiplier").defineInRange("opacity", 1.0, 0.0, 3.0);
        EFFECT_INTENSITY = b.comment("Impact effects intensity (ripples, particles, shake)").defineInRange("effectIntensity", 1.0, 0.0, 2.0);
        LOD_NEAR = b.comment("Beyond this distance, layers listed in a pattern's lod are dropped").defineInRange("lodNear", 48.0, 0.0, 1024.0);
        LOD_FAR = b.comment("Beyond this distance only the first layer is drawn").defineInRange("lodFar", 128.0, 0.0, 4096.0);
        LOW_SHIELD_GEOMETRY = b.comment("Reduce shield render mesh detail on this client. Collision is unchanged.")
                .define("lowShieldGeometry", true);
        SHADER_GLOW = b.comment("While a shader pack is on: strength of the field's glowing lines, rims, impact waves and ground ring (1 = as without shaders)")
                .defineInRange("shaderGlow", 1.5, 0.0, 3.0);
        HULL_SKIN_OUTSIDE_ONLY = b.comment("Draw a ship's Hull Skin only from the outside: the crew does not see it on walls, floors and",
                "windows from inside the ship. Off = both sides").define("hullSkinOutsideOnly", true);
        DISTANT_RANGE = b.comment("Farthest a large field is drawn, in blocks from its surface. Smaller fields are drawn less far (4 blocks per",
                "block of radius, at least 112)").defineInRange("distantRange", 384.0, 64.0, 4096.0);
        APPROACH_HIGHLIGHT = b.comment("Show a lattice on the part of a field you are about to hit, when that field would stop you or your vehicle")
                .define("approachHighlight", true);
        b.pop();
        b.push("budgets");
        MAX_RIPPLES = b.defineInRange("maxRipplesPerField", 12, 0, 64);
        PARTICLES_PER_SECOND = b.defineInRange("particlesPerSecondPerField", 120, 0, 5000);
        b.pop();
        b.push("accessibility");
        REDUCED_FLASHING = b.comment("No pulses, flicker or flashes").define("reducedFlashing", false);
        COLORBLIND = b.comment("Integrity colours use a blue→yellow palette").define("colorblind", false);
        CAMERA_SHAKE = b.define("cameraShake", true);
        REDUCED_MOTION = b.comment("Machines show their state with steady light instead of sweeps, spins and breathing")
                .define("reducedMotion", false);
        b.pop();
        b.push("blocks");
        BLOCK_ANIMATION_DISTANCE = b.comment("Bulwark blocks farther than this (blocks) skip their reaction and motion layer")
                .defineInRange("animationDistance", 40, 16, 64);
        b.pop();
        b.push("map");
        MAP_MINIMAP = b.comment("Show large shields on Xaero's Minimap, when it is installed").define("minimap", true);
        MAP_WORLD_MAP = b.comment("Show large shields on Xaero's World Map, when it is installed").define("worldMap", true);
        MAP_FIELD_COLOR = b.comment("Draw each shield in its own colour (false = the colour below)").define("fieldColor", true);
        MAP_COLOR = b.comment("Map colour when fieldColor is false, as 0xRRGGBB").defineInRange("color", 0x5AC8FA, 0, 0xFFFFFF);
        MAP_OUTLINE_OPACITY = b.comment("Opacity of a shield's outline on the map, in percent").defineInRange("outlineOpacity", 70, 0, 100);
        MAP_FILL_OPACITY = b.comment("Opacity of the area inside a shield on the map, in percent").defineInRange("fillOpacity", 12, 0, 100);
        b.pop();
        b.push("sound");
        HUM_VOLUME = b.comment("Volume of the running hum of nearby fields and machines (0 = off)").defineInRange("humVolume", 1.0, 0.0, 2.0);
        b.pop();
        b.push("debug");
        CULL_OFF_SCREEN = b.comment("Do not build the parts of a field that are off screen (faster, same picture). Turn off only if a",
                "shader pack that bends the world makes parts of a field vanish near the screen edge").define("cullOffScreen", true);
        JOIN_TRIANGLES = b.comment("Build two neighbouring field triangles as one quad (faster). Turn off if a shader pack shades",
                "fields differently").define("joinTriangles", true);
        DEBUG_RENDER_STATS = b.comment("Log the field renderer's CPU time and triangle counts every 400 frames").define("renderStats", false);
        b.pop();
        SPEC = b.build();
    }

    private BulwarkClientConfig() {
    }

    public static double d(ModConfigSpec.DoubleValue v, double def) {
        try {
            return v.getAsDouble();
        } catch (Exception e) {
            return def;
        }
    }

    public static boolean b(ModConfigSpec.BooleanValue v, boolean def) {
        try {
            return v.getAsBoolean();
        } catch (Exception e) {
            return def;
        }
    }

    public static int i(ModConfigSpec.IntValue v, int def) {
        try {
            return v.getAsInt();
        } catch (Exception e) {
            return def;
        }
    }

    public static String s(ModConfigSpec.ConfigValue<String> v, String def) {
        try {
            return v.get();
        } catch (Exception e) {
            return def;
        }
    }
}
