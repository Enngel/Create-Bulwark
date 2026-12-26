package com.en001.bulwark.field;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

public final class Fields {
    private Fields() {
    }

    public static List<FieldShell> in(ServerLevel level) {
        return BulwarkFieldEngine.INSTANCE.shells(level);
    }

    public static FieldShell at(ServerLevel level, BlockPos generator) {
        return BulwarkFieldEngine.INSTANCE.shell(level, generator);
    }
}
