package com.en001.bulwark.field;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

public interface FieldEngine {
    List<FieldShell> shells(ServerLevel level);

    FieldShell shell(ServerLevel level, BlockPos generator);
}
