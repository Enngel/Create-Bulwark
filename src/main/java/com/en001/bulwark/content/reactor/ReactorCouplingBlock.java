package com.en001.bulwark.content.reactor;

import com.en001.bulwark.content.module.BulwarkModuleBlockProvider;
import com.en001.bulwark.registry.ReactorRegistry;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;

public class ReactorCouplingBlock extends ReactorMountBlock implements IBE<ReactorCouplingBlockEntity>, BulwarkModuleBlockProvider {
    private static final VoxelShaper OUTLINE = VoxelShaper.forHorizontal(Shapes.or(box(2, 2, 14, 14, 14, 16), box(1, 1, 4, 15, 15, 12.5), box(4, 0.4, 0, 12, 12, 4)), Direction.NORTH);

    @Override
    protected VoxelShaper outline() {
        return OUTLINE;
    }

    public ReactorCouplingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        IBE.onRemove(state, level, pos, next);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(ReactorCouplingBlockEntity::loadSignal).orElse(0);
    }

    @Override
    public Class<ReactorCouplingBlockEntity> getBlockEntityClass() {
        return ReactorCouplingBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReactorCouplingBlockEntity> getBlockEntityType() {
        return ReactorRegistry.COUPLING_BE.get();
    }
}
