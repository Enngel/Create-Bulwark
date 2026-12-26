package com.en001.bulwark.field;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.PassageMath;
import com.en001.bulwark.damage.DamagePipeline;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

public final class BeamShields {
    private BeamShields() {
    }

    public static Vec3 stop(ServerLevel level, Vec3 from, Vec3 to, String damageType, double damage) {
        return stop(level, from, to, damageType, damage, 0);
    }

    private static final java.util.Set<Long> DAMAGED = new java.util.HashSet<>();
    private static long damagedTick = Long.MIN_VALUE;

    static boolean firstThisTick(int source, BlockPos core, long tick) {
        if (tick != damagedTick) {
            damagedTick = tick;
            DAMAGED.clear();
        }
        if (source == 0) {
            return true;
        }
        if (DAMAGED.size() > 4096) {
            DAMAGED.clear();
        }
        return DAMAGED.add(((long) source << 32) ^ core.asLong());
    }

    public static void clear() {
        DAMAGED.clear();
        damagedTick = Long.MIN_VALUE;
    }

    public static Vec3 stop(ServerLevel level, Vec3 from, Vec3 to, String damageType, double damage, int source) {
        return stop(level, from, to, damageType, damage, source, DamagePipeline.BeamScale.NONE);
    }

    public static Vec3 stop(ServerLevel level, Vec3 from, Vec3 to, String damageType, double damage, int source,
                            DamagePipeline.BeamScale scale) {
        try {
            List<FieldShell> shells = Fields.in(level);
            if (shells.isEmpty()) {
                return null;
            }
            Vec3 dir = to.subtract(from);
            if (dir.lengthSqr() < 1.0e-8) {
                return null;
            }
            AABB seg = new AABB(from, to);
            BlockPos bestPos = null;
            ShellHit bestHit = null;
            double best = Double.MAX_VALUE;
            for (FieldShell shell : shells) {
                BlockPos pos = shell.generator();
                AABB box = shell.bounds();
                if (box == null || !box.intersects(seg)) {
                    continue;
                }
                if (!stopsShots(level, pos)) {
                    continue;
                }
                Optional<ShellHit> hit = shell.clipInstant(from, to);
                if (hit.isEmpty()) {
                    continue;
                }
                ShellHit h = hit.get();
                Vec3 n = h.normal();
                if (n == null || !PassageMath.incoming(dir.x, dir.y, dir.z, n.x, n.y, n.z)) {
                    continue;
                }
                Vec3 at = h.world();
                double d = at == null ? Double.MAX_VALUE - 1 : at.distanceToSqr(from);
                if (d < best) {
                    best = d;
                    bestPos = pos;
                    bestHit = h;
                }
            }
            if (bestHit == null) {
                return null;
            }
            Vec3 at = bestHit.world();
            if (at == null) {
                return null;
            }
            BlockEntity be = level.getBlockEntity(bestPos);
            if (be instanceof BulwarkCoreHolder holder && holder.bulwark$assembly().runsImpacts()) {
                CoreAssembly a = holder.bulwark$assembly();
                if (!a.frequencyKey().isEmpty() && com.en001.bulwark.core.Affiliation.alliedPoint(level, be, a, from)) {
                    return null;
                }
                double dmg = firstThisTick(source, bestPos, level.getGameTime()) ? damage : 0.0;
                CoreAssembly.HitOutcome out = a.onBeamHit(level, be, holder, damageType, dmg,
                        bestHit.local(), bestHit.localNormal(), scale);
                return out == CoreAssembly.HitOutcome.LEAK ? null : at;
            }
            return null;
        } catch (Throwable t) {
            ImpactHooks.warnOnce("beam-shields", "Beam check against shields failed; beams pass for now", t);
            return null;
        }
    }

    private static boolean stopsShots(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BulwarkCoreHolder holder
                && holder.bulwark$assembly().runsImpacts();
    }
}
