package com.en001.bulwark.network;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.WeakHashMap;

final class RequestLimit {
    static final int GAP = 4;

    enum Kind {INFO, PASSAGE, TRUST}

    private static final Map<ServerPlayer, long[]> LAST = new WeakHashMap<>();

    private RequestLimit() {
    }

    static boolean tooSoon(ServerPlayer player, Kind kind) {
        long[] last = LAST.computeIfAbsent(player, p -> new long[Kind.values().length]);
        long now = player.serverLevel().getGameTime();
        if (tooSoon(last[kind.ordinal()], now)) {
            return true;
        }
        last[kind.ordinal()] = now;
        return false;
    }

    static boolean tooSoon(long last, long now) {
        return last > 0 && now >= last && now - last < GAP;
    }
}
