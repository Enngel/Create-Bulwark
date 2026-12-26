package com.en001.bulwark.registry;

import com.en001.bulwark.field.PassageHooks;
import com.en001.bulwark.core.PassageStore;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

public final class PassageRegistry {
    private PassageRegistry() {
    }

    public static void register(IEventBus modBus) {
        PassageStore.register(modBus);
        NeoForge.EVENT_BUS.addListener(PassageHooks::onServerTick);
        NeoForge.EVENT_BUS.addListener(PassageHooks::onLevelTick);
        NeoForge.EVENT_BUS.addListener(PassageHooks::onServerStopped);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.FieldExtras::onLevelTick);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.FieldExtras::onTeleport);
        NeoForge.EVENT_BUS.addListener(com.en001.bulwark.field.FieldExtras::onSpawnCheck);
    }
}
