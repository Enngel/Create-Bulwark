package com.en001.bulwark.content.reactor;

import com.en001.bulwark.content.module.WrenchPickup;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.PushReaction;

import javax.annotation.Nullable;

public class ReactorCasingBlock extends Block implements IWrenchable, IProxyHoveringInformation {
    public static final EnumProperty<ReactorCell> CELL = EnumProperty.create("cell", ReactorCell.class);
    public static final EnumProperty<ReactorCell.Layer> LAYER = EnumProperty.create("layer", ReactorCell.Layer.class);

    public ReactorCasingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CELL, ReactorCell.NONE).setValue(LAYER, ReactorCell.Layer.BASE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CELL, LAYER);
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        ReactorConsoleBlockEntity be = ReactorLookup.of(level, pos, state);
        return be == null ? pos : be.getBlockPos();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(CELL, state.getValue(CELL).rotate(rotation));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(CELL, state.getValue(CELL).mirror(mirror));
    }

    @Override
    @Nullable
    public PushReaction getPistonPushReaction(BlockState state) {
        return state.getValue(CELL) == ReactorCell.NONE ? null : PushReaction.BLOCK;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide && !old.is(this) && state.getValue(CELL) != ReactorCell.NONE) {
            level.scheduleTick(pos, this, 30);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(CELL) == ReactorCell.NONE) {
            return;
        }
        ReactorConsoleBlockEntity be = ReactorLookup.of(level, pos, state);
        if (be == null || !be.formed()) {
            level.setBlock(pos, defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        super.onRemove(state, level, pos, next, moved);
        if (!level.isClientSide && !next.is(this)) {
            ReactorConsoleBlockEntity be = ReactorLookup.of(level, pos, state);
            if (be != null) {
                be.vesselChanged();
            }
        }
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchPickup.pickUp(state, context);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getMaxLightLevel();
    }
}
