package com.en001.bulwark.content.energy;

import com.en001.bulwark.registry.EnergyRegistry;
import com.en001.bulwark.content.module.BulwarkModuleBlockProvider;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntityType;

public class FieldEnergyPortBlock extends Block implements IBE<FieldEnergyPortBlockEntity>, IWrenchable, BulwarkModuleBlockProvider {
    public FieldEnergyPortBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Class<FieldEnergyPortBlockEntity> getBlockEntityClass() {
        return FieldEnergyPortBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FieldEnergyPortBlockEntity> getBlockEntityType() {
        return EnergyRegistry.ENERGY_PORT_BE.get();
    }

    @Override
    public net.minecraft.world.InteractionResult onSneakWrenched(net.minecraft.world.level.block.state.BlockState state,
                                                                 net.minecraft.world.item.context.UseOnContext context) {
        return com.en001.bulwark.content.module.WrenchPickup.pickUp(state, context);
    }

    @Override
    protected int getLightBlock(BlockState state, net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        return level.getMaxLightLevel();
    }
}
