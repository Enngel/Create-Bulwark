package com.en001.bulwark.content.module;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class FlywheelCapacitorBlock extends BulwarkModuleBlock {
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 4);
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty REVERSED =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("reversed");

    public FlywheelCapacitorBlock(Properties properties) {
        super(properties, ModuleType.FLYWHEEL_CAPACITOR);
        registerDefaultState(defaultBlockState().setValue(CHARGE, 0).setValue(REVERSED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CHARGE, REVERSED);
    }

    @Override
    public net.minecraft.world.InteractionResult onWrenched(BlockState state, net.minecraft.world.item.context.UseOnContext context) {
        net.minecraft.world.level.Level level = context.getLevel();
        if (!level.isClientSide) {
            level.setBlock(context.getClickedPos(), state.cycle(REVERSED), Block.UPDATE_ALL);
            com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level, context.getClickedPos());
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }
}
