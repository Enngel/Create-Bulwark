package com.en001.bulwark.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public interface ShieldAssemblyView {
    ServerLevel level();

    BlockPos corePos();

    String state();

    boolean linked();

    double integrity();

    double maxIntegrity();

    double pulse();

    double pulseCapacity();

    double temperature();

    double feStored();

    double feCapacity();

    double drawPerTick();

    double intakePerTick();

    String shapeType();

    double runningPower();
}
