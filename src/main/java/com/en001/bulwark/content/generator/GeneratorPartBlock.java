package com.en001.bulwark.content.generator;

import com.en001.bulwark.core.GeneratorClass;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

public class GeneratorPartBlock extends Block implements com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation {
    public static final DirectionProperty TO_MAIN = BlockStateProperties.FACING;
    public static final IntegerProperty WING = IntegerProperty.create("wing", 0, 4);
    private static final int MAX_STEPS = 8;

    public GeneratorPartBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TO_MAIN, Direction.DOWN).setValue(WING, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TO_MAIN, WING);
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        BlockPos main = mainOf(level, pos);
        return main == null ? pos : main;
    }

    public BlockState stateFor(GeneratorClass cls, int dx, int dy, int dz) {
        Direction step = GeneratorClass.Footprint.stepToMain(dx, dy, dz);
        return defaultBlockState().setValue(TO_MAIN, step == null ? Direction.DOWN : step)
                .setValue(WING, GeneratorPartGeometry.wingAt(cls, dx, dy, dz));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(TO_MAIN, rotation.rotate(state.getValue(TO_MAIN)))
                .setValue(WING, GeneratorPartGeometry.rotateWing(state.getValue(WING), rotation));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(TO_MAIN, mirror.mirror(state.getValue(TO_MAIN)))
                .setValue(WING, GeneratorPartGeometry.mirrorWing(state.getValue(WING), mirror));
    }

    @Nullable
    public static BlockPos mainOf(BlockGetter level, BlockPos pos) {
        BlockState state = loadedState(level, pos);
        if (state == null || !(state.getBlock() instanceof GeneratorPartBlock)) {
            return null;
        }
        BlockPos at = pos;
        BlockState here = state;
        for (int i = 0; i < MAX_STEPS; i++) {
            at = at.relative(here.getValue(TO_MAIN));
            here = loadedState(level, at);
            if (here == null) {
                return null;
            }
            if (here.getBlock() instanceof BulwarkGeneratorBlock gen) {
                return belongsTo(gen.generatorClass(), at, pos, state) ? at : null;
            }
            if (!(here.getBlock() instanceof GeneratorPartBlock)) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static BlockState loadedState(BlockGetter level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            var chunk = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            return chunk == null ? null : chunk.getBlockState(pos);
        }
        return level.getBlockState(pos);
    }

    @Nullable
    public static BlockPos resolve(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof GeneratorPartBlock ? mainOf(level, pos) : pos;
    }

    static boolean belongsTo(GeneratorClass cls, BlockPos main, BlockPos part, BlockState partState) {
        int dx = part.getX() - main.getX();
        int dy = part.getY() - main.getY();
        int dz = part.getZ() - main.getZ();
        return GeneratorPartGeometry.containsPart(cls, dx, dy, dz)
                && GeneratorPartGeometry.pointsToMain(dx, dy, dz, partState.getValue(TO_MAIN));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(WING) > 0 ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        BlockPos main = mainOf(level, pos);
        return main != null ? level.getBlockState(main).getBlock().getCloneItemStack(level, main, level.getBlockState(main)) : ItemStack.EMPTY;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos main = mainOf(level, pos);
        return main == null ? InteractionResult.PASS : level.getBlockState(main).useWithoutItem(level, player, hit.withPosition(main));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        BlockPos main = mainOf(level, pos);
        return main == null ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                : level.getBlockState(main).useItemOn(stack, level, player, hand, hit.withPosition(main));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos main = mainOf(level, pos);
        if (main != null && !level.isClientSide) {
            BlockState mainState = level.getBlockState(main);
            if (!player.isCreative() && mainState.canHarvestBlock(level, main, player)) {
                BlockEntity be = level.getBlockEntity(main);
                Block.dropResources(mainState, level, main, be, player, player.getMainHandItem());
            }
            level.destroyBlock(main, false, player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !newState.is(this)) {
            BlockPos at = pos;
            BlockState here = state;
            for (int i = 0; i < MAX_STEPS; i++) {
                at = at.relative(here.getValue(TO_MAIN));
                here = level.getBlockState(at);
                if (here.getBlock() instanceof BulwarkGeneratorBlock gen) {
                    if (belongsTo(gen.generatorClass(), at, pos, state)) {
                        if (movedByPiston) {
                            level.scheduleTick(at, gen, 1);
                        } else {
                            level.destroyBlock(at, true);
                        }
                    }
                    break;
                }
                if (!(here.getBlock() instanceof GeneratorPartBlock)) {
                    break;
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    public static int outsideSignal(Level level, BlockPos main, GeneratorClass cls) {
        int best = 0;
        for (var face : GeneratorPartGeometry.signalFaces(cls)) {
            BlockPos outside = main.offset(face.outside());
            if (!level.isLoaded(outside)) {
                continue;
            }
            best = Math.max(best, level.getSignal(outside, face.outward()));
            if (best >= 15) {
                return 15;
            }
        }
        return best;
    }

    static void removeParts(Level level, BlockPos main, GeneratorClass cls, BlockState newState) {
        GeneratorClass incoming = newState.getBlock() instanceof BulwarkGeneratorBlock gen ? gen.generatorClass() : null;
        for (BlockPos off : cls.footprint().parts()) {
            BlockPos p = main.offset(off);
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof GeneratorPartBlock part && belongsTo(cls, main, p, s)) {
                int x = off.getX(), y = off.getY(), z = off.getZ();
                BlockState next = GeneratorPartGeometry.containsPart(incoming, x, y, z)
                        ? part.stateFor(incoming, x, y, z) : Blocks.AIR.defaultBlockState();
                if (next != s) {
                    level.setBlock(p, next, Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
    }
}
