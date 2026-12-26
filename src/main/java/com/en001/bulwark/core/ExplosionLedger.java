package com.en001.bulwark.core;

import java.util.Iterator;
import java.util.LinkedHashSet;

public final class ExplosionLedger {
    public static final int CAPACITY = 4096;

    private long tick = Long.MIN_VALUE;
    private final LinkedHashSet<Long> keys = new LinkedHashSet<>();

    public synchronized boolean accept(long key, long gameTime) {
        if (gameTime != tick) {
            tick = gameTime;
            keys.clear();
        }
        if (keys.contains(key)) {
            return false;
        }
        if (keys.size() >= CAPACITY) {
            Iterator<Long> oldest = keys.iterator();
            oldest.next();
            oldest.remove();
        }
        keys.add(key);
        return true;
    }

    public synchronized int size() {
        return keys.size();
    }

    public synchronized void clear() {
        tick = Long.MIN_VALUE;
        keys.clear();
    }
}
