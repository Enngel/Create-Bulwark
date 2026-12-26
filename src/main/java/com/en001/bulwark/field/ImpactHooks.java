package com.en001.bulwark.field;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;


public final class ImpactHooks {
    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<String> COMPAT_WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final long BOUNCE_GRACE_TICKS = 10;

    private ImpactHooks() {
    }

    public static boolean firstOutboundDenial(int projectileId, BlockPos core) {
        return ShotState.of(projectileId).firstOutboundDenial(core);
    }

    public static com.en001.bulwark.field.ShotResult onProjectileImpact(ServerLevel level, Entity projectile, BlockPos core,
                                                                       Vec3 normal, Vec3 local, Vec3 localNormal,
                                                                       Vec3 worldHit, boolean discarding) {
        return onProjectileImpact(level, projectile, core, normal, local, localNormal, worldHit, discarding,
                projectile.getDeltaMovement(), projectile.getDeltaMovement());
    }

    static ShotResult onProjectileImpact(ServerLevel level, Entity projectile, BlockPos core,
                                         Vec3 normal, Vec3 local, Vec3 localNormal,
                                         Vec3 worldHit, boolean discarding, Vec3 move, Vec3 flown) {
        try {
            ShotState previous = ShotState.get(projectile.getId());
            if (previous != null) {
                previous.discardingReflectTick = Long.MIN_VALUE;
                previous.discardingReflectCore = null;
            }
            BlockEntity be = level.getBlockEntity(core);
            if (be instanceof BulwarkCoreHolder holder && holder.bulwark$assembly().runsImpacts() && holder.bulwark$assembly().hasPool()) {
                CoreAssembly.HitOutcome o = holder.bulwark$assembly().onProjectileHit(level, be, holder, projectile, normal, local, localNormal,
                        worldHit, discarding, move);
                ShotState state = ShotState.get(projectile.getId());
                if (state != null) {
                    if (o == CoreAssembly.HitOutcome.LEAK) {
                        state.endImpact();
                    } else {
                        state.useSegment(move, flown);
                    }
                }
                if (CannonShells.isCannon(projectile)) {
                    CannonShells.trace(level, projectile, "impact", "core=" + core.toShortString() + " outcome=" + o + " worldHit=" + worldHit
                            + " discarding=" + discarding);
                }
                if (o == CoreAssembly.HitOutcome.LEAK) {
                    com.en001.bulwark.api.BulwarkApi.post(new com.en001.bulwark.api.ShieldPassEvent(
                            holder.bulwark$assembly().view(level, core), projectile));
                }
                if (o == CoreAssembly.HitOutcome.TURN_BACK) {
                    ShotState.of(projectile.getId()).turnedBack = true;
                    return com.en001.bulwark.field.ShotResult.BLOCKED;
                }
                return o == CoreAssembly.HitOutcome.LEAK ? com.en001.bulwark.field.ShotResult.LEAKED
                        : com.en001.bulwark.field.ShotResult.BLOCKED;
            }
            return com.en001.bulwark.field.ShotResult.LEAKED;
        } catch (Throwable t) {
            warnOnce(t);
        }
        return com.en001.bulwark.field.ShotResult.BLOCKED;
    }

    public static void onExplosion(ServerLevel level, Explosion explosion, BlockPos core, Vec3 local, Vec3 localNormal, Vec3 worldHit) {
        try {
            BlockEntity be = level.getBlockEntity(core);
            if (be instanceof BulwarkCoreHolder holder) {
                long key = explosionKey(explosion);
                double dist = worldHit == null ? 0 : explosion.center().distanceTo(worldHit);
                holder.bulwark$assembly().onExplosion(level, be, holder, effectiveRadius(explosion), dist, key, local, localNormal);
            }
        } catch (Throwable t) {
            warnOnce(t);
        }
    }

    static long explosionKey(Explosion explosion) {
        return Integer.toUnsignedLong(System.identityHashCode(explosion));
    }

    static float effectiveRadius(Explosion explosion) {
        float r = explosion.radius();
        if (explosion.getClass().getName().startsWith("rbasamoyai.createbigcannons")) {
            r *= (float) com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.CBC_EXPLOSION_RADIUS_SCALE);
        }
        return (float) Math.min(r, com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.EXPLOSION_MAX_RADIUS));
    }

    public static int reflections(Entity projectile) {
        ShotState st = ShotState.get(projectile.getId());
        return st == null ? 0 : st.reflections;
    }

    public static void armReflect(Entity projectile, String damageType, float damage, Vec3 local, Vec3 direction) {
        ShotState st = ShotState.of(projectile.getId());
        st.reflectIn = projectile.getDeltaMovement();
        st.reflectType = damageType;
        st.reflectDamage = damage;
        st.reflectLocal = local;
        st.reflectDirection = direction;
        st.reflections++;
    }

    public static void markMirrorFailed(Entity projectile) {
        ShotState.of(projectile.getId()).mirrorFailed = true;
    }

    public static boolean willBillByExplosion(ServerLevel level, Entity projectile, com.en001.bulwark.core.ProjectilePolicy.Shot shot) {
        ShotState st = ShotState.of(projectile.getId());
        if (st.reflectIn != null) {
            return false;
        }
        com.en001.bulwark.core.ProjectilePolicy.Outcome o = outcome(level, st, shot);
        return shot.canDetonate() && (o == com.en001.bulwark.core.ProjectilePolicy.Outcome.IMPACT
                || o == com.en001.bulwark.core.ProjectilePolicy.Outcome.DETONATE);
    }

    private static com.en001.bulwark.core.ProjectilePolicy.Outcome outcome(ServerLevel level, ShotState st,
                                                                         com.en001.bulwark.core.ProjectilePolicy.Shot shot) {
        double roll = st.roll(level.getGameTime(), level.random::nextDouble);
        return com.en001.bulwark.core.ProjectilePolicy.afterBlocked(shot, st.mirrorFailed,
                com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.PROJECTILE_BOUNCE_STRENGTH),
                com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.SHELL_BOUNCE_CHANCE), roll, st.bounces,
                com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.PROJECTILE_MAX_BOUNCES));
    }

    private static void softBounce(ServerLevel level, BlockPos core, Entity projectile, ShotState st, boolean canGlance) {
        double strength = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.PROJECTILE_BOUNCE_STRENGTH);
        Vec3 v = projectile.getDeltaMovement();
        if (strength <= 0) {
            CannonShells.dropAtShield(level, projectile, projectile.position());
            spent(level, core, projectile, st);
            return;
        }
        double power = 1.0;
        CoreAssembly deflectField = null;
        BlockEntity coreEntity = level.getBlockEntity(core);
        Vec3 surface = coreEntity == null ? Vec3.ZERO : com.en001.bulwark.util.WorldPos.shieldVelocity(coreEntity, st.impactHit != null ? st.impactHit : projectile.position());
        v = v.subtract(surface);
        if (coreEntity instanceof BulwarkCoreHolder holder && holder.bulwark$assembly().runsImpacts()) {
            CoreAssembly a = holder.bulwark$assembly();
            power = a.repelPower();
            a.chargeRepel(com.en001.bulwark.core.PassageConfig.repelFc() * strength * v.length());
            var type = a.shape().def();
            if (canGlance && type != null && type.deflectCos() > 0 && st.approachVelocity != null && st.impactHit != null) {
                Vec3 glance = com.en001.bulwark.core.ProjectilePolicy.glancingVelocity(
                        st.approachVelocity.subtract(surface), st.impactNormal, type.deflectCos());
                if (glance != null) {
                    placeAt(projectile, st.impactHit.add(st.impactNormal.normalize().scale(0.35)));
                    v = glance;
                    deflectField = a;
                    com.en001.bulwark.core.FieldMetrics.inc("projectile:glance");
                }
            }
        }
        Vec3 bounced = v.scale(strength * power);
        projectile.setDeltaMovement(bounced.add(surface));
        projectile.hasImpulse = true;
        projectile.hurtMarked = true;
        st.bounces++;
        st.bounced(core, level.getGameTime() + BOUNCE_GRACE_TICKS);
        if (deflectField != null && bounced.lengthSqr() > 1.0e-6) {
            deflectField.deflectionApplied(level, coreEntity, st.impactHit, bounced);
        }
    }

    static boolean recentlyBounced(Entity projectile, BlockPos core) {
        if (!(projectile.level() instanceof ServerLevel level)) {
            return false;
        }
        ShotState st = ShotState.get(projectile.getId());
        return st != null && st.rollingOn(core, level.getGameTime());
    }

    private static void spent(ServerLevel level, BlockPos core, Entity projectile, ShotState st) {
        if (!projectile.isRemoved()) {
            st.spent = true;
            st.bounced(core, level.getGameTime() + BOUNCE_GRACE_TICKS);
        }
    }

    static boolean holdsAgain(ServerLevel level, Entity projectile, BlockPos core, double speed) {
        if (!(speed < ShotSweep.SPENT_SPEED) || !recentlyBounced(projectile, core)) {
            return false;
        }
        ShotState st = ShotState.of(projectile.getId());
        if (!(speed < ShotSweep.RESTING_SPEED) && !st.spent) {
            return false;
        }
        st.bounced(core, level.getGameTime() + BOUNCE_GRACE_TICKS);
        return true;
    }

    public static void clearRecentBounces() {
        ShotState.clear();
    }


    static com.en001.bulwark.core.ProjectilePolicy.OwnerClass ownerClass(Entity owner, ServerLevel level) {
        if (owner instanceof net.minecraft.world.entity.player.Player p && p.isAlive() && p.level() == level) {
            return com.en001.bulwark.core.ProjectilePolicy.OwnerClass.PLAYER;
        }
        if (owner instanceof LivingEntity l && l.isAlive() && l.level() == level) {
            return com.en001.bulwark.core.ProjectilePolicy.OwnerClass.MOB;
        }
        return com.en001.bulwark.core.ProjectilePolicy.OwnerClass.OTHER;
    }

    static Vec3 mirrorDirection(Vec3 incoming, Vec3 livingOwnerEye, Vec3 projectilePosition) {
        Vec3 reverse = incoming.reverse();
        if (livingOwnerEye != null && projectilePosition != null) {
            Vec3 toOwner = livingOwnerEye.subtract(projectilePosition);
            if (toOwner.lengthSqr() > 1.0e-4 && toOwner.dot(reverse) > 0) {
                return toOwner;
            }
        }
        return reverse;
    }

    static Vec3 mirrorVelocity(Vec3 incoming, Vec3 direction) {
        double length = direction.length();
        double speed = incoming.length() * 0.95;
        return length > 0 && Double.isFinite(length) && speed > 0 && Double.isFinite(speed)
                ? direction.scale(speed / length) : Vec3.ZERO;
    }

    public static void afterProjectileImpact(ServerLevel level, BlockPos core, Entity projectile, com.en001.bulwark.field.ShotResult result) {
        try {
            ShotState st = ShotState.get(projectile.getId());
            boolean blocked = result == com.en001.bulwark.field.ShotResult.BLOCKED;
            if (st != null && (st.reflectIn != null || st.mirrorFailed)) {
                traceMirror(level, core, projectile, "base-result",
                        "result={} blocked={} removed={} reflectArmed={} mirrorFailed={} impactHit={} impactNormal={} incoming={}",
                        resultName(result), blocked, projectile.isRemoved(), st.reflectIn != null, st.mirrorFailed,
                        st.impactHit, st.impactNormal, st.reflectIn);
            }
            if (!blocked || projectile.isRemoved()) {
                if (CannonShells.isCannon(projectile)) {
                    CannonShells.trace(level, projectile, "not-blocked", "result=" + resultName(result) + " removed=" + projectile.isRemoved());
                }
                if (st != null) {
                    if (st.reflectIn != null || st.mirrorFailed) {
                        traceMirror(level, core, projectile, "reflection-cancelled",
                                "result={} removed={} reflectArmed={} mirrorFailed={} reason={}", resultName(result), projectile.isRemoved(),
                                st.reflectIn != null, st.mirrorFailed,
                                projectile.isRemoved() ? "projectile-removed" : "base-did-not-block");
                    }
                    st.endImpact();
                }
                return;
            }
            if (st != null && st.turnedBack) {
                st.endImpact();
                softBounce(level, core, projectile, st, false);
                return;
            }
            if (st != null && st.reflectIn != null) {
                Vec3 in = st.reflectIn;
                Vec3 before = projectile.position();
                Vec3 returnPoint = CannonShells.bouncePoint(st.impactHit, st.impactVel, st.impactNormal);
                placeAt(projectile, returnPoint);
                traceMirror(level, core, projectile, "clear-shell",
                        "before={} returnPoint={} velocityBefore={}", before, returnPoint, projectile.getDeltaMovement());
                reflect(level, core, projectile, in, st);
                traceMirror(level, core, projectile, "reflection-confirmed",
                        "position={} outgoing={} reflections={}", projectile.position(), projectile.getDeltaMovement(), st.reflections);
                st.endImpact();
                return;
            }
            ShotState s = st != null ? st : ShotState.of(projectile.getId());
            com.en001.bulwark.core.ProjectilePolicy.Shot shot = CannonShells.shot(projectile);
            com.en001.bulwark.core.ProjectilePolicy.Outcome out = outcome(level, s, shot);
            Vec3 at = CannonShells.impactPoint(projectile, s);
            if (s.mirrorFailed) {
                traceMirror(level, core, projectile, "fallback",
                        "outcome={} detonate={} impactPoint={} bounces={}", out, shot.canDetonate(), at, s.bounces);
            }
            if (CannonShells.isCannon(projectile)) {
                CannonShells.trace(level, projectile, "blocked", "outcome=" + out + " explosive=" + shot.canDetonate() + " at=" + at);
            }
            if (out == com.en001.bulwark.core.ProjectilePolicy.Outcome.BOUNCE) {
                softBounce(level, core, projectile, s, !shot.canDetonate());
                s.endImpact();
                return;
            }
            s.endImpact();
            switch (out) {
                case DETONATE -> {
                    if (!CannonShells.detonate(level, projectile, at)) {
                        CannonShells.stop(level, projectile, at);
                    }
                }
                case STOP -> CannonShells.stop(level, projectile, at);
                case DROP -> CannonShells.dropAtShield(level, projectile, at);
                case IMPACT -> {
                    if (!CannonShells.impact(level, projectile, at)) {
                        CannonShells.stop(level, projectile, at);
                    }
                }
                case BOUNCE, NONE -> {
                }
            }
            spent(level, core, projectile, s);
            BlockEntity coreEntity = level.getBlockEntity(core);
            if (!projectile.isRemoved() && out != com.en001.bulwark.core.ProjectilePolicy.Outcome.NONE && coreEntity != null) {
                projectile.setDeltaMovement(projectile.getDeltaMovement().add(com.en001.bulwark.util.WorldPos.shieldVelocity(coreEntity, at)));
            }
            if (projectile.isRemoved()) {
                ShotState.forget(projectile.getId());
            }
        } catch (Throwable t) {
            warnOnce(t);
        }
    }

    public static void afterDiscardingImpact(ServerLevel level, BlockPos core, Entity projectile, com.en001.bulwark.field.ShotResult result) {
        try {
            ShotState st = ShotState.get(projectile.getId());
            boolean blocked = result == com.en001.bulwark.field.ShotResult.BLOCKED;
            if (st != null && st.mirrorFailed) {
                traceMirror(level, core, projectile, "discarding-fallback",
                        "result={} blocked={} impactHit={} impactNormal={}", resultName(result), blocked, st.impactHit, st.impactNormal);
            }
            if (blocked && st != null && st.discardingReflectTick == level.getGameTime() && core.equals(st.discardingReflectCore)) {
                st.discardingReflectTick = Long.MIN_VALUE;
                st.discardingReflectCore = null;
                return;
            }
            if (blocked && CannonShells.canDetonate(projectile) && CannonShells.enabled()) {
                CannonShells.detonate(level, projectile, CannonShells.impactPoint(projectile, st));
            }
            if (st != null) {
                st.endImpact();
            }
        } catch (Throwable t) {
            warnOnce(t);
        }
    }

    public static boolean canPreserveDiscardingProjectile() {
        return true;
    }

    public static boolean reflectDiscarding(ServerLevel level, BlockPos core, Entity projectile) {
        ShotState st = ShotState.get(projectile.getId());
        if (st == null || st.reflectIn == null) {
            return false;
        }
        Vec3 incoming = st.reflectIn;
        Vec3 returnPoint = CannonShells.bouncePoint(st.impactHit, st.impactVel, st.impactNormal);
        st.discardingReflectTick = level.getGameTime();
        st.discardingReflectCore = core;
        placeAt(projectile, returnPoint);
        traceMirror(level, core, projectile, "clear-discarding-shell",
                "returnPoint={} velocityBefore={}", returnPoint, projectile.getDeltaMovement());
        reflect(level, core, projectile, incoming, st);
        traceMirror(level, core, projectile, "reflection-confirmed",
                "position={} outgoing={} reflections={}", projectile.position(), projectile.getDeltaMovement(), st.reflections);
        st.endImpact();
        return true;
    }

    static Vec3 reflectionDirection(Vec3 contact, Vec3 outgoing, Vec3 surface, java.util.function.UnaryOperator<Vec3> toPlot,
                                    Vec3 fallback) {
        Vec3 relative = outgoing.subtract(surface);
        if (!Double.isFinite(relative.lengthSqr()) || relative.lengthSqr() < 1.0e-8) {
            return fallback;
        }
        Vec3 local = toPlot.apply(contact.add(relative.normalize())).subtract(toPlot.apply(contact));
        return Double.isFinite(local.lengthSqr()) && local.lengthSqr() > 1.0e-8 ? local.normalize() : fallback;
    }

    private static void reflect(ServerLevel level, BlockPos core, Entity projectile, Vec3 in, ShotState st) {
        Vec3 ownerEye = null;
        if (projectile instanceof net.minecraft.world.entity.projectile.Projectile p
                && ownerClass(p.getOwner(), level) != com.en001.bulwark.core.ProjectilePolicy.OwnerClass.OTHER) {
            ownerEye = p.getOwner().getEyePosition();
        }
        Vec3 dir = mirrorDirection(in, ownerEye, projectile.position());
        if (st.lastNormal != null && dir.dot(st.lastNormal) < 0) {
            dir = in.reverse();
        }
        Vec3 outgoing = mirrorVelocity(in, dir);
        projectile.setDeltaMovement(outgoing);
        if (outgoing.lengthSqr() > 0 && CannonShells.steer(projectile, dir.scale(1.0 / dir.length()))) {
            traceMirror(level, core, projectile, "steered", "heading={}", dir);
        }
        BlockEntity be = level.getBlockEntity(core);
        if (st.reflectType != null && be instanceof BulwarkCoreHolder holder) {
            Vec3 contact = st.impactHit != null ? st.impactHit : projectile.position();
            Vec3 direction = reflectionDirection(contact, projectile.getDeltaMovement(), WorldPos.shieldVelocity(be, contact),
                    p -> WorldPos.toPlot(be, p), st.reflectDirection);
            holder.bulwark$assembly().mirrorReflectionApplied(level, be, st.reflectType, st.reflectDamage,
                    st.reflectLocal, direction);
        }
        projectile.level().playSound(null, projectile.getX(), projectile.getY(), projectile.getZ(),
                com.en001.bulwark.registry.BulwarkSounds.FIELD_REFLECT.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.6f, 1.0f);
        projectile.hasImpulse = true;
        projectile.hurtMarked = true;
        st.bounced(core, level.getGameTime() + BOUNCE_GRACE_TICKS);
        traceMirror(level, core, projectile, "velocity-set",
                "incoming={} ownerEye={} direction={} outgoing={} speed={}", in, ownerEye, dir, projectile.getDeltaMovement(), outgoing.length());
    }

    private static void placeAt(Entity projectile, Vec3 point) {
        if (point == null) {
            return;
        }
        projectile.setPos(point.x, point.y, point.z);
        projectile.xOld = point.x;
        projectile.yOld = point.y;
        projectile.zOld = point.z;
    }

    private static String resultName(com.en001.bulwark.field.ShotResult result) {
        return String.valueOf(result);
    }

    private static void traceMirror(ServerLevel level, BlockPos core, Entity projectile, String phase,
                                    String details, Object... values) {
        com.en001.bulwark.core.FieldMetrics.inc("mirror:" + phase);
        if (!BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE)) {
            return;
        }
        Object[] args = new Object[7 + values.length];
        args[0] = level.getGameTime();
        args[1] = core.toShortString();
        args[2] = projectile.getId();
        args[3] = projectile.getType();
        args[4] = phase;
        args[5] = projectile.position();
        args[6] = projectile.getDeltaMovement();
        System.arraycopy(values, 0, args, 7, values.length);
        Bulwark.LOG.info("[Bulwark mirror-trace] tick={} core={} entity={} type={} phase={} pos={} velocity={} " + details, args);
    }


    public static void warnOnce(Throwable t) {
        String key = warnKey(t);
        if (WARNED.size() < 32 && WARNED.add(key)) {
            Bulwark.LOG.error("[Bulwark] Hook error at {} (this place is not logged again); the game continues", key, t);
        }
    }

    public static void warnOnce(String hook, String message, Throwable t) {
        if (COMPAT_WARNED.add(hook)) {
            Bulwark.LOG.warn("[Bulwark] {} (this integration warning is not repeated)", message, t);
        }
    }

    static String warnKey(Throwable t) {
        String where = "?";
        for (StackTraceElement e : t.getStackTrace()) {
            if (e.getClassName().startsWith("com.en001.bulwark.")) {
                String c = e.getClassName();
                where = c.substring(c.lastIndexOf('.') + 1) + "." + e.getMethodName() + ":" + e.getLineNumber();
                break;
            }
        }
        return where + " " + t.getClass().getSimpleName();
    }
}
