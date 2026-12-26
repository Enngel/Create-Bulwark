package com.en001.bulwark.registry;

import com.en001.bulwark.content.energy.FieldEnergyPortBlock;
import com.en001.bulwark.content.energy.FieldEnergyPortBlockEntity;
import com.en001.bulwark.core.FieldEnergy;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class EnergyRegistry {
    public static final BlockEntry<FieldEnergyPortBlock> ENERGY_PORT = REGISTRATE
            .block("field_energy_port", FieldEnergyPortBlock::new)
            .initialProperties(() -> Blocks.COPPER_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_ORANGE).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntityEntry<FieldEnergyPortBlockEntity> ENERGY_PORT_BE = REGISTRATE
            .blockEntity("field_energy_port", FieldEnergyPortBlockEntity::new)
            .validBlocks(ENERGY_PORT)
            .register();

    public static final BlockEntry<com.en001.bulwark.content.energy.EmergencyRackBlock> EMERGENCY_RACK = REGISTRATE
            .block("emergency_rack", com.en001.bulwark.content.energy.EmergencyRackBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_RED).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntityEntry<com.en001.bulwark.content.energy.EmergencyRackBlockEntity> EMERGENCY_RACK_BE = REGISTRATE
            .blockEntity("emergency_rack", com.en001.bulwark.content.energy.EmergencyRackBlockEntity::new)
            .validBlocks(EMERGENCY_RACK)
            .register();

    public static final BlockEntry<com.en001.bulwark.content.energy.MooringCouplerBlock> MOORING_COUPLER = REGISTRATE
            .block("mooring_coupler", com.en001.bulwark.content.energy.MooringCouplerBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_RED).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntityEntry<com.en001.bulwark.content.energy.MooringCouplerBlockEntity> MOORING_COUPLER_BE = REGISTRATE
            .blockEntity("mooring_coupler", com.en001.bulwark.content.energy.MooringCouplerBlockEntity::new)
            .validBlocks(MOORING_COUPLER)
            .register();

    public static final BlockEntry<com.en001.bulwark.content.energy.WardPlateBlock> WARD_PLATE = REGISTRATE
            .block("ward_plate", com.en001.bulwark.content.energy.WardPlateBlock::new)
            .initialProperties(() -> Blocks.IRON_BLOCK)
            .properties(p -> p.mapColor(MapColor.COLOR_RED).strength(3.0f, 6.0f).sound(SoundType.COPPER).noOcclusion())
            .item().build()
            .register();

    public static final BlockEntityEntry<com.en001.bulwark.content.energy.WardPlateBlockEntity> WARD_PLATE_BE = REGISTRATE
            .blockEntity("ward_plate", com.en001.bulwark.content.energy.WardPlateBlockEntity::new)
            .validBlocks(WARD_PLATE)
            .register();

    private EnergyRegistry() {
    }

    public static void init() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, EnergyRegistry::capabilities);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> FieldEnergy.clear());
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ENERGY_PORT_BE.get(), (be, side) -> be.energy());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, EMERGENCY_RACK_BE.get(), (be, side) -> be.items());
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> FieldEnergy.forBus(level, pos),
                BulwarkRegistry.FIELD_BUS.get());
    }
}
