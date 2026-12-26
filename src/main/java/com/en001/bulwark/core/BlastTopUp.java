package com.en001.bulwark.core;

import java.util.LinkedHashMap;
import java.util.Map;

public final class BlastTopUp {
    private long tick = Long.MIN_VALUE;
    private final LinkedHashMap<Long, Double> applied = new LinkedHashMap<>(64, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Double> eldest) {
            return size() > ExplosionLedger.CAPACITY;
        }
    };

    public double remaining(long key, long gameTime, double damage) {
        return gameTime == tick ? Math.max(0.0, damage - applied.getOrDefault(key, 0.0)) : damage;
    }

    public double add(long key, long gameTime, double damage) {
        if (gameTime != tick) {
            tick = gameTime;
            applied.clear();
        }
        double d = Double.isFinite(damage) ? Math.max(0, damage) : 0;
        Double before = applied.get(key);
        if (before == null) {
            applied.put(key, d);
            return d;
        }
        if (d <= before) {
            return 0;
        }
        applied.put(key, d);
        return d - before;
    }

    public void clear() {
        tick = Long.MIN_VALUE;
        applied.clear();
    }
}
