package com.en001.bulwark.client;

import com.en001.bulwark.network.FieldInfoPayloads;
import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientFieldInfo {
    public record Entry(FieldInfoPayloads.Info info, long receivedMs) {
    }

    private static final Map<BlockPos, Entry> BY_CORE = new ConcurrentHashMap<>();

    private ClientFieldInfo() {
    }

    public static void put(FieldInfoPayloads.Info p) {
        BY_CORE.put(p.core(), new Entry(p, System.currentTimeMillis()));
    }

    public static Entry get(BlockPos core) {
        return core == null ? null : BY_CORE.get(core);
    }

    public static void remove(BlockPos core) {
        if (core != null) {
            BY_CORE.remove(core);
        }
    }

    public static void clear() {
        BY_CORE.clear();
    }
}
