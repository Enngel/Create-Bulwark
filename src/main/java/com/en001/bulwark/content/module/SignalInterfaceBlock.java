package com.en001.bulwark.content.module;

import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.registry.IoRegistry;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class SignalInterfaceBlock extends LampModuleBlock {
    public SignalInterfaceBlock(Properties properties) {
        super(properties, ModuleType.SIGNAL_INTERFACE);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SignalInterfaceBlockEntity be ? be.comparator() : 0;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SignalInterfaceBlockEntity be) {
            be.updateSignal(level.getBestNeighborSignal(pos), true);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())
                && level.getBlockEntity(pos) instanceof SignalInterfaceBlockEntity be) {
            be.updateSignal(level.getBestNeighborSignal(pos), false);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SignalInterfaceBlockEntity be)
                || (!player.isShiftKeyDown() && !be.pulseMode())) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer actor) {
            click(actor, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    void click(ServerPlayer actor, BlockPos pos) {
        ServerLevel server = actor.serverLevel();
        if (!(server.getBlockEntity(pos) instanceof SignalInterfaceBlockEntity be) || (!actor.isShiftKeyDown() && !be.pulseMode())
                || !be.mayBeUsedBy(actor)) {
            return;
        }
        if (actor.isShiftKeyDown()) {
            BlockPos core = be.bulwark$core();
            CoreAssembly assembly = CoreAssembly.of(server, core);
            be.changeMode(assembly != null && (server.hasNeighborSignal(core) || assembly.state().projecting()));
        } else {
            be.toggle();
        }
        actor.displayClientMessage(Component.translatable("create_bulwark.signal." + (!be.pulseMode() ? "level" : be.commands() > 0 ? "pulse_on" : "pulse_off")), true);
    }

    @Override
    public BlockEntityType<SignalInterfaceBlockEntity> getBlockEntityType() {
        return IoRegistry.SIGNAL_INTERFACE_BE.get();
    }

    @Override
    public <S extends BlockEntity> BlockEntityTicker<S> getTicker(Level level, BlockState state, BlockEntityType<S> type) {
        return new SmartBlockEntityTicker<>();
    }
}
