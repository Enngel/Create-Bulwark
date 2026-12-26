package com.en001.bulwark.content.module;

import com.en001.bulwark.core.FieldAccessService;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.List;

public final class WrenchPickup {
    private WrenchPickup() {
    }

    public static InteractionResult pickUp(BlockState state, UseOnContext context) {
        Level world = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (!(world instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer actor)) {
            return InteractionResult.FAIL;
        }
        boolean allowed = state.getBlock() instanceof BulwarkModuleBlockProvider
                ? FieldAccessService.mayEditModule(level, pos, actor)
                : FieldAccessService.canBuild(actor, pos);
        if (!allowed) {
            return InteractionResult.FAIL;
        }
        BlockEvent.BreakEvent event = new BlockEvent.BreakEvent(world, pos, state, player);
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled() || level.getBlockState(pos) != state) {
            return InteractionResult.SUCCESS;
        }
        List<ItemStack> drops = actor.isCreative() ? List.of()
                : Block.getDrops(state, level, pos, world.getBlockEntity(pos), actor, new ItemStack(Items.NETHERITE_PICKAXE));
        if (level.getBlockState(pos) != state || !world.destroyBlock(pos, false)) {
            return InteractionResult.FAIL;
        }
        drops.forEach(stack -> actor.getInventory().placeItemBackInInventory(stack));
        state.spawnAfterBreak(level, pos, ItemStack.EMPTY, true);
        IWrenchable.playRemoveSound(world, pos);
        return InteractionResult.SUCCESS;
    }
}
