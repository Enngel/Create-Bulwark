package com.en001.bulwark.content.module;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public final class ModuleLinks {
    private static final int CHECK_TICKS = 10;
    private static final Set<BlockEntity> WATCHED = Collections.newSetFromMap(new IdentityHashMap<>());

    private ModuleLinks() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(ServerTickEvent.Post.class, e -> {
            if (e.getServer().getTickCount() % CHECK_TICKS == 0) {
                check();
            }
        });
        bus.addListener(ServerStoppedEvent.class, e -> WATCHED.clear());
    }

    public static <T extends BlockEntity & BulwarkModule> void loaded(T be) {
        if (be.getLevel() instanceof ServerLevel sl) {
            be.bulwark$link().loaded(sl.getGameTime());
            WATCHED.add(be);
        }
    }

    static void claimed(BulwarkModule module, boolean changed) {
        if (module instanceof BlockEntity be && be.getLevel() instanceof ServerLevel) {
            WATCHED.add(be);
            if (changed) {
                tell(be);
            }
        }
    }

    private static void check() {
        List<BlockEntity> lapsed = new ArrayList<>();
        WATCHED.removeIf(be -> {
            if (be.isRemoved() || !(be.getLevel() instanceof ServerLevel sl)) {
                return true;
            }
            boolean cut = ((BulwarkModule) be).bulwark$link().lapse(sl.getGameTime());
            if (cut) {
                lapsed.add(be);
            }
            return cut;
        });
        lapsed.forEach(ModuleLinks::tell);
    }

    private static void tell(BlockEntity be) {
        be.setChanged();
        if (be.getLevel() instanceof ServerLevel sl) {
            sl.getChunkSource().blockChanged(be.getBlockPos());
        }
    }
}
