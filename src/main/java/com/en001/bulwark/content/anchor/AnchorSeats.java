package com.en001.bulwark.content.anchor;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AnchorSeats {
    private static final int STALE_TICKS = 40, SORT_TICKS = 20;

    private record Claim(long since, long lastTick) {
    }

    private final Map<BlockPos, Claim> claims = new HashMap<>();
    private Set<BlockPos> seated = Set.of();
    private long sortedAt = Long.MIN_VALUE / 2;
    private int limit = -1;
    private double drawnThisSecond;
    private int count, asking;
    private int fePerTick;

    public boolean request(BlockPos anchor, long since, long now, int seats) {
        if (!claims.containsKey(anchor)) {
            claims.values().removeIf(c -> c.since() == since && now - c.lastTick() > 1);
        }
        Claim old = claims.put(anchor.immutable(), new Claim(since, now));
        if (old == null || old.since() != since || seats != limit || now - sortedAt >= SORT_TICKS || now < sortedAt) {
            sort(now, seats);
        }
        return seated.contains(anchor);
    }

    private void sort(long now, int seats) {
        sortedAt = now;
        limit = seats;
        claims.values().removeIf(c -> now - c.lastTick() > STALE_TICKS || c.lastTick() > now);
        List<BlockPos> order = claims.entrySet().stream()
                .sorted(Map.Entry.<BlockPos, Claim>comparingByValue(java.util.Comparator.comparingLong(Claim::since))
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(Math.max(0, seats)).map(Map.Entry::getKey).toList();
        seated = new HashSet<>(order);
    }

    public void drew(double fe) {
        drawnThisSecond += fe;
    }

    public boolean shown(long now) {
        if (claims.isEmpty() && count == 0 && asking == 0 && fePerTick == 0) {
            return false;
        }
        sort(now, limit);
        int rate = (int) Math.round(drawnThisSecond / 20.0);
        drawnThisSecond = 0;
        boolean changed = seated.size() != count || claims.size() != asking || rate != fePerTick;
        count = seated.size();
        asking = claims.size();
        fePerTick = rate;
        return changed;
    }

    public int count() {
        return count;
    }

    public int asking() {
        return asking;
    }

    public int fePerTick() {
        return fePerTick;
    }

    public void write(CompoundTag tag) {
        if (asking > 0) {
            tag.putIntArray("Anchors", new int[]{count, asking, fePerTick});
        }
    }

    public void read(CompoundTag tag) {
        int[] v = tag.getIntArray("Anchors");
        boolean ok = v.length == 3;
        count = ok ? v[0] : 0;
        asking = ok ? v[1] : 0;
        fePerTick = ok ? v[2] : 0;
    }
}
