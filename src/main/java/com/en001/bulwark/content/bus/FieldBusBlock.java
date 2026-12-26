package com.en001.bulwark.content.bus;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlock;
import com.en001.bulwark.content.generator.GeneratorPartBlock;
import com.en001.bulwark.registry.BulwarkTags;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FieldBusBlock extends Block implements IWrenchable {
    private static final VoxelShape CENTER = Block.box(5, 5, 5, 11, 11, 11);
    private static final VoxelShape[] ARMS = {
            Block.box(5, 0, 5, 11, 5, 11),
            Block.box(5, 11, 5, 11, 16, 11),
            Block.box(5, 5, 0, 11, 11, 5),
            Block.box(5, 5, 11, 11, 11, 16),
            Block.box(0, 5, 5, 5, 11, 11),
            Block.box(11, 5, 5, 16, 11, 11)
    };
    private static final VoxelShape[] SHAPES = new VoxelShape[64];

    static {
        for (int mask = 0; mask < 64; mask++) {
            VoxelShape s = CENTER;
            for (int i = 0; i < 6; i++) {
                if ((mask & (1 << i)) != 0) {
                    s = Shapes.or(s, ARMS[i]);
                }
            }
            SHAPES[mask] = s;
        }
    }

    public FieldBusBlock(Properties properties) {
        super(properties);
        BlockState s = stateDefinition.any();
        for (BooleanProperty p : PipeBlock.PROPERTY_BY_DIRECTION.values()) {
            s = s.setValue(p, false);
        }
        registerDefaultState(s);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PipeBlock.NORTH, PipeBlock.EAST, PipeBlock.SOUTH, PipeBlock.WEST, PipeBlock.UP, PipeBlock.DOWN);
    }

    public static boolean connectsTo(BlockState state) {
        Block b = state.getBlock();
        return b instanceof FieldBusBlock || b instanceof BulwarkGeneratorBlock g && g.generatorClass().joinsBus() || b instanceof GeneratorPartBlock || state.is(BulwarkTags.FIELD_BUS_CONNECTABLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return getStateForPlacementAt(ctx.getLevel(), ctx.getClickedPos());
    }

    public BlockState getStateForPlacementAt(BlockGetter level, BlockPos pos) {
        BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) {
            s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), connectsTo(level.getBlockState(pos.relative(d))));
        }
        return s;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), connectsTo(neighbor));
    }

    @Override
    protected void neighborChanged(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, Block neighborBlock,
                                   BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level instanceof ServerLevel) {
            com.en001.bulwark.core.FieldEnergy.onBusChanged(level, pos, neighborPos);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        int mask = 0;
        for (Direction d : Direction.values()) {
            if (state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) {
                mask |= 1 << d.get3DDataValue();
            }
        }
        return SHAPES[mask];
    }

    @Override
    public net.minecraft.world.InteractionResult onSneakWrenched(net.minecraft.world.level.block.state.BlockState state,
                                                                 net.minecraft.world.item.context.UseOnContext context) {
        return com.en001.bulwark.content.module.WrenchPickup.pickUp(state, context);
    }
}
