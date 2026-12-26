package com.en001.bulwark.content.anchor;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlock;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.content.module.WrenchPickup;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.registry.AnchorRegistry;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import com.en001.bulwark.registry.BulwarkSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FieldAnchorBlock extends BulwarkGeneratorBlock implements IWrenchable {
    private static final MapCodec<FieldAnchorBlock> CODEC = simpleCodec(FieldAnchorBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 6, 16, 4, 10), Block.box(6, 0, 0, 10, 4, 16), Block.box(2, 4, 3, 14, 14, 13));

    public FieldAnchorBlock(Properties properties) {
        super(properties, GeneratorClass.ANCHOR);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FieldAnchorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, AnchorRegistry.FIELD_ANCHOR_BE.get(), BulwarkGeneratorBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player p) {
            PassageStore.claimOwner(level.getBlockEntity(pos), p.getUUID());
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !newState.is(this) && !level.isClientSide && level.getBlockEntity(pos) instanceof FieldAnchorBlockEntity be) {
            be.spill();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!FieldAnchorBlockEntity.isCell(stack) || !(level.getBlockEntity(pos) instanceof FieldAnchorBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        int used = stack.getCount() - be.cells().insertItem(FieldAnchorBlockEntity.CELL_SLOT, stack.copy(), false).getCount();
        if (used > 0) {
            stack.consume(used, player);
            level.playSound(null, pos, BulwarkSounds.EMERGENCY_CELL_IN.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.isSecondaryUseActive()) {
            if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof FieldAnchorBlockEntity be
                    && FieldAnchorBlockEntity.mayUse(server, pos, player)) {
                ItemStack out = be.takeOut();
                if (!out.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(out);
                    level.playSound(null, pos, BulwarkSounds.EMERGENCY_CELL_OUT.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level.isClientSide) {
            com.en001.bulwark.client.screen.ClientScreens.openAnchor(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        if (context.getLevel() instanceof ServerLevel server && context.getPlayer() != null
                && !FieldAnchorBlockEntity.mayUse(server, context.getClickedPos(), context.getPlayer())) {
            return InteractionResult.FAIL;
        }
        return WrenchPickup.pickUp(state, context);
    }
}
