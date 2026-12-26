package com.en001.bulwark.core.io;

import java.util.HashMap;
import java.util.Map;

public final class IoBoard {
    private record Entry(long core, IoChannel channel, int signal) {
    }

    private final Map<Long, Entry> byLink = new HashMap<>();
    private final Map<Long, Map<Long, Entry>> byCore = new HashMap<>();

    public boolean put(long link, long core, IoChannel channel, int signal) {
        Entry next = new Entry(core, channel, Math.max(0, Math.min(15, signal)));
        Entry prev = byLink.put(link, next);
        if (prev != null && prev.core() != core) {
            Map<Long, Entry> old = byCore.get(prev.core());
            if (old != null) {
                old.remove(link);
                if (old.isEmpty()) {
                    byCore.remove(prev.core());
                }
            }
        }
        byCore.computeIfAbsent(core, k -> new HashMap<>()).put(link, next);
        return !next.equals(prev);
    }

    public boolean remove(long link) {
        Entry prev = byLink.remove(link);
        if (prev == null) {
            return false;
        }
        Map<Long, Entry> old = byCore.get(prev.core());
        if (old != null) {
            old.remove(link);
            if (old.isEmpty()) {
                byCore.remove(prev.core());
            }
        }
        return true;
    }

    public int max(long core, IoChannel channel) {
        Map<Long, Entry> links = byCore.get(core);
        if (links == null) {
            return -1;
        }
        int best = -1;
        for (Entry e : links.values()) {
            if (e.channel() == channel && e.signal() > best) {
                best = e.signal();
            }
        }
        return best;
    }

    public int count(long core) {
        Map<Long, Entry> links = byCore.get(core);
        return links == null ? 0 : links.size();
    }

    public int size() {
        return byLink.size();
    }

    public void clear() {
        byLink.clear();
        byCore.clear();
    }
}
