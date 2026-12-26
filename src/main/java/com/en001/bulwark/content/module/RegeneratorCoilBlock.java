package com.en001.bulwark.content.module;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class RegeneratorCoilBlock extends BulwarkModuleBlock {
    public static final IntegerProperty HEAT = IntegerProperty.create("heat", 0, 4);

    public RegeneratorCoilBlock(Properties properties) {
        super(properties, ModuleType.REGENERATOR_COIL);
        registerDefaultState(defaultBlockState().setValue(HEAT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEAT);
    }

    @Override
    public BlockState restingState(BlockState state) {
        return super.restingState(state).setValue(HEAT, 0);
    }

    public static int light(BlockState state) {
        return switch (state.getValue(HEAT)) {
            case 1 -> 2;
            case 2 -> 4;
            case 3 -> 7;
            case 4 -> 10;
            default -> 0;
        };
    }
}
