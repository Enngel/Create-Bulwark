package com.en001.bulwark.util;

import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

public final class WorldPos {
    private WorldPos() {
    }

    public static Vec3 toPlot(net.minecraft.world.level.block.entity.BlockEntity be, Vec3 world) {
        if (be == null || world == null) {
            return world;
        }
        try {
            dev.ryanhcode.sable.companion.SubLevelAccess ship = SableCompanion.INSTANCE.getContaining(be);
            if (ship == null) {
                return world;
            }
            Vec3 p = ((dev.ryanhcode.sable.companion.math.Pose3dc) ship.logicalPose()).transformPositionInverse(world);
            return p != null ? p : world;
        } catch (Throwable e) {
            return world;
        }
    }

    public static java.util.List<Vec3> frames(Level level, Vec3 world) {
        java.util.List<Vec3> out = new java.util.ArrayList<>(java.util.List.of(world));
        for (var ship : SableCompanion.INSTANCE.getAllIntersecting(level, new dev.ryanhcode.sable.companion.math.BoundingBox3d(
                new net.minecraft.world.phys.AABB(world, world).inflate(1)))) {
            out.add(ship.logicalPose().transformPositionInverse(world));
        }
        return out;
    }

    public static boolean aboard(net.minecraft.world.level.block.entity.BlockEntity be) {
        try {
            return SableCompanion.INSTANCE.getContaining(be) != null;
        } catch (Throwable unavailable) {
            return false;
        }
    }

    public static boolean onVehicle(net.minecraft.world.entity.Entity e) {
        try {
            return SableCompanion.INSTANCE.getTrackingOrVehicleSubLevel(e) != null;
        } catch (Throwable unavailable) {
            return false;
        }
    }

    public static Vec3 of(Level level, Vec3 pos) {
        try {
            Vec3 out = SableCompanion.INSTANCE.projectOutOfSubLevel(level, pos);
            return out != null ? out : pos;
        } catch (Throwable e) {
            return pos;
        }
    }

    public static Vec3 shieldVelocity(BlockEntity core, Vec3 contact) {
        Level level = core.getLevel();
        if (contact == null || level == null) {
            return Vec3.ZERO;
        }
        try {
            SableCompanion companion = SableCompanion.INSTANCE;
            var ship = companion.getContaining(core);
            if (ship == null) {
                return Vec3.ZERO;
            }
            Vec3 plotContact = ship.logicalPose().transformPositionInverse(contact);
            Vec3 velocity = companion.getVelocity(level, ship, plotContact);
            return velocity != null && Double.isFinite(velocity.lengthSqr()) ? velocity.scale(1.0 / 20.0) : Vec3.ZERO;
        } catch (Throwable unavailable) {
            return Vec3.ZERO;
        }
    }
}
