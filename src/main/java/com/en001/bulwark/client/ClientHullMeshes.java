package com.en001.bulwark.client;

import com.en001.bulwark.network.HullMeshPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientHullMeshes {
    public record Skin(long version, int count, float[] tris) {
    }

    private static final Map<BlockPos, Skin> SKINS = new ConcurrentHashMap<>();

    private ClientHullMeshes() {
    }

    public static void put(HullMeshPayload p) {
        if (p.count() <= 0) {
            SKINS.remove(p.pos());
        } else {
            SKINS.put(p.pos().immutable(), new Skin(p.version(), p.count(), p.tris()));
        }
    }

    public static Skin get(BlockPos pos) {
        return pos == null ? null : SKINS.get(pos);
    }

    public static void clear() {
        SKINS.clear();
    }

    static void unload(ChunkPos chunk) {
        if (!SKINS.isEmpty()) {
            SKINS.keySet().removeIf(pos -> pos.getX() >> 4 == chunk.x && pos.getZ() >> 4 == chunk.z);
        }
    }

    public static int size() {
        return SKINS.size();
    }
}
