package com.en001.bulwark.compat.cc;

import com.en001.bulwark.core.io.ComputerPlacers;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.registry.IoRegistry;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class CcCompat {
    private CcCompat() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterCapabilitiesEvent.class, CcCompat::capabilities);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> FieldPeripheral.tickAll());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> FieldPeripheral.clearAll());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BlockEvent.EntityPlaceEvent.class, CcCompat::placed);
        com.en001.bulwark.core.io.FieldSignals.listen(FieldPeripheral::hear);
    }

    private static void placed(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level
                && "computercraft".equals(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()).getNamespace())
                && level.getBlockEntity(event.getPos()) instanceof BlockEntity be) {
            CompoundTag data = be.saveCustomOnly(level.registryAccess());
            if (data.contains("ComputerId")) {
                ComputerPlacers.placed(level, data.getInt("ComputerId"), event.getEntity() instanceof Player p ? p.getUUID() : null);
            }
        }
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        BlockCapability<IPeripheral, Direction> cap = PeripheralCapability.get();
        event.registerBlockEntity(cap, com.en001.bulwark.registry.GeneratorRegistry.GENERATOR_BE.get(), (be, side) -> FieldPeripheral.of(be));
        event.registerBlockEntity(cap, com.en001.bulwark.registry.AnchorRegistry.FIELD_ANCHOR_BE.get(), (be, side) -> FieldPeripheral.of(be));
        event.registerBlock(cap, (level, pos, state, be, side) -> {
            var main = com.en001.bulwark.registry.GeneratorRegistry.mainEntity(level, pos);
            return main == null ? null : FieldPeripheral.of(main);
        }, com.en001.bulwark.registry.GeneratorRegistry.PART.get());
        event.registerBlockEntity(cap, IoRegistry.FIELD_LINK_BE.get(), (be, side) -> FieldPeripheral.of(be));
        event.registerBlockEntity(cap, BulwarkRegistry.THREAT_RELAY_BE.get(), (be, side) -> FieldPeripheral.of(be));
        event.registerBlockEntity(cap, IoRegistry.SIGNAL_INTERFACE_BE.get(), (be, side) -> FieldPeripheral.of(be));
        event.registerBlockEntity(cap, com.en001.bulwark.registry.SensorRegistry.IMPACT_SENSOR_BE.get(), (be, side) -> FieldPeripheral.of(be));
    }
}
