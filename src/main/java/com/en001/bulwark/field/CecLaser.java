package com.en001.bulwark.field;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.damage.DamagePipeline;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class CecLaser {
    private CecLaser() {
    }

    public static BlockHitResult stopAtShields(ServerLevel level, ClipContext ctx, BlockHitResult hit) {
        return stopAtShields(level, ctx, hit, 0);
    }

    public static BlockHitResult stopAtShields(ServerLevel level, ClipContext ctx, BlockHitResult hit, int source) {
        try {
            if (hit == null || !BulwarkConfig.get(BulwarkConfig.INTERCEPT_CEC_LASER)) {
                return hit;
            }
            Vec3 from = ctx.getFrom();
            Vec3 to = hit.getLocation();
            Vec3 p = BeamShields.stop(level, from, to, "create_bulwark:energy", BulwarkConfig.get(BulwarkConfig.CEC_LASER_DAMAGE), source,
                    new DamagePipeline.BeamScale(BulwarkConfig.get(BulwarkConfig.CEC_LASER_HEAT),
                            BulwarkConfig.get(BulwarkConfig.CEC_LASER_PANEL), true));
            if (p == null) {
                return hit;
            }
            Vec3 d = to.subtract(from);
            return BlockHitResult.miss(p, Direction.getNearest(d.x, d.y, d.z), BlockPos.containing(p));
        } catch (Throwable t) {
            ImpactHooks.warnOnce("cec-laser", "Energy Cannons laser check failed; the laser ignores shields from now on", t);
            return hit;
        }
    }
}
