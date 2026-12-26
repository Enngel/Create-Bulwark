package com.en001.bulwark.content.module;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

public class SparePartsItem extends Item {
    public SparePartsItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        BlockEntity be = ctx.getLevel().getBlockEntity(ctx.getClickedPos());
        if (!(be instanceof BulwarkModule m) || !ModuleDamage.damageable(m.bulwark$type())) {
            return InteractionResult.PASS;
        }
        Player player = ctx.getPlayer();
        int d = m.bulwark$damage();
        if (d <= 0) {
            if (player != null && !ctx.getLevel().isClientSide) {
                player.displayClientMessage(Component.translatable("create_bulwark.spare_parts.intact").withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResult.FAIL;
        }
        if (!(ctx.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        m.bulwark$setDamage(d - 1);
        ModuleDamage.showCracks(level, ctx.getClickedPos(), d - 1);
        if (player == null || !player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
        }
        level.playSound(null, ctx.getClickedPos(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5f, 1.4f);
        com.en001.bulwark.core.FieldMetrics.inc("module:repaired");
        if (m.bulwark$core() != null && level.getBlockEntity(m.bulwark$core()) instanceof com.en001.bulwark.core.BulwarkCoreHolder h) {
            h.bulwark$assembly().forceSync();
        }
        if (player != null) {
            player.displayClientMessage(Component.translatable("create_bulwark.spare_parts.repaired", d - 1, ModuleDamage.MAX)
                    .withStyle(ChatFormatting.GREEN), true);
        }
        return InteractionResult.CONSUME;
    }
}
