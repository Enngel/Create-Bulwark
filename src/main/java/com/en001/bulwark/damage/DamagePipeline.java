package com.en001.bulwark.damage;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.core.BulwarkMath;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class DamagePipeline {
    public record Hit(String typeId, double damage, double heatPer10, int regenDelayTicks, double panelScale) {
        public Hit(String typeId, double damage, double heatPer10, int regenDelayTicks) {
            this(typeId, damage, heatPer10, regenDelayTicks, 1.0);
        }
    }

    public record BeamScale(double heat, double panel, boolean thermalShielding) {
        public static final BeamScale NONE = new BeamScale(1.0, 1.0);

        public BeamScale(double heat, double panel) {
            this(heat, panel, false);
        }

        public BeamScale {
            heat = Double.isFinite(heat) ? Math.max(0.0, heat) : 1.0;
            panel = Double.isFinite(panel) ? Math.max(0.0, panel) : 1.0;
        }
    }

    private DamagePipeline() {
    }

    public static Hit forProjectile(Entity projectile, Vec3 normal) {
        return forProjectile(projectile, normal, Vec3.ZERO);
    }

    public static Hit forProjectile(Entity projectile, Vec3 normal, Vec3 fieldVelocity) {
        Vec3 v = projectile.getDeltaMovement();
        double speed = contactSpeed(v, fieldVelocity);
        ProfileManager.Profile p = ProfileManager.resolve(projectile);
        double base;
        String type;
        if (p != null) {
            base = p.damageAt(speed);
            type = p.type();
        } else {
            double mass = Math.max(0.05, projectile.getBbWidth() * projectile.getBbWidth() * projectile.getBbHeight() * 4.0);
            base = BulwarkMath.kineticDamage(BulwarkConfig.get(BulwarkConfig.DEFAULT_K), mass, speed,
                    BulwarkConfig.get(BulwarkConfig.DEFAULT_MIN_DAMAGE), BulwarkConfig.get(BulwarkConfig.DEFAULT_MAX_DAMAGE));
            type = ProfileManager.KINETIC;
        }
        ProfileManager.DamageTypeDef t = ProfileManager.type(type);
        double angle = contactAngle(v, fieldVelocity, normal, BulwarkConfig.get(BulwarkConfig.ANGLE_MIN));
        if (p != null) {
            return new Hit(type, base * t.integrity() * angle, t.heatPer10() * p.heatScale(),
                    Math.max(t.regenDelayTicks(), p.regenDelayTicks()), p.panelScale());
        }
        return new Hit(type, base * t.integrity() * angle, t.heatPer10(), t.regenDelayTicks());
    }

    public static Hit forOwnShot(Entity projectile, Vec3 fieldVelocity) {
        return forProjectile(projectile, null, fieldVelocity == null ? Vec3.ZERO : fieldVelocity);
    }

    static double contactSpeed(Vec3 projectileVelocity, Vec3 fieldVelocity) {
        return projectileVelocity.distanceTo(fieldVelocity);
    }

    static double contactAngle(Vec3 projectile, Vec3 field, Vec3 normal, double minimum) {
        return normal == null ? 1.0 : BulwarkMath.angleFactor(projectile.x - field.x, projectile.y - field.y,
                projectile.z - field.z, normal.x, normal.y, normal.z, minimum);
    }

    public static Hit forBeam(String typeId, double damage) {
        return forBeam(typeId, damage, BeamScale.NONE);
    }

    public static Hit forBeam(String typeId, double damage, BeamScale scale) {
        ProfileManager.DamageTypeDef t = ProfileManager.type(typeId);
        return new Hit(typeId, Math.max(0, damage) * t.integrity(), t.heatPer10() * scale.heat(), t.regenDelayTicks(),
                scale.panel());
    }

    public static Hit forExplosion(float radius) {
        return forExplosion(radius, 0);
    }

    public static Hit forExplosion(float radius, double distanceToShell) {
        ProfileManager.DamageTypeDef t = ProfileManager.type(ProfileManager.EXPLOSIVE);
        double raw = BulwarkConfig.get(BulwarkConfig.EXPLOSION_PER_RADIUS2) * radius * radius;
        double dmg = blastDamage(raw, radius, distanceToShell);
        return new Hit(ProfileManager.EXPLOSIVE, dmg * t.integrity(), t.heatPer10(), t.regenDelayTicks());
    }

    public static Hit forContainment(float radius) {
        Hit hit = forExplosion(radius);
        return new Hit(hit.typeId(), hit.damage() * 2.0, hit.heatPer10(), hit.regenDelayTicks());
    }

    public static double blastDamage(double raw, double radius, double distance) {
        if (!(radius > 0) || !Double.isFinite(distance) || distance > radius * 2.0) {
            return 0;
        }
        double r = Math.max(1.0, radius);
        double ratio = Math.max(0.0, distance) / r;
        if (ratio <= 0.25) {
            return Math.max(0.0, raw);
        }
        if (ratio >= 0.75) {
            return Math.max(0.0, raw) * 0.25;
        }
        double falloff = 1.0 - ((ratio - 0.25) / 0.50) * 0.75;
        return Math.max(0.0, raw) * falloff;
    }
}
