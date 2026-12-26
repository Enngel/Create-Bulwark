package com.en001.bulwark.compat.ntgl;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;

import com.en001.bulwark.field.ShotSweep;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

public final class NtglCompat {
    private static final String BULLET = "com.nukateam.ntgl.common.foundation.entity.ProjectileEntity";
    private static final String BEAM = "com.nukateam.ntgl.common.foundation.entity.AbstractBeamProjectile";
    private static final String HIT_EVENT = "com.nukateam.ntgl.common.event.GunProjectileHitEvent";

    private static final ClassValue<Integer> KIND = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> type) {
            boolean bullet = false;
            for (Class<?> k = type; k != null && k != Object.class; k = k.getSuperclass()) {
                String n = k.getName();
                if (n.equals(BEAM)) {
                    return 2;
                }
                if (n.equals(BULLET)) {
                    bullet = true;
                }
            }
            return bullet ? 1 : 0;
        }
    };

    private static Method getProjectile;
    private static Method getRayTrace;
    private static final AtomicBoolean BULLET_HOOK_FAILURE_LOGGED = new AtomicBoolean();

    private NtglCompat() {
    }

    public static boolean isBullet(Entity e) {
        return e != null && BulwarkConfig.get(BulwarkConfig.INTERCEPT_NTGL) && KIND.get(e.getClass()) == 1;
    }

    public static boolean isBeam(Entity e) {
        return e != null && KIND.get(e.getClass()) == 2;
    }

    public static void registerBeamHook() {
        try {
            Class<?> evt = Class.forName(HIT_EVENT);
            getProjectile = evt.getMethod("getProjectile");
            getRayTrace = evt.getMethod("getRayTrace");
            @SuppressWarnings("unchecked")
            Class<Event> type = (Class<Event>) evt.asSubclass(Event.class);
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, type, NtglCompat::onHit);
            Bulwark.LOG.info("[Bulwark] Create: Gunsmithing beams are blocked by shields");
        } catch (Throwable t) {
            Bulwark.LOG.warn("[Bulwark] Gunsmithing beam hook unavailable ({}): beams pass through shields", t.toString());
        }
    }

    public static boolean stopBeforeRayTrace(Entity bullet) {
        try {
            if (bullet == null || bullet.level().isClientSide || !isBullet(bullet)) {
                return false;
            }
            if (bullet.isRemoved()) {
                return true;
            }
            if (!(bullet.level() instanceof ServerLevel level)) {
                return false;
            }
            Vec3 from = bullet.position();
            return ShotSweep.tryBlock(level, bullet, from, from.add(bullet.getDeltaMovement()));
        } catch (Throwable t) {
            if (BULLET_HOOK_FAILURE_LOGGED.compareAndSet(false, true)) {
                Bulwark.LOG.error("[Bulwark] Gunsmithing bullet shield check failed; those bullets may pass through fields", t);
            }
            return false;
        }
    }

    private static void onHit(Event event) {
        if (!(event instanceof ICancellableEvent c) || c.isCanceled() || !BulwarkConfig.get(BulwarkConfig.INTERCEPT_NTGL)) {
            return;
        }
        try {
            Entity beam = (Entity) getProjectile.invoke(event);
            if (!isBeam(beam) || !(beam.level() instanceof ServerLevel level)) {
                return;
            }
            HitResult hit = (HitResult) getRayTrace.invoke(event);
            if (hit == null) {
                return;
            }
            if (ShotSweep.tryBlockBeam(level, beam, beam.position(), hit.getLocation())) {
                c.setCanceled(true);
            }
        } catch (Throwable t) {
            Bulwark.LOG.debug("[Bulwark] Gunsmithing beam check failed", t);
        }
    }
}
