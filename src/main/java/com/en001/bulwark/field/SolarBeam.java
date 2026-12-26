package com.en001.bulwark.field;

import com.en001.bulwark.BulwarkConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class SolarBeam {
    private SolarBeam() {
    }

    private static BlockHitResult clientSide(Level level, ClipContext ctx, BlockHitResult hit) {
        Vec3 from = ctx.getFrom();
        Vec3 to = hit.getType() == HitResult.Type.MISS ? ctx.getTo() : hit.getLocation();
        Vec3 p = com.en001.bulwark.client.ClientBeamShields.stop(level, from, to);
        if (p == null) {
            return hit;
        }
        Vec3 d = to.subtract(from);
        return new BlockHitResult(p, Direction.getNearest(-d.x, -d.y, -d.z), BlockPos.containing(p), false);
    }

    public static BlockHitResult stopAtShields(Level level, ClipContext ctx, BlockHitResult hit) {
        try {
            if (hit == null || !BulwarkConfig.get(BulwarkConfig.INTERCEPT_MOWZIE_BEAM)) {
                return hit;
            }
            if (!(level instanceof ServerLevel sl)) {
                return clientSide(level, ctx, hit);
            }
            Vec3 from = ctx.getFrom();
            Vec3 to = hit.getType() == HitResult.Type.MISS ? ctx.getTo() : hit.getLocation();
            Vec3 p = BeamShields.stop(sl, from, to, "create_bulwark:thermal", BulwarkConfig.get(BulwarkConfig.MOWZIE_BEAM_DAMAGE));
            if (p == null) {
                return hit;
            }
            Vec3 d = to.subtract(from);
            return new BlockHitResult(p, Direction.getNearest(-d.x, -d.y, -d.z), BlockPos.containing(p), false);
        } catch (Throwable t) {
            ImpactHooks.warnOnce("mowzie-solar-beam", "Mowzie's solar beam check failed; the beam ignores shields from now on", t);
            return hit;
        }
    }
}
