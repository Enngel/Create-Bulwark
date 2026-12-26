package com.en001.bulwark.content.module;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.bus.FieldBusBlock;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlock;
import com.en001.bulwark.content.reactor.ReactorCirculatorBlock;
import com.en001.bulwark.content.reactor.ReactorLookup;
import com.en001.bulwark.content.reactor.ReactorMountBlock;
import com.en001.bulwark.content.service.ServiceMeterBlockEntity;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.FieldEnergy;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.registry.GeneratorRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class FieldGuard {
    private FieldGuard() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickBlock.class, FieldGuard::onUse);
        bus.addListener(EventPriority.HIGHEST, PlayerInteractEvent.LeftClickBlock.class, FieldGuard::onHit);
        bus.addListener(EventPriority.HIGH, BlockEvent.EntityPlaceEvent.class, FieldGuard::onPlace);
    }

    private static void onHit(PlayerInteractEvent.LeftClickBlock event) {
        if (AllBlocks.CLIPBOARD.isIn(event.getItemStack()) && event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof ServerPlayer player
                && FieldAccessService.loaded(level, event.getPos()) instanceof SmartBlockEntity be && be instanceof BulwarkModule) {
            if (!FieldAccessService.mayEditModule(level, event.getPos(), player)) {
                event.setCanceled(true);
            } else if (be instanceof SmartModuleBlockEntity module) {
                module.usedBy(player);
            }
        }
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel level && !level.captureBlockSnapshots && !level.capturedBlockSnapshots.isEmpty()) {
            level.capturedBlockSnapshots.clear();
        }
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer player)
                || !(FieldAccessService.loaded(level, event.getPos()) instanceof SmartBlockEntity be && be instanceof BulwarkModule)) {
            return;
        }
        if (player.isShiftKeyDown() && !event.getItemStack().isEmpty()) {
            return;
        }
        if (be instanceof ServiceMeterBlockEntity && !player.isShiftKeyDown() && event.getItemStack().isEmpty()) {
            return;
        }
        if (!FieldAccessService.mayEditModule(level, event.getPos(), player)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        if (be instanceof SmartModuleBlockEntity module) {
            module.usedBy(player);
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            if (FieldAccessService.loaded(level, event.getPos()) instanceof SmartModuleBlockEntity module) {
                module.disown();
            }
            return;
        }
        Block block = event.getPlacedBlock().getBlock();
        if (FieldAccessService.loaded(level, event.getPos().below()) instanceof ServiceMeterBlockEntity meter
                && refuse(event, level, meter.bulwark$core() != null ? meter.bulwark$core() : coreBeside(level, meter.getBlockPos()), player)) {
            return;
        }
        if (block instanceof DisplayLinkBlock) {
            BlockPos source = event.getPos().relative(event.getPlacedBlock().getValue(DisplayLinkBlock.FACING).getOpposite());
            BlockPos core = FieldAccessService.loaded(level, source) instanceof BulwarkModule m ? m.bulwark$core() : coreAt(level, source);
            refuse(event, level, core, player);
            return;
        }
        if ((block instanceof ReactorMountBlock || block instanceof ReactorCirculatorBlock) && BulwarkConfig.get(BulwarkConfig.ACCESS_GUARD_PLACEMENT)
                && !ReactorLookup.mayTouch(level, event.getPos(), player)) {
            cancel(event, player);
            return;
        }
        if (!(block instanceof BulwarkModuleBlockProvider || block instanceof FieldBusBlock || block instanceof BulwarkGeneratorBlock)) {
            return;
        }
        Set<BlockPos> beside = new HashSet<>();
        List<BlockPos> cells = new ArrayList<>(List.of(BlockPos.ZERO));
        if (block instanceof BulwarkGeneratorBlock generator) {
            cells.addAll(generator.generatorClass().footprint().parts());
        }
        for (BlockPos cell : cells) {
            for (Direction d : Direction.values()) {
                beside.add(event.getPos().offset(cell).relative(d));
            }
        }
        for (BlockPos at : beside) {
            if (refuse(event, level, coreAt(level, at), player)) {
                return;
            }
        }
        if (FieldAccessService.loaded(level, event.getPos()) instanceof SmartModuleBlockEntity module) {
            module.usedBy(player);
        }
    }

    private static boolean refuse(BlockEvent.EntityPlaceEvent event, ServerLevel level, BlockPos at, ServerPlayer player) {
        BlockEntity core = BulwarkConfig.get(BulwarkConfig.ACCESS_GUARD_PLACEMENT) ? FieldAccessService.loaded(level, at) : null;
        if (core == null || PassageStore.owner(core) == null || FieldAccessService.check(core, player).allowed()) {
            return false;
        }
        cancel(event, player);
        return true;
    }

    private static void cancel(BlockEvent.EntityPlaceEvent event, ServerPlayer player) {
        event.setCanceled(true);
        player.displayClientMessage(Component.translatable("create_bulwark.access.attach").withStyle(ChatFormatting.RED), true);
    }

    public static BlockPos coreBeside(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockPos core = coreAt(level, pos.relative(d));
            if (core != null) {
                return core;
            }
        }
        return null;
    }

    private static BlockPos coreAt(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return null;
        }
        if (level.getBlockState(pos).getBlock() instanceof FieldBusBlock) {
            return FieldEnergy.coreOfBus(level, pos);
        }
        if (FieldAccessService.loaded(level, pos) instanceof BulwarkCoreHolder) {
            return pos;
        }
        BlockEntity main = GeneratorRegistry.mainEntity(level, pos);
        return main == null ? null : main.getBlockPos();
    }
}
