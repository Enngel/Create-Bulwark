package com.en001.bulwark.content.energy;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.core.CoreAssembly;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Locale;

public class EmergencyCellItem extends Item {
    public EmergencyCellItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = com.en001.bulwark.content.generator.GeneratorPartBlock.resolve(level, ctx.getClickedPos());
        BlockEntity be = pos == null ? null : level.getBlockEntity(pos);
        if (!(be instanceof BulwarkCoreHolder) && !(be instanceof BulwarkModule)
                || be instanceof com.en001.bulwark.content.anchor.FieldAnchorBlockEntity) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        Player player = ctx.getPlayer();
        CoreAssembly a = be instanceof BulwarkCoreHolder h ? h.bulwark$assembly()
                : ((BulwarkModule) be).bulwark$core() == null ? null : CoreAssembly.of(server, ((BulwarkModule) be).bulwark$core());
        if (a == null || !a.linked()) {
            tell(player, Component.translatable("create_bulwark.emergency_cell.no_field").withStyle(ChatFormatting.GOLD));
            return InteractionResult.FAIL;
        }
        double got = a.fcCapacity() > 0 && a.fcStored() >= a.fcCapacity() * 0.95 ? 0.0
                : a.injectPulse(BulwarkConfig.get(BulwarkConfig.EMERGENCY_CELL_FC));
        if (got < 1) {
            tell(player, Component.translatable("create_bulwark.emergency_cell.full").withStyle(ChatFormatting.GOLD));
            return InteractionResult.FAIL;
        }
        if (player == null || !player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
            net.minecraft.world.item.ItemStack spent = new net.minecraft.world.item.ItemStack(
                    com.en001.bulwark.registry.BulwarkRegistry.SPENT_EMERGENCY_CELL.get());
            if (player != null) {
                player.getInventory().placeItemBackInInventory(spent);
            } else {
                net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY() + 1, pos.getZ(), spent);
            }
        }
        com.en001.bulwark.core.FieldMetrics.inc("emergency-cell:used");
        server.playSound(null, pos, com.en001.bulwark.registry.BulwarkSounds.EMERGENCY_DISCHARGE.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 24, 0.35, 0.35, 0.35, 0.15);
        tell(player, Component.translatable("create_bulwark.emergency_cell.used", String.format(Locale.ROOT, "%,.0f", got))
                .withStyle(ChatFormatting.AQUA));
        return InteractionResult.CONSUME;
    }

    private static void tell(Player player, Component c) {
        if (player != null) {
            player.displayClientMessage(c, true);
        }
    }
}
