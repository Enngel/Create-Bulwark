package com.en001.bulwark.content.energy;

import com.en001.bulwark.content.module.BulwarkModuleBlockProvider;
import com.en001.bulwark.content.module.WrenchPickup;
import com.en001.bulwark.registry.EnergyRegistry;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class WardPlateBlock extends Block implements IBE<WardPlateBlockEntity>, IWrenchable, BulwarkModuleBlockProvider {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    private static final VoxelShape[] SHAPES = new VoxelShape[6];

    static {
        for (Direction d : Direction.values()) {
            double x0 = 0, y0 = 0, z0 = 0, x1 = 16, y1 = 16, z1 = 16;
            switch (d) {
                case NORTH -> { z0 = 11; z1 = 16; }
                case SOUTH -> { z0 = 0; z1 = 5; }
                case WEST -> { x0 = 11; x1 = 16; }
                case EAST -> { x0 = 0; x1 = 5; }
                case UP -> { y0 = 0; y1 = 5; }
                default -> { y0 = 11; y1 = 16; }
            }
            SHAPES[d.ordinal()] = box(x0, y0, z0, x1, y1, z1);
        }
    }

    public WardPlateBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).ordinal()];
    }

    @Override
    public Class<WardPlateBlockEntity> getBlockEntityClass() {
        return WardPlateBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends WardPlateBlockEntity> getBlockEntityType() {
        return EnergyRegistry.WARD_PLATE_BE.get();
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        return WrenchPickup.pickUp(state, context);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(WardPlateBlockEntity::comparator).orElse(0);
    }
}
