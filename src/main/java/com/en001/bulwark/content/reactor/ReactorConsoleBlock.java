package com.en001.bulwark.content.reactor;

import com.en001.bulwark.registry.ReactorRegistry;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

public class ReactorConsoleBlock extends ReactorMountBlock implements IBE<ReactorConsoleBlockEntity> {
    public ReactorConsoleBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return onBlockEntityUse(level, pos, be -> be.use(player));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return getBlockEntityOptional(context.getLevel(), context.getClickedPos()).filter(ReactorConsoleBlockEntity::formed).isPresent()
                ? InteractionResult.PASS : super.onWrenched(state, context);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        if (!level.isClientSide) {
            withBlockEntityDo(level, pos, be -> {
                be.signalChanged();
                be.lookAgain();
            });
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!level.isClientSide && !next.is(this)) {
            withBlockEntityDo(level, pos, be -> be.release(state.getValue(FACING)));
        }
        IBE.onRemove(state, level, pos, next);
    }

    @Override
    @Nullable
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.BLOCK;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(ReactorConsoleBlockEntity::heatSignal).orElse(0);
    }

    @Override
    public Class<ReactorConsoleBlockEntity> getBlockEntityClass() {
        return ReactorConsoleBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReactorConsoleBlockEntity> getBlockEntityType() {
        return ReactorRegistry.CONSOLE_BE.get();
    }
}
