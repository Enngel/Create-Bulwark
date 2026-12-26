package com.en001.bulwark.content.reactor;

import com.en001.bulwark.content.module.WrenchPickup;
import com.en001.bulwark.registry.ReactorRegistry;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ReactorCirculatorBlock extends HorizontalKineticBlock implements IBE<ReactorCirculatorBlockEntity> {
    private static final VoxelShaper OUTLINE = VoxelShaper.forHorizontal(Shapes.or(box(2, 4, 14, 14, 16, 16), box(3.5, 1, 1, 12.5, 15, 15),
            box(4, 4, 0, 12, 12, 1), box(0, 6, 6, 16, 10, 10)), Direction.NORTH);

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE.get(state.getValue(HORIZONTAL_FACING));
    }

    public ReactorCirculatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, ReactorMountBlock.outward(context));
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(HORIZONTAL_FACING).getClockWise().getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == getRotationAxis(state);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(be -> ReactorRules.comparator(be.fill())).orElse(0);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchPickup.pickUp(state, context);
    }

    @Override
    public Class<ReactorCirculatorBlockEntity> getBlockEntityClass() {
        return ReactorCirculatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReactorCirculatorBlockEntity> getBlockEntityType() {
        return ReactorRegistry.CIRCULATOR_BE.get();
    }
}
