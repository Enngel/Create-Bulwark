package com.en001.bulwark.compat.cbc;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;

import java.lang.ref.WeakReference;
import java.util.Iterator;
import java.util.List;

public final class CannonBlasts {
    private static final List<String> CANNON_PACKAGES = List.of(
            "rbasamoyai.createbigcannons.",
            "com.example.cbcenhancedshells.",
            "com.dsvv.cbcat.",
            "org.hectoris919.CBCGoingBallistic.",
            "net.arsenalists.createenergycannons.");

    private static WeakReference<Explosion> last = new WeakReference<>(null);
    private static boolean lastAnswer;
    private static boolean announced;

    private CannonBlasts() {
    }

    public static boolean dropsNothing(Explosion explosion) {
        if (explosion == null || !BulwarkConfig.get(BulwarkConfig.CANNON_BLASTS_DROP_NOTHING)) {
            return false;
        }
        if (last.get() != explosion) {
            lastAnswer = fromCannon(explosion);
            last = new WeakReference<>(explosion);
            if (lastAnswer && !announced) {
                announced = true;
                Bulwark.LOG.info("[Bulwark] Cannon explosions drop no items (first one: {})", explosion.getClass().getName());
            }
        }
        return lastAnswer;
    }

    private static boolean fromCannon(Explosion explosion) {
        try {
            if (cannonClass(explosion.getClass().getName())) {
                return true;
            }
            Entity source = explosion.getDirectSourceEntity();
            if (source != null && cannonClass(source.getClass().getName())) {
                return true;
            }
            return StackWalker.getInstance().walk(frames -> cannonClass(explodeCaller(
                    frames.map(f -> new Frame(f.getClassName(), f.getMethodName())).iterator())));
        } catch (Throwable t) {
            com.en001.bulwark.field.ImpactHooks.warnOnce(t);
            return false;
        }
    }

    static boolean cannonClass(String name) {
        return name != null && CANNON_PACKAGES.stream().anyMatch(name::startsWith);
    }

    record Frame(String className, String method) {
    }

    static String explodeCaller(Iterator<Frame> frames) {
        boolean inExplode = false;
        while (frames.hasNext()) {
            Frame f = frames.next();
            boolean level = f.className().equals("net.minecraft.world.level.Level")
                    || f.className().equals("net.minecraft.server.level.ServerLevel");
            if (level && f.method().equals("explode")) {
                inExplode = true;
            } else if (inExplode && !level) {
                return f.className();
            }
        }
        return null;
    }
}
