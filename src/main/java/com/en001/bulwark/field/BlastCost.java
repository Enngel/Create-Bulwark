package com.en001.bulwark.field;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;

import java.util.List;
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

public final class BlastCost {
    private static final int MIN_BLOCKS = 100;
    private final long started;
    private final int blocksBefore;
    private final int entitiesBefore;
    private final AirTargets airBefore;

    private BlastCost(int blocksBefore, int entitiesBefore, AirTargets airBefore) {
        this.blocksBefore = blocksBefore;
        this.entitiesBefore = entitiesBefore;
        this.airBefore = airBefore;
        started = System.nanoTime();
    }

    public static BlastCost begin(ServerLevel level, List<BlockPos> blocks, List<Entity> entities) {
        try {
            if (blocks.size() >= MIN_BLOCKS && BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE)) {
                AirTargets air = AirTargets.capture(blocks, pos -> level.getBlockState(pos).isAir());
                return new BlastCost(blocks.size(), entities.size(), air);
            }
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
        return null;
    }

    public Predicate<BlockPos> airAtStart() {
        return airBefore.positions()::contains;
    }

    public void end(ServerLevel level, Explosion explosion, List<BlockPos> blocks, List<Entity> entities) {
        double ms = (System.nanoTime() - started) / 1.0e6;
        try {
            Bulwark.LOG.info("[Bulwark blast-cost] tick={} radius={} blocks={} air={} protectedBlocks={} protectedAir={} entities={} "
                            + "protectedEntities={} shieldStepMs={}", level.getGameTime(), explosion.radius(), blocksBefore,
                    airBefore.count(), blocksBefore - blocks.size(), airBefore.count() - airBefore.remaining(blocks),
                    entitiesBefore, entitiesBefore - entities.size(),
                    String.format(Locale.ROOT, "%.1f", ms));
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
    }

    record AirTargets(Set<BlockPos> positions, int count) {
        static AirTargets capture(List<BlockPos> blocks, Predicate<BlockPos> isAir) {
            Set<BlockPos> air = new HashSet<>();
            int count = 0;
            for (BlockPos pos : blocks) {
                if (isAir.test(pos)) {
                    air.add(pos.immutable());
                    count++;
                }
            }
            return new AirTargets(air, count);
        }

        int remaining(List<BlockPos> blocks) {
            int count = 0;
            for (BlockPos pos : blocks) {
                if (positions.contains(pos)) {
                    count++;
                }
            }
            return count;
        }
    }
}
