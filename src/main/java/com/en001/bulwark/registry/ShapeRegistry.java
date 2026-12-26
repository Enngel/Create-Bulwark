package com.en001.bulwark.registry;

import com.en001.bulwark.content.shape.ShapeCardItem;
import com.en001.bulwark.content.shape.PerkCardItem;
import com.en001.bulwark.content.shape.ShapeLensBlock;
import com.en001.bulwark.content.shape.ShapeLensBlockEntity;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.ItemEntry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.List;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class ShapeRegistry {
    public static final List<String> BUILT_IN = List.of("dome", "bubble", "hull_skin", "bastion_wall", "lance", "capsule",
            "aegis_umbrella", "ring_barrier", "layered_shell", "mirror_shell", "lattice_cage", "mesh_net", "point_bulwark");

    public static final BlockEntry<ShapeLensBlock> SHAPE_LENS = REGISTRATE.block("shape_lens", ShapeLensBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 4))
            .item().build()
            .register();

    public static final BlockEntityEntry<ShapeLensBlockEntity> SHAPE_LENS_BE = REGISTRATE
            .blockEntity("shape_lens", ShapeLensBlockEntity::new)
            .validBlocks(SHAPE_LENS)
            .register();

    public static final ItemEntry<ShapeCardItem> SHAPE_CARD = REGISTRATE.item("shape_card", ShapeCardItem::new).register();
    public static final ItemEntry<PerkCardItem> PERK_CARD = REGISTRATE.item("perk_card", PerkCardItem::new).register();

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> SHAPE_TYPE =
            BulwarkRegistry.COMPONENTS.registerComponentType("shield_type", b -> b.persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> SHIELD_PERK =
            BulwarkRegistry.COMPONENTS.registerComponentType("shield_perk", b -> b.persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    private ShapeRegistry() {
    }

    public static String id(String path) {
        return "create_bulwark:" + path;
    }

    public static void init() {
    }
}
