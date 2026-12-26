package com.en001.bulwark.registry;

import com.en001.bulwark.content.anchor.AnchorLink;
import com.en001.bulwark.content.anchor.FieldAnchorBlock;
import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.content.anchor.FieldAnchorItem;
import com.mojang.serialization.Codec;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class AnchorRegistry {
    public static final BlockEntry<FieldAnchorBlock> FIELD_ANCHOR = REGISTRATE.block("field_anchor", FieldAnchorBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0f, 600.0f).sound(SoundType.COPPER).noOcclusion()
                    .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
                    .lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 7 : 2))
            .item(FieldAnchorItem::new).properties(p -> p.stacksTo(16)).build()
            .register();

    public static final BlockEntityEntry<FieldAnchorBlockEntity> FIELD_ANCHOR_BE = REGISTRATE
            .<FieldAnchorBlockEntity>blockEntity("field_anchor", (type, pos, state) -> new FieldAnchorBlockEntity(pos, state))
            .validBlocks(FIELD_ANCHOR)
            .register();

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AnchorLink>> LINK =
            BulwarkRegistry.COMPONENTS.registerComponentType("anchor_link", b -> b.persistent(AnchorLink.CODEC)
                    .networkSynchronized(AnchorLink.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Double>> CHARGE =
            BulwarkRegistry.COMPONENTS.registerComponentType("anchor_charge", b -> b.persistent(Codec.DOUBLE)
                    .networkSynchronized(ByteBufCodecs.DOUBLE));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> RADIUS =
            BulwarkRegistry.COMPONENTS.registerComponentType("anchor_radius", b -> b.persistent(Codec.FLOAT)
                    .networkSynchronized(ByteBufCodecs.FLOAT));

    private AnchorRegistry() {
    }

    public static void init() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, e ->
                e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FIELD_ANCHOR_BE.get(), (be, side) -> be.fuelAccess()));
    }
}
