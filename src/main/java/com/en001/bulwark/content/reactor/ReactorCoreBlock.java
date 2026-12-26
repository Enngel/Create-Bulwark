package com.en001.bulwark.content.reactor;

import javax.annotation.Nullable;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import com.en001.bulwark.content.module.WrenchPickup;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ReactorCoreBlock extends Block implements IWrenchable, IProxyHoveringInformation {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    private static final VoxelShape DRIVE = Block.box(0, 0, 0, 16, 14, 16);
    private final boolean drive;

    public ReactorCoreBlock(Properties properties, boolean drive) {
        super(properties);
        this.drive = drive;
        registerDefaultState(defaultBlockState().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    @Nullable
    public PushReaction getPistonPushReaction(BlockState state) {
        return state.getValue(FORMED) ? PushReaction.BLOCK : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!level.isClientSide && !old.is(this) && state.getValue(FORMED)) {
            level.scheduleTick(pos, this, 30);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ReactorConsoleBlockEntity be = state.getValue(FORMED) ? ReactorLookup.of(level, pos, state) : null;
        if (state.getValue(FORMED) && (be == null || !be.formed())) {
            level.setBlock(pos, defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    public boolean drive() {
        return drive;
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        ReactorConsoleBlockEntity be = ReactorLookup.of(level, pos, state);
        return be == null ? pos : be.getBlockPos();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        if (drive && !level.isClientSide) {
            ReactorConsoleBlockEntity be = ReactorLookup.of(level, pos, state);
            if (be != null) {
                be.signalChanged();
            }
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return drive ? DRIVE : super.getShape(state, level, pos, context);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchPickup.pickUp(state, context);
    }
}
