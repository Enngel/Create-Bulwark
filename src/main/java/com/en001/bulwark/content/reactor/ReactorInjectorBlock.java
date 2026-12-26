package com.en001.bulwark.content.reactor;

import com.en001.bulwark.registry.ReactorRegistry;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;

public class ReactorInjectorBlock extends ReactorMountBlock implements IBE<ReactorInjectorBlockEntity> {
    private static final VoxelShaper OUTLINE = VoxelShaper.forHorizontal(Shapes.or(box(2, 0, 14, 14, 12, 16), box(2, 1, 0, 14, 11, 14), box(4, 9, 5.5, 12, 16, 14)), Direction.NORTH);

    @Override
    protected VoxelShaper outline() {
        return OUTLINE;
    }

    public ReactorInjectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (ReactorFuels.grade(stack) == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return onBlockEntityUseItemOn(level, pos, be -> be.insertByHand(player, stack));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return onBlockEntityUse(level, pos, be -> be.takeByHand(player));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (moved) {
            super.onRemove(state, level, pos, next, true);
        } else {
            IBE.onRemove(state, level, pos, next);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(be -> ReactorRules.comparator(be.fuelShare())).orElse(0);
    }

    @Override
    public Class<ReactorInjectorBlockEntity> getBlockEntityClass() {
        return ReactorInjectorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReactorInjectorBlockEntity> getBlockEntityType() {
        return ReactorRegistry.INJECTOR_BE.get();
    }
}
