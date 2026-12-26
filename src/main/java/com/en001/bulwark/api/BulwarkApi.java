package com.en001.bulwark.api;

import com.en001.bulwark.core.BulwarkCoreHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.neoforge.common.NeoForge;

public final class BulwarkApi {
    private BulwarkApi() {
    }

    public static ShieldAssemblyView view(ServerLevel level, BlockPos core) {
        return level.getBlockEntity(core) instanceof BulwarkCoreHolder h ? h.bulwark$assembly().view(level, core) : null;
    }

    public static <T extends Event> T post(T event) {
        try {
            NeoForge.EVENT_BUS.post(event);
        } catch (Throwable t) {
            com.en001.bulwark.field.ImpactHooks.warnOnce("api:" + event.getClass().getSimpleName(),
                    "A listener of " + event.getClass().getSimpleName() + " threw", t);
        }
        return event;
    }
}
