package com.en001.bulwark.content.module;

import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.registry.BulwarkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class FrequencyModulatorBlock extends LampModuleBlock {
    public FrequencyModulatorBlock(Properties properties) {
        super(properties, ModuleType.FREQUENCY_MODULATOR);
    }

    @Override
    public BlockEntityType<? extends BulwarkModuleBlockEntity> getBlockEntityType() {
        return BulwarkRegistry.FREQUENCY_MODULATOR_BE.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof FrequencyModulatorBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.isEmpty() && !player.isShiftKeyDown()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof BulwarkModuleBlockProvider) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server) {
            if (!(player instanceof ServerPlayer actor) || !FieldAccessService.mayEditModule(server, pos, actor)) {
                return ItemInteractionResult.FAIL;
            }
            if (stack.isEmpty()) {
                be.setSlot(true, ItemStack.EMPTY);
                be.setSlot(false, ItemStack.EMPTY);
            } else {
                be.setSlot(hit.getLocation().y - pos.getY() >= 0.5, stack);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
