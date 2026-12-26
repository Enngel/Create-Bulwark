package com.en001.bulwark.content.module;

import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.registry.BulwarkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;

public class PatternProjectorBlock extends LampModuleBlock {
    public static final List<String> BUILT_IN = com.en001.bulwark.visual.StyleIds.BUILT_IN;

    public PatternProjectorBlock(Properties properties) {
        super(properties, ModuleType.PATTERN_PROJECTOR);
    }

    @Override
    public BlockEntityType<? extends BulwarkModuleBlockEntity> getBlockEntityType() {
        return BulwarkRegistry.PATTERN_PROJECTOR_BE.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof StyleCardItem && level.getBlockEntity(pos) instanceof PatternProjectorBlockEntity be) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer actor) {
                if (!FieldAccessService.mayEditModule(server, pos, actor)) {
                    return ItemInteractionResult.FAIL;
                }
                ItemStack old = be.swapCard(stack);
                stack.shrink(1);
                if (!old.isEmpty() && !player.getInventory().add(old)) {
                    player.drop(old, false);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return CardUse.fallback(stack.isEmpty());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PatternProjectorBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer actor && !be.card().isEmpty()) {
                if (!FieldAccessService.mayEditModule(server, pos, actor)) {
                    return InteractionResult.FAIL;
                }
                ItemStack old = be.swapCard(ItemStack.EMPTY);
                if (!player.getInventory().add(old)) {
                    player.drop(old, false);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            String label = CardUse.label(be.card().isEmpty(), be.cardStyle());
            player.displayClientMessage(Component.translatable("create_bulwark.projector.info", Component.translatable(label)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof PatternProjectorBlockEntity projector
                ? withCards(drops, projector.card()) : drops;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext ctx) {
        return super.onWrenched(state, ctx);
    }

    static final class CardUse {
        static ItemInteractionResult fallback(boolean emptyHand) {
            return emptyHand ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                    : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }

        static String label(boolean emptySlot, String cardStyle) {
            if (emptySlot) {
                return "create_bulwark.projector.no_card";
            }
            ResourceLocation id = cardStyle.isEmpty() ? null : ResourceLocation.tryParse(cardStyle);
            return id == null ? "item.create_bulwark.style_card.blank" : "style." + id.getNamespace() + "." + id.getPath();
        }
    }
}
