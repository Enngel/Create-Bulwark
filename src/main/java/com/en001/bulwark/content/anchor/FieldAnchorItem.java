package com.en001.bulwark.content.anchor;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.content.generator.GeneratorPartBlock;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.registry.AnchorRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.Locale;

public class FieldAnchorItem extends BlockItem {
    public FieldAnchorItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        BlockPos pos = GeneratorPartBlock.resolve(level, ctx.getClickedPos());
        BulwarkGeneratorBlockEntity generator = pos == null ? null : FieldAnchorBlockEntity.feeder(level.getBlockEntity(pos));
        if (generator == null || player == null || player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer actor && FieldAccessService.mayEdit(generator, actor)) {
            if (!AnchorRules.mayDraw(PassageStore.owner(generator), actor.getUUID(), PassageStore.trusted(generator))) {
                actor.displayClientMessage(Component.translatable("create_bulwark.anchor.bind_denied").withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            stack.set(AnchorRegistry.LINK.get(), AnchorLink.to(level, generator));
            level.playSound(null, pos, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1.0f, 1.2f);
            actor.displayClientMessage(Component.translatable("create_bulwark.anchor.bound",
                    generator.getBlockState().getBlock().getName(), AnchorRules.seats(generator.bulwark$generatorClass(),
                            BulwarkConfig.get(AnchorConfig.SEATS)), BulwarkConfig.get(AnchorConfig.RANGE)).withStyle(ChatFormatting.AQUA), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || !stack.has(AnchorRegistry.LINK.get())) {
            return super.use(level, player, hand);
        }
        stack.remove(AnchorRegistry.LINK.get());
        player.displayClientMessage(Component.translatable("create_bulwark.anchor.unbound").withStyle(ChatFormatting.GRAY), true);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        AnchorLink link = stack.get(AnchorRegistry.LINK.get());
        tooltip.add(link == null ? Component.translatable("create_bulwark.anchor.item.unbound").withStyle(ChatFormatting.GRAY)
                : Component.translatable("create_bulwark.anchor.item.bound", link.where()).withStyle(ChatFormatting.AQUA));
        Double charge = stack.get(AnchorRegistry.CHARGE.get());
        if (charge != null) {
            tooltip.add(Component.translatable("create_bulwark.anchor.item.charge", String.format(com.en001.bulwark.client.ClientLang.locale(), "%,.0f", charge))
                    .withStyle(ChatFormatting.GOLD));
        }
        Float radius = stack.get(AnchorRegistry.RADIUS.get());
        if (radius != null) {
            tooltip.add(Component.translatable("create_bulwark.anchor.item.radius", number(radius)).withStyle(ChatFormatting.GRAY));
        }
    }

    public static String number(double v) {
        return v == Math.rint(v) ? Integer.toString((int) v) : String.format(Locale.ROOT, "%.1f", v);
    }
}
