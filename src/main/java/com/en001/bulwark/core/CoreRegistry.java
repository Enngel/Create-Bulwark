package com.en001.bulwark.core;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class CoreRegistry {
    private static final Map<BlockEntity, Boolean> LIVE = Collections.synchronizedMap(new WeakHashMap<>());

    private CoreRegistry() {
    }

    public static void track(BlockEntity be) {
        LIVE.put(be, Boolean.TRUE);
    }

    public static List<BlockEntity> in(Level level) {
        List<BlockEntity> out = new ArrayList<>();
        synchronized (LIVE) {
            for (BlockEntity be : LIVE.keySet()) {
                if (be != null && !be.isRemoved() && be.getLevel() == level && be instanceof BulwarkCoreHolder) {
                    out.add(be);
                }
            }
        }
        return out;
    }
}
