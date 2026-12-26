package com.en001.bulwark.client.block;

import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldEventPayload;
import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ModuleReactions {
    private static final float NEVER = -1e9f;
    private static final long TREND_MS = 4000;

    public static final class Core {
        public float hitAt = NEVER;
        public float collapseAt = NEVER;
        public float onlineAt = NEVER;
        public float friendlyAt = NEVER;
        float lastIntegrity = Float.NaN;
        long lastStatusMs;
        boolean rising;

        public boolean charging(CoreStatusPayload p, long nowMs) {
            return rising && nowMs - lastStatusMs < TREND_MS && p != null && p.integrity() < p.maxIntegrity() - 0.5f;
        }
    }

    private static final Map<BlockPos, Core> CORES = new ConcurrentHashMap<>();
    private static final Core EMPTY = new Core();

    private ModuleReactions() {
    }

    public static Core of(BlockPos core) {
        Core c = core == null ? null : CORES.get(core);
        return c == null ? EMPTY : c;
    }

    private static Core edit(BlockPos core) {
        return CORES.computeIfAbsent(core.immutable(), k -> new Core());
    }

    public static void onEvent(FieldEventPayload p, float now) {
        Core c = edit(p.core());
        switch (p.event()) {
            case FieldEventPayload.HIT, FieldEventPayload.OVERFLOW -> c.hitAt = now;
            case FieldEventPayload.COLLAPSE -> c.collapseAt = now;
            case FieldEventPayload.ONLINE, FieldEventPayload.RECHARGE_START -> c.onlineAt = now;
            case FieldEventPayload.FRIENDLY -> c.friendlyAt = now;
            default -> {
            }
        }
    }

    public static void onStatus(CoreStatusPayload p) {
        Core c = edit(p.pos());
        long now = System.currentTimeMillis();
        float v = p.integrity();
        if (!Float.isNaN(c.lastIntegrity)) {
            if (v > c.lastIntegrity + 0.01f) {
                c.rising = true;
            } else if (v < c.lastIntegrity - 0.01f) {
                c.rising = false;
            }
        }
        c.lastIntegrity = v;
        c.lastStatusMs = now;
    }

    public static void clear() {
        CORES.clear();
    }
}
