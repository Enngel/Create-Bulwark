package com.en001.bulwark.content.shape;

import com.en001.bulwark.content.module.BulwarkModuleBlock;
import com.en001.bulwark.content.module.BulwarkModuleBlockEntity;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.registry.ShapeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

public class ShapeLensBlock extends BulwarkModuleBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    public ShapeLensBlock(Properties properties) {
        super(properties, ModuleType.SHAPE_LENS);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getNearestLookingDirection());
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
    public BlockEntityType<? extends BulwarkModuleBlockEntity> getBlockEntityType() {
        return ShapeRegistry.SHAPE_LENS_BE.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof PerkCardItem && level.getBlockEntity(pos) instanceof ShapeLensBlockEntity be) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer owner) {
                if (!FieldAccessService.mayEditModule(server, pos, owner)) {
                    return ItemInteractionResult.FAIL;
                }
                String perk = PerkCardItem.perkId(stack);
                if (perk.isEmpty()) {
                    player.displayClientMessage(Component.translatable("create_bulwark.shape.lens_blank_perk"), true);
                    return ItemInteractionResult.FAIL;
                }
                ItemStack old = be.swapPerkCard(stack);
                stack.shrink(1);
                giveBack(player, old);
                player.displayClientMessage(Component.translatable("create_bulwark.shape.lens_perk_set",
                        PerkCardItem.perkName(perk)), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.getItem() instanceof ShapeCardItem && level.getBlockEntity(pos) instanceof ShapeLensBlockEntity be) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer actor) {
                if (!FieldAccessService.mayEditModule(server, pos, actor)) {
                    return ItemInteractionResult.FAIL;
                }
                ItemStack old = be.swapCard(stack);
                stack.shrink(1);
                giveBack(player, old);
                announce(player, be.typeId());
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, net.minecraft.world.item.context.UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level instanceof ServerLevel server && (!(context.getPlayer() instanceof ServerPlayer actor)
                || !FieldAccessService.mayEditModule(server, pos, actor))) {
            return InteractionResult.FAIL;
        }
        InteractionResult r = super.onWrenched(state, context);
        if (level instanceof ServerLevel server && level.getBlockState(pos).getBlock() == this) {
            if (level.getBlockEntity(pos) instanceof BulwarkModuleBlockEntity m && m.bulwark$core() != null
                    && FieldAccessService.loaded(server, m.bulwark$core()) instanceof com.en001.bulwark.core.BulwarkCoreHolder h) {
                h.bulwark$assembly().forceRescan();
            }
            if (context.getPlayer() != null) {
                Direction aim = level.getBlockState(pos).getValue(FACING);
                context.getPlayer().displayClientMessage(Component.translatable("create_bulwark.shape.lens_aim",
                        Component.translatable("create_bulwark.direction." + aim.getSerializedName())), true);
            }
        }
        return r;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ShapeLensBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer actor) {
            if (player.isShiftKeyDown() && (!be.perkCard().isEmpty() || !be.card().isEmpty())
                    && !FieldAccessService.mayEditModule(server, pos, actor)) {
                return InteractionResult.FAIL;
            }
            if (player.isShiftKeyDown() && !be.perkCard().isEmpty()) {
                giveBack(player, be.swapPerkCard(ItemStack.EMPTY));
                player.displayClientMessage(Component.translatable("create_bulwark.shape.lens_perk_removed"), true);
            } else if (player.isShiftKeyDown() && !be.card().isEmpty()) {
                giveBack(player, be.swapCard(ItemStack.EMPTY));
                announce(player, be.typeId());
            } else {
                String t = be.typeId();
                player.displayClientMessage(Component.translatable("create_bulwark.shape.lens_info",
                        t == null || t.isEmpty() ? Component.translatable("create_bulwark.shape.lens_no_card") : ShapeText.name(t)), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof ShapeLensBlockEntity lens) {
            return withCards(drops, lens.card(), lens.perkCard());
        }
        return drops;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level.getBlockEntity(pos) instanceof ShapeLensBlockEntity lens) {
            lens.updateFieldPerk("");
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    private static void giveBack(Player player, ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static void announce(Player player, String typeId) {
        player.level().playSound(null, player.blockPosition(), com.en001.bulwark.registry.BulwarkSounds.LENS_CLICK.get(),
                net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.0f);
        player.displayClientMessage(typeId == null || typeId.isEmpty()
                ? Component.translatable("create_bulwark.shape.lens_cleared")
                : Component.translatable("create_bulwark.shape.lens_set", ShapeText.name(typeId)), true);
    }
}
