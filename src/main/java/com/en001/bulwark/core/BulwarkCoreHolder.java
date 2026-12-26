package com.en001.bulwark.core;

import net.minecraft.server.level.ServerLevel;

public interface BulwarkCoreHolder {
    CoreAssembly bulwark$assembly();

    void bulwark$deactivate(ServerLevel level);

    boolean bulwark$isActive();
}
