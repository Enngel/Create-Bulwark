package com.en001.bulwark.content.anchor;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class AnchorConfig {
    public static ModConfigSpec.IntValue RANGE, SEATS;
    public static ModConfigSpec.DoubleValue LOSS_AT_RANGE, PARENT_KEEPS;

    private AnchorConfig() {
    }

    public static void define(ModConfigSpec.Builder b) {
        b.push("anchor");
        RANGE = b.comment("How far from its generator a Field Anchor can be fed, in blocks").defineInRange("range", 96, 8, 1024);
        LOSS_AT_RANGE = b.comment("Share of the FE lost at the full range; nearer anchors lose less, in proportion to the distance")
                .defineInRange("lossAtRange", 0.5, 0.0, 0.95);
        PARENT_KEEPS = b.comment("A generator sends FE only from the part of its store above this share")
                .defineInRange("generatorKeeps", 0.5, 0.0, 1.0);
        SEATS = b.comment("Field Anchors one generator feeds at once. -1 = by class: Small 1, Hull and Medium 2, Big 4, Large 6, Gigantic 8")
                .defineInRange("anchorsPerGenerator", -1, -1, 64);
        b.pop();
    }
}
