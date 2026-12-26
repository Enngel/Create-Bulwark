package com.en001.bulwark.core;

import net.minecraft.world.phys.Vec3;

import java.util.Locale;

public final class ProjectilePolicy {
    public enum OnShield {
        DETONATE, STOP, BOUNCE, PASS, IMPACT;

        public static OnShield parse(String s) {
            if (s == null) {
                return null;
            }
            return switch (s.trim().toLowerCase(Locale.ROOT)) {
                case "detonate" -> DETONATE;
                case "stop" -> STOP;
                case "bounce", "reflect" -> BOUNCE;
                case "pass" -> PASS;
                case "impact" -> IMPACT;
                default -> null;
            };
        }
    }

    public enum Outcome {
        DETONATE,
        STOP,
        BOUNCE,
        DROP,
        NONE,
        IMPACT
    }

    public enum OwnerClass {
        PLAYER,
        MOB,
        OTHER
    }

    public record Shot(OnShield onShield, int maxReflections, boolean canDetonate) {
        public Shot {
            onShield = onShield == null ? OnShield.BOUNCE : onShield;
            maxReflections = Math.max(0, maxReflections);
        }

        OnShield effective() {
            return onShield == OnShield.DETONATE && !canDetonate ? OnShield.STOP : onShield;
        }
    }

    private ProjectilePolicy() {
    }

    public static OnShield defaultFor(boolean cannonProjectile) {
        return cannonProjectile ? OnShield.DETONATE : OnShield.BOUNCE;
    }

    public static boolean mayReflect(Shot s, int reflectionsSoFar, int reflectionsThisTick, int perTickCap) {
        return s.onShield() != OnShield.PASS && reflectionsSoFar < s.maxReflections() && reflectionsThisTick < Math.max(0, perTickCap);
    }

    public static Outcome failClosed(Shot s) {
        return switch (s.effective()) {
            case DETONATE -> Outcome.DETONATE;
            case STOP -> Outcome.STOP;
            case BOUNCE -> Outcome.DROP;
            case PASS -> Outcome.NONE;
            case IMPACT -> Outcome.IMPACT;
        };
    }

    public static Outcome afterBlocked(Shot s, boolean mirrorFailed, double bounceStrength, double shellBounceChance, double roll,
                                       int bouncesSoFar, int maxBounces) {
        if (s.onShield() == OnShield.PASS) {
            return Outcome.NONE;
        }
        if (mirrorFailed || bouncesSoFar >= Math.max(0, maxBounces)) {
            return failClosed(s);
        }
        return switch (s.effective()) {
            case DETONATE, STOP, IMPACT -> clamp01(roll) < clamp01(shellBounceChance) && bounceStrength > 0 ? Outcome.BOUNCE : failClosed(s);
            case BOUNCE -> clamp01(bounceStrength) > 0 ? Outcome.BOUNCE : Outcome.DROP;
            case PASS -> Outcome.NONE;
        };
    }

    public static Vec3 glancingVelocity(Vec3 relative, Vec3 normal, double maxCos) {
        if (normal == null || !(maxCos > 0) || normal.lengthSqr() < 1e-8) {
            return null;
        }
        Vec3 n = normal.normalize();
        double approach = -relative.dot(n);
        if (!(approach > 0 && approach < relative.length() * maxCos)) {
            return null;
        }
        return relative.add(n.scale(approach * 1.25));
    }

    public static double mirrorPulseCost(double capacity, double damage, int n, double baseFraction, double refDamage,
                                         double growth, double minimumFraction) {
        return PulseModel.mirrorCost(capacity, damage, n, refDamage, baseFraction, growth, minimumFraction);
    }

    private static double clamp01(double v) {
        return Double.isFinite(v) ? Math.max(0, Math.min(1, v)) : 0;
    }
}
