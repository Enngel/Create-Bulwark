package com.en001.bulwark.field;

import com.en001.bulwark.field.ShellHit;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

public final class InternalBlast {
    private final BlockEntity core;
    private final BulwarkCoreHolder holder;
    private final CoreAssembly assembly;
    private final Predicate<Vec3> open;
    private final float radius;
    private final long key;
    private boolean resolved;
    private boolean held;

    private InternalBlast(BlockEntity core, BulwarkCoreHolder holder, CoreAssembly assembly, Predicate<Vec3> open,
                          float radius, long key) {
        this.core = core;
        this.holder = holder;
        this.assembly = assembly;
        this.open = open;
        this.radius = radius;
        this.key = key;
    }

    public static InternalBlast at(ServerLevel level, Explosion explosion, BlockPos position) {
        BlockEntity be = level.getBlockEntity(position);
        if (!(be instanceof BulwarkCoreHolder holder)) {
            return null;
        }
        CoreAssembly assembly = holder.bulwark$assembly();
        if (!assembly.runsImpacts()) {
            return null;
        }
        return new InternalBlast(be, holder, assembly, assembly.blastOpenings(level, position), ImpactHooks.effectiveRadius(explosion),
                ImpactHooks.explosionKey(explosion));
    }

    public boolean letsThrough(ServerLevel level, ShellHit hit, Vec3 from, Vec3 to) {
        if (hit == null || !outgoing(from, to, hit.normal())) {
            return false;
        }
        if (open.test(hit.local())) {
            return true;
        }
        double distanceSquared = from.distanceToSqr(hit.world());
        if (!(distanceSquared <= 4.0 * radius * radius)) {
            return true;
        }
        if (!resolved) {
            resolved = true;
            held = assembly.tryContainBlast(level, core, holder, radius, Math.sqrt(distanceSquared), key,
                    hit.local(), hit.localNormal());
        }
        return !held;
    }

    static boolean outgoing(Vec3 from, Vec3 to, Vec3 normal) {
        double x = to.x - from.x;
        double y = to.y - from.y;
        double z = to.z - from.z;
        return x * x + y * y + z * z > 1.0e-8 && x * normal.x + y * normal.y + z * normal.z > 0;
    }
}
