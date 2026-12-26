package com.en001.bulwark.field;

import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ShipFrame {
    private ShipFrame() {
    }

    public static SubLevelAccess ship(Level level, BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        try {
            return SableCompanion.INSTANCE.getContaining(level, pos);
        } catch (Throwable unavailable) {
            return null;
        }
    }

    public static AABB toWorld(Level level, BlockPos pos, AABB plotBox) {
        if (plotBox == null) {
            return null;
        }
        SubLevelAccess s = ship(level, pos);
        return s == null ? plotBox : box(s.logicalPose(), plotBox);
    }

    public static AABB box(Pose3dc pose, AABB plotBox) {
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < 8; i++) {
            Vec3 c = pose.transformPosition(new Vec3((i & 1) == 0 ? plotBox.minX : plotBox.maxX,
                    (i & 2) == 0 ? plotBox.minY : plotBox.maxY, (i & 4) == 0 ? plotBox.minZ : plotBox.maxZ));
            minX = Math.min(minX, c.x);
            minY = Math.min(minY, c.y);
            minZ = Math.min(minZ, c.z);
            maxX = Math.max(maxX, c.x);
            maxY = Math.max(maxY, c.y);
            maxZ = Math.max(maxZ, c.z);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
