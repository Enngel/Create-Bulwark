package com.en001.bulwark.content.module;

import com.en001.bulwark.registry.SectorRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class SectorDistributorBlock extends LampModuleBlock {
    public SectorDistributorBlock(Properties properties) {
        super(properties, ModuleType.SECTOR_DISTRIBUTOR);
    }

    @Override
    public BlockEntityType<? extends BulwarkModuleBlockEntity> getBlockEntityType() {
        return SectorRegistry.SECTOR_DISTRIBUTOR_BE.get();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            com.en001.bulwark.client.screen.ClientScreens.openDistributor(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, neighbor, from, moving);
        if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof SectorDistributorBlockEntity be) {
            be.redstone(sl);
        }
    }
}
