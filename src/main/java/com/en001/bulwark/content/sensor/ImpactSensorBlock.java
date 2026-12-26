package com.en001.bulwark.content.sensor;

import com.en001.bulwark.content.module.BulwarkModuleBlock;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.registry.SensorRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Locale;

public class ImpactSensorBlock extends BulwarkModuleBlock {
    public enum Mode implements StringRepresentable {
        PULSE(10), ALARM(100), DIRECTIONAL(10);

        private final int hold;

        Mode(int hold) {
            this.hold = hold;
        }

        public int holdTicks() {
            return hold;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
    public static final IntegerProperty POWER = BlockStateProperties.POWER;

    public ImpactSensorBlock(Properties properties) {
        super(properties, ModuleType.IMPACT_SENSOR);
        registerDefaultState(defaultBlockState().setValue(MODE, Mode.PULSE).setValue(POWER, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MODE, POWER);
    }

    @Override
    public BlockEntityType<ImpactSensorBlockEntity> getBlockEntityType() {
        return SensorRegistry.IMPACT_SENSOR_BE.get();
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        int power = state.getValue(POWER);
        return power > 0 && state.getValue(MODE) == Mode.DIRECTIONAL && level.getBlockEntity(pos) instanceof ImpactSensorBlockEntity be
                ? be.face(dir.getOpposite()) : power;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction dir) {
        return getSignal(state, level, pos, dir);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(POWER);
    }

    void output(ServerLevel level, BlockPos pos, BlockState state, int[] before, int[] after) {
        int power = java.util.Arrays.stream(after).max().orElse(0);
        if (power != state.getValue(POWER)) {
            level.setBlock(pos, state.setValue(POWER, power), Block.UPDATE_ALL);
        } else {
            level.updateNeighborsAt(pos, this);
        }
        for (Direction d : Direction.values()) {
            if (before[d.ordinal()] != after[d.ordinal()]) {
                level.updateNeighborsAt(pos.relative(d), this);
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof ImpactSensorBlockEntity be) {
            be.window(level);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (!state.is(next.getBlock()) && state.getValue(POWER) > 0) {
            for (Direction d : Direction.values()) {
                level.updateNeighborsAt(pos.relative(d), this);
            }
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            if (!(player instanceof ServerPlayer actor) || !FieldAccessService.mayEditModule(server, pos, actor)) {
                return InteractionResult.FAIL;
            }
            cycle(server, pos, state, actor);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    void cycle(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        if (level.getBlockEntity(pos) instanceof ImpactSensorBlockEntity be) {
            be.silence(level);
        }
        Mode[] all = Mode.values();
        Mode next = all[(state.getValue(MODE).ordinal() + (player.isShiftKeyDown() ? all.length - 1 : 1)) % all.length];
        level.setBlock(pos, level.getBlockState(pos).setValue(MODE, next), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.6f, 1.2f);
        player.displayClientMessage(Component.translatable("create_bulwark.sensor.mode",
                Component.translatable("create_bulwark.sensor.mode." + next.getSerializedName())), true);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, net.minecraft.world.item.context.UseOnContext context) {
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player) {
            if (!FieldAccessService.mayEditModule(level, context.getClickedPos(), player)) {
                return InteractionResult.FAIL;
            }
            if (level.getBlockEntity(context.getClickedPos()) instanceof ImpactSensorBlockEntity be) {
                Direction side = be.watch(context.getClickedFace());
                com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level, context.getClickedPos());
                player.displayClientMessage(side == null ? Component.translatable("create_bulwark.sensor.watches_all")
                        : Component.translatable("create_bulwark.sensor.watches", Component.translatable("create_bulwark.direction." + side.getSerializedName())), true);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public <S extends net.minecraft.world.level.block.entity.BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<S> getTicker(
            Level level, BlockState state, BlockEntityType<S> type) {
        return new com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker<>();
    }

    @Override
    protected boolean blocksLightAsFullCube() {
        return false;
    }
}
