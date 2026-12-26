package com.en001.bulwark.content.module;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class IntegrityMatrixBlock extends LampModuleBlock {
    public static final int MAX_BARS = 5;
    public static final IntegerProperty BARS = IntegerProperty.create("bars", 0, MAX_BARS);

    public IntegrityMatrixBlock(Properties properties) {
        super(properties, ModuleType.INTEGRITY_MATRIX);
        registerDefaultState(defaultBlockState().setValue(BARS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BARS);
    }

    @Override
    public BlockState restingState(BlockState state) {
        return super.restingState(state).setValue(BARS, 0);
    }
}
