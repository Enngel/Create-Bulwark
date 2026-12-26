package com.en001.bulwark.field;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.ProjectilePolicy;
import com.en001.bulwark.damage.ProfileManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;

public final class CannonShells {
    private static final String CBC_PROJECTILE = "rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile";

    private static final ClassValue<Boolean> IS_CANNON = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                if (CBC_PROJECTILE.equals(c.getName())) {
                    return true;
                }
            }
            return false;
        }
    };

    private static final ClassValue<Method> DETONATE = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                for (Method m : c.getDeclaredMethods()) {
                    if (!m.getName().equals("detonate")) {
                        continue;
                    }
                    if (java.lang.reflect.Modifier.isAbstract(m.getModifiers())) {
                        continue;
                    }
                    Class<?>[] p = m.getParameterTypes();
                    boolean known = (p.length == 1 && p[0] == Position.class)
                            || (p.length == 2 && p[0] == ServerLevel.class && p[1] == Vec3.class)
                            || (p.length == 3 && p[0] == ServerLevel.class && p[1] == Vec3.class && p[2] == boolean.class);
                    if (known) {
                        try {
                            m.setAccessible(true);
                            return m;
                        } catch (Throwable t) {
                            return null;
                        }
                    }
                }
            }
            return null;
        }
    };

    private static final ClassValue<java.lang.reflect.Field> FUZE = new ClassValue<>() {
        @Override
        protected java.lang.reflect.Field computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (f.getName().equals("fuze") && f.getType() == net.minecraft.world.item.ItemStack.class
                            && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                        try {
                            f.setAccessible(true);
                            return f;
                        } catch (Throwable t) {
                            return null;
                        }
                    }
                }
            }
            return null;
        }
    };

    private CannonShells() {
    }

    public static boolean unfuzed(Entity e) {
        java.lang.reflect.Field f = e == null ? null : FUZE.get(e.getClass());
        if (f == null) {
            return false;
        }
        try {
            Object v = f.get(e);
            return !(v instanceof net.minecraft.world.item.ItemStack s) || s.isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    static String fuzeId(Entity e) {
        java.lang.reflect.Field f = e == null ? null : FUZE.get(e.getClass());
        if (f == null) {
            return "-";
        }
        try {
            Object v = f.get(e);
            return v instanceof net.minecraft.world.item.ItemStack s && !s.isEmpty()
                    ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString() : "none";
        } catch (Throwable t) {
            return "?";
        }
    }

    static void trace(ServerLevel level, Entity e, String step, String details) {
        com.en001.bulwark.core.FieldMetrics.inc("shell:" + step);
        if (e != null && BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE)) {
            com.en001.bulwark.Bulwark.LOG.info("[Bulwark shell-trace] tick={} entity={} type={} fuze={} step={} pos={} vel={} {}",
                    level.getGameTime(), e.getId(), net.minecraft.world.entity.EntityType.getKey(e.getType()), fuzeId(e), step,
                    e.position(), e.getDeltaMovement(), details);
        }
    }

    public static boolean isCannon(Entity e) {
        return e != null && IS_CANNON.get(e.getClass());
    }

    public static boolean canDetonate(Entity e) {
        if (e == null || unfuzed(e)) {
            return false;
        }
        if (DETONATE.get(e.getClass()) != null) {
            return true;
        }
        ProfileManager.Profile p = ProfileManager.resolve(e);
        return p != null && ProfileManager.EXPLOSIVE.equals(p.type());
    }

    static float blastPower(Entity e) {
        ProfileManager.Profile p = e == null ? null : ProfileManager.resolve(e);
        double dmg = p == null ? 60 : p.damage();
        return (float) Math.max(1.5, Math.min(8.0, Math.sqrt(Math.max(0, dmg) / 20.0)));
    }

    public static boolean shouldBounce(double roll, double chance) {
        double r = Math.max(0.0, Math.min(1.0, Double.isFinite(chance) ? chance : 0.0));
        double q = Math.max(0.0, Math.min(1.0, Double.isFinite(roll) ? roll : 1.0));
        return r > 0.0 && q < r;
    }

    public static ProjectilePolicy.Shot shot(Entity e) {
        ProfileManager.Profile p = e == null ? null : ProfileManager.resolve(e);
        boolean cannon = isCannon(e);
        ProjectilePolicy.OnShield on = p != null && p.onShield() != null ? ProjectilePolicy.OnShield.parse(p.onShield()) : null;
        if (on == null) {
            on = ProjectilePolicy.defaultFor(cannon);
        }
        if (!enabled() && (on == ProjectilePolicy.OnShield.DETONATE || on == ProjectilePolicy.OnShield.STOP)) {
            on = ProjectilePolicy.OnShield.BOUNCE;
        }
        int max = BulwarkConfig.get(BulwarkConfig.MIRROR_MAX_REFLECTIONS);
        if (p != null && p.maxReflections() >= 0) {
            max = Math.min(max, p.maxReflections());
        }
        return new ProjectilePolicy.Shot(on, max, canDetonate(e));
    }

    public static void note(ServerLevel level, Entity projectile, Vec3 worldHit, Vec3 normal, BlockPos core) {
        if (projectile == null) {
            return;
        }
        Vec3 v = projectile.getDeltaMovement();
        ShotState st = ShotState.of(projectile.getId());
        st.impactHit = worldHit != null ? worldHit : projectile.position();
        st.impactVel = v;
        st.impactNormal = normal;
        st.lastNormal = outward(normal, v);
        st.impactCore = core;
        st.impactTick = level.getGameTime();
    }

    static Vec3 impactPoint(Entity projectile, ShotState st) {
        if (st == null || st.impactHit == null) {
            return projectile.position();
        }
        return approachSidePoint(st.impactHit, st.impactVel, st.impactNormal);
    }

    static Vec3 outward(Vec3 normal, Vec3 velocity) {
        if (normal == null || normal.lengthSqr() < 1.0e-6) {
            return velocity != null && velocity.lengthSqr() > 1.0e-6 ? velocity.normalize().reverse() : null;
        }
        Vec3 n = normal.normalize();
        return velocity != null && velocity.dot(n) > 0 ? n.reverse() : n;
    }

    static Vec3 approachSidePoint(Vec3 worldHit, Vec3 velocity, Vec3 normal) {
        Vec3 n = outward(normal, velocity);
        return n == null ? worldHit : worldHit.add(n.scale(0.75));
    }

    private static final ClassValue<java.lang.reflect.Field> HEADING = new ClassValue<>() {
        @Override
        protected java.lang.reflect.Field computeValue(Class<?> type) {
            return declaredField(type, "heading", Vec3.class);
        }
    };

    private static final ClassValue<java.lang.reflect.Field> FRIENDLY_SHIPS = new ClassValue<>() {
        @Override
        protected java.lang.reflect.Field computeValue(Class<?> type) {
            return declaredField(type, "friendlyShips", java.util.Set.class);
        }
    };

    private static java.lang.reflect.Field declaredField(Class<?> type, String name, Class<?> fieldType) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                if (f.getName().equals(name) && fieldType.isAssignableFrom(f.getType())
                        && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                    try {
                        f.setAccessible(true);
                        return f;
                    } catch (Throwable t) {
                        return null;
                    }
                }
            }
        }
        return null;
    }

    static boolean steer(Object e, Vec3 dir) {
        if (e == null || dir == null || dir.lengthSqr() < 1.0e-9) {
            return false;
        }
        boolean steered = false;
        java.lang.reflect.Field h = HEADING.get(e.getClass());
        if (h != null) {
            try {
                if (h.get(e) != null) {
                    h.set(e, dir.normalize());
                    steered = true;
                }
            } catch (Throwable t) {
                ImpactHooks.warnOnce(t);
            }
        }
        java.lang.reflect.Field fs = FRIENDLY_SHIPS.get(e.getClass());
        if (fs != null) {
            try {
                if (fs.get(e) instanceof java.util.Set<?> set) {
                    set.clear();
                }
            } catch (Throwable t) {
                ImpactHooks.warnOnce(t);
            }
        }
        return steered;
    }

    public static Vec3 bouncePoint(Vec3 worldHit, Vec3 velocity, Vec3 normal) {
        if (worldHit == null) {
            return null;
        }
        Vec3 n = normal != null && normal.lengthSqr() > 1.0e-6
                ? normal.normalize()
                : velocity != null && velocity.lengthSqr() > 1.0e-6 ? velocity.normalize().reverse() : Vec3.ZERO;
        if (velocity != null && velocity.dot(n) > 0) {
            n = n.reverse();
        }
        return worldHit.add(n.scale(0.35));
    }

    static boolean detonate(ServerLevel level, Entity projectile, Vec3 at) {
        if (!canDetonate(projectile)) {
            trace(level, projectile, "not-explosive", "at=" + at);
            return false;
        }
        trace(level, projectile, "detonate", "at=" + at);
        try {
            com.en001.bulwark.network.ShotCaughtPayload.announce(level, projectile, at);
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
        projectile.setPos(at.x, at.y, at.z);
        projectile.setDeltaMovement(Vec3.ZERO);
        Method det = projectile.isRemoved() ? null : DETONATE.get(projectile.getClass());
        boolean blew = false;
        if (det != null) {
            try {
                Class<?>[] p = det.getParameterTypes();
                if (p.length == 1) {
                    det.invoke(projectile, at);
                } else if (p.length == 2) {
                    det.invoke(projectile, level, at);
                } else {
                    det.invoke(projectile, level, at, false);
                }
                blew = true;
            } catch (Throwable t) {
                ImpactHooks.warnOnce(t);
                trace(level, projectile, "detonate-failed", "error=" + t);
            }
        }
        if (!blew) {
            trace(level, projectile, "fallback-explosion", "power=" + blastPower(projectile));
            level.explode(projectile, null, null, at.x, at.y, at.z, blastPower(projectile), false,
                    net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        }
        if (!projectile.isRemoved()) {
            projectile.discard();
        }
        return true;
    }

    private static final Method ON_HIT = findOnHit();

    private static Method findOnHit() {
        try {
            Method m = net.minecraft.world.entity.projectile.Projectile.class.getDeclaredMethod("onHit", net.minecraft.world.phys.HitResult.class);
            m.setAccessible(true);
            return m;
        } catch (Throwable t) {
            return null;
        }
    }

    static boolean impact(ServerLevel level, Entity projectile, Vec3 at) {
        if (!(projectile instanceof net.minecraft.world.entity.projectile.Projectile p) || ON_HIT == null || projectile.isRemoved()
                || at == null) {
            return false;
        }
        trace(level, projectile, "impact", "at=" + at);
        Vec3 v = projectile.getDeltaMovement();
        net.minecraft.core.Direction face = v.lengthSqr() > 1.0e-9
                ? net.minecraft.core.Direction.getNearest(-v.x, -v.y, -v.z) : net.minecraft.core.Direction.UP;
        projectile.setPos(at.x, at.y, at.z);
        projectile.setDeltaMovement(Vec3.ZERO);
        try {
            ON_HIT.invoke(p, new net.minecraft.world.phys.BlockHitResult(at, face, BlockPos.containing(at), false));
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
            trace(level, projectile, "impact-failed", "error=" + t);
            return false;
        }
        if (!projectile.isRemoved()) {
            projectile.discard();
        }
        return true;
    }

    static void stop(ServerLevel level, Entity projectile, Vec3 at) {
        trace(level, projectile, "stop", "at=" + at);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.3);
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6f, 1.6f);
        drop(projectile, at);
    }

    static void dropAtShield(ServerLevel level, Entity projectile, Vec3 at) {
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 4, 0.1, 0.1, 0.1, 0.01);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.15, 0.15, 0.15, 0.05);
        drop(projectile, at);
    }

    private static void drop(Entity projectile, Vec3 at) {
        if (projectile.isRemoved()) {
            return;
        }
        Vec3 v = projectile.getDeltaMovement();
        ShotState st = ShotState.get(projectile.getId());
        Vec3 n = st != null && st.lastNormal != null && st.lastNormal.lengthSqr() > 1.0e-6 ? st.lastNormal.normalize() : null;
        Vec3 out = n != null ? n.scale(0.35) : v.lengthSqr() > 1.0e-6 ? v.normalize().scale(-0.35) : Vec3.ZERO;
        projectile.setPos(at.x, at.y, at.z);
        projectile.setDeltaMovement(out.x, Math.min(out.y, 0.1) - 0.05, out.z);
        projectile.hasImpulse = true;
        projectile.hurtMarked = true;
    }

    public static boolean enabled() {
        return BulwarkConfig.get(BulwarkConfig.SHELLS_DETONATE_AT_FIELDS);
    }
}
