package com.en001.bulwark.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ClientBeamShields {
    private ClientBeamShields() {
    }

    public static Vec3 stop(Level level, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1.0e-8) {
            return null;
        }
        double best = Double.MAX_VALUE;
        for (BlockEntity be : ClientFields.active(level)) {
            ClientFields.Shell shell = ClientFields.shell(be.getBlockPos());
            if (shell == null || shell.count() == 0) {
                continue;
            }
            Vec3 f = from, e = to;
            Object pose = shipPose(be);
            if (pose != null) {
                f = toPlot(pose, from);
                e = toPlot(pose, to);
                if (f == null || e == null) {
                    continue;
                }
            }
            if (!shell.bounds().intersects(new AABB(f, e).inflate(0.5))) {
                continue;
            }
            Vec3 dd = e.subtract(f);
            BlockPos o0 = be.getBlockPos();
            double fx = f.x - o0.getX(), fy = f.y - o0.getY(), fz = f.z - o0.getZ();
            double t = ClientFields.firstEntering(shell, fx, fy, fz, dd.x, dd.y, dd.z);
            if (t < best && !openSide(o0, fx + dd.x * t, fy + dd.y * t, fz + dd.z * t)) {
                best = t;
            }
        }
        return best <= 1.0 ? from.add(d.scale(best)) : null;
    }

    private static boolean noSable;

    private static Object shipPose(BlockEntity be) {
        if (noSable) {
            return null;
        }
        try {
            dev.ryanhcode.sable.companion.SubLevelAccess ship = dev.ryanhcode.sable.companion.SableCompanion.INSTANCE.getContaining(be);
            return ship == null ? null : ship.logicalPose();
        } catch (LinkageError err) {
            noSable = true;
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static Vec3 toPlot(Object pose, Vec3 world) {
        try {
            return ((dev.ryanhcode.sable.companion.math.Pose3dc) pose).transformPositionInverse(world);
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean openSide(BlockPos core, double lx, double ly, double lz) {
        com.en001.bulwark.network.CoreStatusPayload p = ClientCoreCache.get(core);
        if (p == null || !p.hasSectors()) {
            return false;
        }
        int[] fore = p.sectorFore();
        return p.report() != null && p.report().ward().open(lx, ly, lz) || com.en001.bulwark.client.visual.SectorShade.openAt(lx - 0.5, ly - 0.5, lz - 0.5, fore[0], fore[1], p.sectorDownMask());
    }
}
