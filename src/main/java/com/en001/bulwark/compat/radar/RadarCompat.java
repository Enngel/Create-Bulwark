package com.en001.bulwark.compat.radar;

import com.en001.bulwark.field.ImpactHooks;
import com.happysg.radar.api.network.RadarNetworkApi;
import com.happysg.radar.api.tracking.RadarContact;
import com.happysg.radar.api.tracking.RadarContactCategory;
import com.happysg.radar.api.tracking.RadarContactMetadata;
import com.happysg.radar.block.radar.track.RadarTrack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public final class RadarCompat {
    public record Picture(BlockPos controller, int hostiles, int friendlies, double nearestHostile, Vec3 nearestHostilePos) {
    }

    private RadarCompat() {
    }

    public static Picture scan(ServerLevel level, BlockPos pos, Vec3 origin, double range) {
        try {
            BlockPos controller = null;
            for (Direction d : Direction.values()) {
                Optional<BlockPos> c = RadarNetworkApi.getNetworkController(level, pos.relative(d));
                if (c.isPresent()) {
                    controller = c.get();
                    break;
                }
            }
            if (controller == null) {
                return null;
            }
            int hostiles = 0;
            int friendlies = 0;
            double nearest = Double.MAX_VALUE;
            Vec3 nearestPos = null;
            double r2 = range * range;
            for (RadarContact c : RadarNetworkApi.getContacts(level, controller)) {
                Vec3 p = c.getPosition();
                if (p == null) {
                    continue;
                }
                double d2 = p.distanceToSqr(origin);
                if (d2 > r2) {
                    continue;
                }
                if (isFriendly(c)) {
                    friendlies++;
                    continue;
                }
                if (!isThreatCategory(c.getCategory())) {
                    continue;
                }
                hostiles++;
                if (d2 < nearest) {
                    nearest = d2;
                    nearestPos = p;
                }
            }
            return new Picture(controller, hostiles, friendlies, nearestPos == null ? -1 : Math.sqrt(nearest), nearestPos);
        } catch (Throwable t) {
            ImpactHooks.warnOnce("create-radar", "Create Radar integration disabled", t);
            return null;
        }
    }

    private static boolean isFriendly(RadarContact c) {
        if (c instanceof RadarContactMetadata m) {
            return m.isRadarFriendly();
        }
        if (c instanceof RadarTrack t) {
            return t.isFriendly();
        }
        return false;
    }

    private static boolean isThreatCategory(RadarContactCategory cat) {
        return cat == RadarContactCategory.PLAYER || cat == RadarContactCategory.HOSTILE || cat == RadarContactCategory.SABLE
                || cat == RadarContactCategory.PROJECTILE || cat == RadarContactCategory.MISSILE
                || cat == RadarContactCategory.CONTRAPTION;
    }
}
