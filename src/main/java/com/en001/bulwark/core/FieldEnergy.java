package com.en001.bulwark.core;

import com.en001.bulwark.content.bus.FieldBusBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class FieldEnergy {
    private record Owner(BlockPos core, long tick) {
    }

    private static final long STALE_TICKS = 100;
    private static final Map<ResourceKey<Level>, Map<BlockPos, Owner>> BUS = new ConcurrentHashMap<>();

    private FieldEnergy() {
    }

    public static void noteBus(ServerLevel level, BlockPos bus, BlockPos core, long now) {
        Map<BlockPos, Owner> m = BUS.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        synchronized (m) {
            m.put(bus.immutable(), new Owner(core.immutable(), now));
            if (m.size() > 4096 && now % 20 == 0) {
                m.values().removeIf(o -> now - o.tick() > STALE_TICKS * 10);
            }
        }
    }

    public static void reconcileBuses(ServerLevel level, BlockPos core, List<BlockPos> connected, long now) {
        Map<BlockPos, Owner> m = BUS.get(level.dimension());
        if (m == null) {
            return;
        }
        Set<BlockPos> current = new HashSet<>(connected);
        synchronized (m) {
            m.entrySet().removeIf(e -> e.getValue().core().equals(core)
                    && !current.contains(e.getKey())
                    && now - e.getValue().tick() <= STALE_TICKS);
        }
    }

    public static void onBusChanged(Level level, BlockPos pos, BlockPos neighbor) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        forceOwnerRescan(serverLevel, pos);
        forceOwnerRescan(serverLevel, neighbor);
    }

    private static void forceOwnerRescan(ServerLevel level, BlockPos bus) {
        BlockPos core = coreOfBus(level, bus);
        if (core != null && level.isLoaded(core) && level.getBlockEntity(core) instanceof BulwarkCoreHolder holder) {
            holder.bulwark$assembly().forceRescan();
        }
    }

    public static void clear() {
        BUS.clear();
    }

    public static BlockPos coreOfBus(ServerLevel level, BlockPos bus) {
        Map<BlockPos, Owner> m = BUS.get(level.dimension());
        if (m == null) {
            return null;
        }
        Owner o;
        synchronized (m) {
            o = m.get(bus);
        }
        return o == null || level.getGameTime() - o.tick() > STALE_TICKS ? null : o.core();
    }

    public static IEnergyStorage forBus(Level level, BlockPos bus) {
        if (!(level instanceof ServerLevel sl)) {
            return null;
        }
        BlockPos pos = bus.immutable();
        return storage(sl::getGameTime, () -> sl.isLoaded(pos) && sl.getBlockState(pos).getBlock() instanceof FieldBusBlock
                ? field(sl, coreOfBus(sl, pos)) : null, null);
    }

    public static CoreAssembly field(ServerLevel level, BlockPos core) {
        if (core == null || !level.isLoaded(core) || !(level.getBlockEntity(core) instanceof BulwarkCoreHolder h)) {
            return null;
        }
        CoreAssembly a = h.bulwark$assembly();
        return a.linked() && a.energyRule() ? a : null;
    }

    public interface Rate {
        int left(long gameTime);

        void took(int amount, long gameTime);
    }

    public static IEnergyStorage storage(LongSupplier clock, Supplier<CoreAssembly> route, Rate rate) {
        return new IEnergyStorage() {
            @Override
            public int receiveEnergy(int amount, boolean simulate) {
                CoreAssembly a = route.get();
                if (a == null || amount <= 0) {
                    return 0;
                }
                long now = clock.getAsLong();
                int ask = rate == null ? amount : Math.min(amount, Math.max(0, rate.left(now)));
                int got = a.acceptFe(ask, simulate, rate == null, now);
                if (!simulate && rate != null && got > 0) {
                    rate.took(got, now);
                }
                return got;
            }

            @Override
            public int extractEnergy(int amount, boolean simulate) {
                return 0;
            }

            @Override
            public int getEnergyStored() {
                CoreAssembly a = route.get();
                return a == null ? 0 : (int) Math.min(Integer.MAX_VALUE, Math.round(a.feStored()));
            }

            @Override
            public int getMaxEnergyStored() {
                CoreAssembly a = route.get();
                return a == null ? 0 : (int) Math.min(Integer.MAX_VALUE, Math.round(a.feCapacity()));
            }

            @Override
            public boolean canExtract() {
                return false;
            }

            @Override
            public boolean canReceive() {
                CoreAssembly a = route.get();
                long now = clock.getAsLong();
                return a != null && a.canAcceptFe(rate == null, now) && (rate == null || rate.left(now) > 0);
            }
        };
    }
}
