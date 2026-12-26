package com.en001.bulwark.field;

import com.en001.bulwark.BulwarkConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

public final class Sunstrike {
    private static final Map<Entity, Boolean> DECIDED = Collections.synchronizedMap(new WeakHashMap<>());

    private Sunstrike() {
    }

    public static boolean seesSky(Entity strike, boolean sky) {
        if (!sky) {
            return false;
        }
        try {
            if (!(strike.level() instanceof ServerLevel level) || !BulwarkConfig.get(BulwarkConfig.INTERCEPT_MOWZIE_SUNSTRIKE)) {
                return true;
            }
            Boolean stopped = DECIDED.get(strike);
            if (stopped == null) {
                Vec3[] ray = skyRay(strike.getX(), strike.getY(), strike.getZ(), level.getMaxBuildHeight());
                stopped = BeamShields.stop(level, ray[0], ray[1], "create_bulwark:thermal",
                        BulwarkConfig.get(BulwarkConfig.MOWZIE_SUNSTRIKE_DAMAGE)) != null;
                DECIDED.put(strike, stopped);
            }
            return !stopped;
        } catch (Throwable t) {
            ImpactHooks.warnOnce("mowzie-sunstrike", "Mowzie's sunstrike check failed; sunstrikes ignore shields from now on", t);
            return true;
        }
    }

    static Vec3[] skyRay(double x, double y, double z, int maxBuildHeight) {
        double top = Math.max(maxBuildHeight + 16.0, y + 64.0);
        return new Vec3[]{new Vec3(x, top, z), new Vec3(x, y - 0.5, z)};
    }
}
