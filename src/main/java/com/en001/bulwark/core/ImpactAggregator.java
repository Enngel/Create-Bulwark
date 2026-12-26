package com.en001.bulwark.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ImpactAggregator {
    public record Entry(String damageType, double damage, int hits, double[] at, double[] dir, byte flags) {
    }

    private static final class Acc {
        double damage;
        int hits;
        double[] at, dir;
        byte flags;
    }

    private final LinkedHashMap<String, Acc> pending = new LinkedHashMap<>();

    public void add(String damageType, double damage, double[] at, double[] dir, byte flags) {
        Acc a = pending.computeIfAbsent(damageType == null ? "" : damageType, k -> new Acc());
        a.damage += Double.isFinite(damage) ? Math.max(0, damage) : 0;
        a.hits++;
        a.at = at;
        a.dir = dir;
        a.flags |= flags;
    }

    public boolean isEmpty() {
        return pending.isEmpty();
    }

    public List<Entry> drain() {
        List<Entry> out = new ArrayList<>(pending.size());
        for (Map.Entry<String, Acc> e : pending.entrySet()) {
            Acc a = e.getValue();
            out.add(new Entry(e.getKey(), a.damage, a.hits, a.at, a.dir, a.flags));
        }
        pending.clear();
        return out;
    }
}
