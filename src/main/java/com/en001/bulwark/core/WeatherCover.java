package com.en001.bulwark.core;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.function.BiPredicate;

public final class WeatherCover {
    public static volatile BiPredicate<Level, BlockPos> client = (l, p) -> false;

    private WeatherCover() {
    }

    public static boolean covered(Level level, BlockPos pos) {
        if (level instanceof ServerLevel sl) {
            return com.en001.bulwark.field.FieldExtras.covered(sl, pos);
        }
        return level != null && level.isClientSide() && client.test(level, pos);
    }
}
