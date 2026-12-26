package com.en001.bulwark.content.energy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;

public final class MooringCouplers {
    private static final Map<ServerLevel, Set<MooringCouplerBlockEntity>> ALL = new WeakHashMap<>();

    private MooringCouplers() {
    }

    static void add(ServerLevel level, MooringCouplerBlockEntity c) {
        ALL.computeIfAbsent(level, k -> ConcurrentHashMap.newKeySet()).add(c);
    }

    static void remove(ServerLevel level, MooringCouplerBlockEntity c) {
        Set<MooringCouplerBlockEntity> s = ALL.get(level);
        if (s != null) {
            s.remove(c);
        }
    }

    public static void clear() {
        ALL.clear();
    }

    static List<MooringCouplerBlockEntity> others(ServerLevel level, MooringCouplerBlockEntity but) {
        List<MooringCouplerBlockEntity> out = new ArrayList<>();
        for (MooringCouplerBlockEntity c : ALL.getOrDefault(level, Set.of())) {
            if (c != but && !c.isRemoved() && level.isLoaded(c.getBlockPos())) {
                out.add(c);
            }
        }
        out.sort(Comparator.comparingLong(c -> c.getBlockPos().asLong()));
        return out;
    }
}
