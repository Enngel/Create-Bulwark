package com.en001.bulwark.content.module;

import com.en001.bulwark.registry.BulwarkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class ThreatRelayBlock extends LampModuleBlock {
    public ThreatRelayBlock(Properties properties) {
        super(properties, ModuleType.THREAT_RELAY);
    }

    @Override
    public BlockEntityType<? extends BulwarkModuleBlockEntity> getBlockEntityType() {
        return BulwarkRegistry.THREAT_RELAY_BE.get();
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BulwarkModuleBlockEntity be ? be.comparator() : 0;
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (l, p, s, be) -> {
            if (be instanceof ThreatRelayBlockEntity relay) {
                relay.serverTick();
            }
        };
    }
}
