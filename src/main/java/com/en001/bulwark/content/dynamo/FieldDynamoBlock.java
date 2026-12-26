package com.en001.bulwark.content.dynamo;

import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.content.module.BulwarkModuleBlockProvider;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class FieldDynamoBlock extends RotatedPillarKineticBlock implements IBE<FieldDynamoBlockEntity>, BulwarkModuleBlockProvider {
    public FieldDynamoBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    public Class<FieldDynamoBlockEntity> getBlockEntityClass() {
        return FieldDynamoBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends FieldDynamoBlockEntity> getBlockEntityType() {
        return BulwarkRegistry.DYNAMO_BE.get();
    }

    @Override
    public net.minecraft.world.InteractionResult onSneakWrenched(net.minecraft.world.level.block.state.BlockState state,
                                                                 net.minecraft.world.item.context.UseOnContext context) {
        return com.en001.bulwark.content.module.WrenchPickup.pickUp(state, context);
    }
}
