package com.en001.bulwark.content.analyzer;

import com.en001.bulwark.content.module.BulwarkModuleBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class FieldAnalyzerBlockEntity extends BulwarkModuleBlockEntity {
    public FieldAnalyzerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }
}
