package com.en001.bulwark.content.generator;

import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.registry.GeneratorRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BulwarkGeneratorBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private final GeneratorClass generatorClass;
    private final MapCodec<BulwarkGeneratorBlock> codec;

    public BulwarkGeneratorBlock(Properties properties, GeneratorClass generatorClass) {
        super(properties);
        this.generatorClass = generatorClass;
        this.codec = simpleCodec(p -> new BulwarkGeneratorBlock(p, generatorClass));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    public GeneratorClass generatorClass() {
        return generatorClass;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!roomFor(ctx)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    private boolean roomFor(BlockPlaceContext ctx) {
        GeneratorClass.Footprint f = generatorClass.footprint();
        if (f.single()) {
            return true;
        }
        Level level = ctx.getLevel();
        BlockPos main = ctx.getClickedPos();
        if (!accessible(ctx, main)) {
            return false;
        }
        for (BlockPos off : f.parts()) {
            BlockPos p = main.offset(off);
            if (!accessible(ctx, p)) {
                return false;
            }
            BlockState there = level.getBlockState(p);
            if (!there.canBeReplaced() || !BlockPlaceContext.at(ctx, p, ctx.getClickedFace()).replacingClickedOnBlock()
                    || !level.isUnobstructed(null, Shapes.block().move(p.getX(), p.getY(), p.getZ()))) {
                return false;
            }
        }
        return true;
    }

    private static boolean accessible(BlockPlaceContext ctx, BlockPos pos) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        return level.isLoaded(pos) && level.getWorldBorder().isWithinBounds(pos)
                && (player == null || level.mayInteract(player, pos));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        GeneratorClass.Footprint f = generatorClass.footprint();
        if (level.isClientSide || f.single() || oldState.is(this)) {
            return;
        }
        GeneratorPartBlock partBlock = GeneratorRegistry.PART.get();
        for (BlockPos off : f.parts()) {
            BlockPos p = pos.offset(off);
            BlockState there = level.getBlockState(p);
            BlockState want = partBlock.stateFor(generatorClass, off.getX(), off.getY(), off.getZ());
            if (there.equals(want)) {
                continue;
            }
            if (there.canBeReplaced()) {
                level.setBlock(p, want, Block.UPDATE_ALL);
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        boolean gone = !newState.is(this);
        if (gone && !movedByPiston && !level.isClientSide && level.getBlockEntity(pos) instanceof BulwarkGeneratorBlockEntity be) {
            ItemStack left = be.fuelSlot().getStackInSlot(0);
            if (!left.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), left.copy());
                be.fuelSlot().setStackInSlot(0, ItemStack.EMPTY);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (gone && !level.isClientSide && !generatorClass.footprint().single()) {
            GeneratorPartBlock.removeParts(level, pos, generatorClass, newState);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        for (BlockPos off : generatorClass.footprint().parts()) {
            BlockPos p = pos.offset(off);
            if (!level.isLoaded(p)) {
                continue;
            }
            BlockState part = level.getBlockState(p);
            if (!(part.getBlock() instanceof GeneratorPartBlock && GeneratorPartBlock.belongsTo(generatorClass, pos, p, part))) {
                level.destroyBlock(pos, true);
                return;
            }
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (GeneratorFuel.burnTicks(stack) <= 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level.getBlockEntity(pos) instanceof BulwarkGeneratorBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        ItemStack rest = be.fuelSlot().insertItem(0, stack.copy(), false);
        int used = stack.getCount() - rest.getCount();
        if (used <= 0) {
            return ItemInteractionResult.CONSUME;
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(used);
        }
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7f, 0.8f);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            com.en001.bulwark.client.screen.ClientScreens.openGenerator(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return GeneratorShapes.of(generatorClass, state.getValue(FACING));
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof BulwarkGeneratorBlockEntity be && be.bulwark$isActive()) {
            double f = be.bulwark$assembly().integrityFraction();
            return f > 0 ? Math.max(1, (int) Math.round(f * 15)) : 0;
        }
        return 0;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BulwarkGeneratorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return createTickerHelper(type, GeneratorRegistry.GENERATOR_BE.get(), BulwarkGeneratorBlockEntity::serverTick);
    }
}
