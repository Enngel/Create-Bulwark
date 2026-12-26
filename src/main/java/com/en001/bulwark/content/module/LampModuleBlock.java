package com.en001.bulwark.content.module;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class LampModuleBlock extends BulwarkModuleBlock {
    public static final EnumProperty<LampStatus> STATUS = EnumProperty.create("status", LampStatus.class);

    public LampModuleBlock(Properties properties, ModuleType type) {
        super(properties, type);
        registerDefaultState(defaultBlockState().setValue(STATUS, LampStatus.OFF));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STATUS);
    }

    @Override
    public BlockState restingState(BlockState state) {
        return super.restingState(state).setValue(STATUS, LampStatus.OFF);
    }
}
