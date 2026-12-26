package com.en001.bulwark.visibility;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RegionIndex<K> {
    static final int CELL_BITS = 9;

    private record Cells(int minX, int minZ, int maxX, int maxZ) {
    }

    private final Map<Long, List<K>> cells = new HashMap<>();
    private final Map<K, Cells> placed = new HashMap<>();

    private static int cell(double v) {
        return (int) Math.floor(v) >> CELL_BITS;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    public void put(K entry, double minX, double minZ, double maxX, double maxZ) {
        Cells next = new Cells(cell(minX), cell(minZ), cell(maxX), cell(maxZ));
        if (next.equals(placed.get(entry))) {
            return;
        }
        remove(entry);
        placed.put(entry, next);
        for (int x = next.minX; x <= next.maxX; x++) {
            for (int z = next.minZ; z <= next.maxZ; z++) {
                cells.computeIfAbsent(key(x, z), k -> new ArrayList<>(2)).add(entry);
            }
        }
    }

    public void remove(K entry) {
        Cells old = placed.remove(entry);
        if (old == null) {
            return;
        }
        for (int x = old.minX; x <= old.maxX; x++) {
            for (int z = old.minZ; z <= old.maxZ; z++) {
                long k = key(x, z);
                List<K> list = cells.get(k);
                list.remove(entry);
                if (list.isEmpty()) {
                    cells.remove(k);
                }
            }
        }
    }

    public Collection<K> near(double x, double z) {
        return cells.getOrDefault(key(cell(x), cell(z)), List.of());
    }

    public boolean isEmpty() {
        return placed.isEmpty();
    }

    int cellCount() {
        return cells.size();
    }
}
