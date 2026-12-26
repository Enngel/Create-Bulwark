package com.en001.bulwark.registry;

import com.en001.bulwark.Bulwark;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

public final class BulwarkTags {
    public static final TagKey<Block> FIELD_BUS_CONNECTABLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "field_bus_connectable"));

    private BulwarkTags() {
    }
}
