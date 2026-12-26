package com.en001.bulwark.content.energy;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.EmergencyRules;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

public final class EmergencyRacks {
    private static final Map<ServerLevel, Set<EmergencyRackBlockEntity>> RACKS = new WeakHashMap<>();

    public record Offer(EmergencyRackBlockEntity rack, int slot, double pulse, boolean remote, EmergencyRackBlockEntity receiver) {
        public void spend(long now) {
            rack.discharge(slot, now);
            if (receiver != rack) {
                receiver.received(now);
            }
        }
    }

    private EmergencyRacks() {
    }

    static void add(ServerLevel level, EmergencyRackBlockEntity rack) {
        RACKS.computeIfAbsent(level, k -> ConcurrentHashMap.newKeySet()).add(rack);
    }

    static void remove(ServerLevel level, EmergencyRackBlockEntity rack) {
        Set<EmergencyRackBlockEntity> s = RACKS.get(level);
        if (s != null) {
            s.remove(rack);
        }
    }

    public static void clear() {
        RACKS.clear();
    }

    private static List<EmergencyRackBlockEntity> live(ServerLevel level, long now) {
        List<EmergencyRackBlockEntity> out = new ArrayList<>();
        for (EmergencyRackBlockEntity r : RACKS.getOrDefault(level, Set.of())) {
            if (!r.isRemoved() && level.isLoaded(r.getBlockPos()) && r.connected(now)) {
                out.add(r);
            }
        }
        out.sort(java.util.Comparator.comparingLong(r -> r.getBlockPos().asLong()));
        return out;
    }

    public static List<EmergencyRackBlockEntity> of(ServerLevel level, BlockPos core, long now) {
        return live(level, now).stream().filter(r -> core.equals(r.bulwark$core())).toList();
    }

    public static int[] cells(ServerLevel level, BlockPos core, long now) {
        int full = 0, slots = 0;
        for (EmergencyRackBlockEntity r : of(level, core, now)) {
            slots += EmergencyRackBlockEntity.SLOTS;
            for (int i = 0; i < EmergencyRackBlockEntity.SLOTS; i++) {
                full += r.fill(i) >= 0.999f ? 1 : 0;
            }
        }
        return new int[]{full, slots};
    }

    public static Offer find(ServerLevel level, BlockPos core, long now) {
        List<EmergencyRackBlockEntity> all = live(level, now);
        EmergencyRackBlockEntity asking = null;
        for (EmergencyRackBlockEntity r : all) {
            if (!core.equals(r.bulwark$core()) || !r.mode().savesField()) {
                continue;
            }
            int slot = r.fullSlot();
            if (slot >= 0) {
                return new Offer(r, slot, r.charge(slot), false, r);
            }
            if (asking == null && r.remote()) {
                asking = r;
            }
        }
        if (asking == null) {
            return null;
        }
        BlockEntity own = level.getBlockEntity(core);
        UUID owner = own == null ? null : PassageStore.owner(own);
        if (owner == null) {
            return null;
        }
        Vec3 here = WorldPos.of(level, Vec3.atCenterOf(asking.getBlockPos()));
        double range = BulwarkConfig.get(BulwarkConfig.EMERGENCY_LINK_RANGE);
        Offer best = null;
        for (EmergencyRackBlockEntity r : all) {
            if (core.equals(r.bulwark$core()) || !r.remote() || r.fullSlot() < 0) {
                continue;
            }
            BlockEntity lender = level.isLoaded(r.bulwark$core()) ? level.getBlockEntity(r.bulwark$core()) : null;
            CoreAssembly a = lender == null ? null : CoreAssembly.of(level, r.bulwark$core());
            if (a == null || !a.state().projecting() || !owner.equals(PassageStore.owner(lender))) {
                continue;
            }
            double pulse = EmergencyRules.delivered(r.charge(r.fullSlot()),
                    here.distanceTo(WorldPos.of(level, Vec3.atCenterOf(r.getBlockPos()))), range, BulwarkConfig.get(BulwarkConfig.EMERGENCY_LINK_LOSS));
            if (pulse > 0 && (best == null || pulse > best.pulse())) {
                best = new Offer(r, r.fullSlot(), pulse, true, asking);
            }
        }
        return best;
    }
}
