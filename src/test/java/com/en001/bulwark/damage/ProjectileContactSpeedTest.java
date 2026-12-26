package com.en001.bulwark.damage;

import com.en001.bulwark.core.BulwarkMath;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectileContactSpeedTest {
    private static final Vec3 SHOT = new Vec3(-3, 0, 0);

    @Test
    void usesTheWorldVelocityOfTheContactPoint() {
        assertEquals(4, DamagePipeline.contactSpeed(SHOT, new Vec3(1, 0, 0)), 1e-9);
        assertEquals(2, DamagePipeline.contactSpeed(SHOT, new Vec3(-1, 0, 0)), 1e-9);
        assertEquals(Math.sqrt(10), DamagePipeline.contactSpeed(SHOT, new Vec3(0, 1, 0)), 1e-9);
        assertEquals(0, DamagePipeline.contactSpeed(SHOT, SHOT), 1e-9);
        assertEquals(SHOT.length(), DamagePipeline.contactSpeed(SHOT, Vec3.ZERO), 1e-9);
    }

    @Test
    void relativeMotionAffectsSpeedSensitiveDamageAndRespectsExistingProfileCaps() {
        ProfileManager.Profile scaled = new ProfileManager.Profile("test", 0, null, null, null,
                ProfileManager.KINETIC, 100, 3, 2, 0.5, 1.5);
        ProfileManager.Profile fixed = new ProfileManager.Profile("test", 0, null, null, null,
                ProfileManager.KINETIC, 100, 0, 0, 1, 1);
        double approaching = DamagePipeline.contactSpeed(SHOT, new Vec3(1, 0, 0));
        double retreating = DamagePipeline.contactSpeed(SHOT, new Vec3(-1, 0, 0));

        assertEquals(150, scaled.damageAt(approaching), 1e-9);
        assertEquals(50, scaled.damageAt(retreating), 1e-9);
        assertEquals(fixed.damageAt(approaching), fixed.damageAt(retreating), 1e-9);
        assertTrue(BulwarkMath.kineticDamage(1, 1, approaching, 0, 100)
                > BulwarkMath.kineticDamage(1, 1, retreating, 0, 100));
    }

    @Test
    void anOwnShotLeavingIsPricedWithoutAnExitAngleDiscount() {
        Vec3 normal = new Vec3(1, 0, 0);
        Vec3 grazing = new Vec3(0.05, 0, 3);
        assertEquals(0.25, DamagePipeline.contactAngle(grazing, Vec3.ZERO, normal, 0.25), 1e-9);
        assertEquals(1, DamagePipeline.contactAngle(grazing, Vec3.ZERO, null, 0.25), 1e-9);
        assertEquals(1, DamagePipeline.contactAngle(new Vec3(3, 0, 0), new Vec3(0, 0, 2), null, 0.25), 1e-9);
        Vec3 ship = new Vec3(2, 0, 0);
        assertEquals(DamagePipeline.contactSpeed(new Vec3(5, 0, 0), ship), DamagePipeline.contactSpeed(new Vec3(-1, 0, 0), ship), 1e-9);
    }

    @Test
    void lateralFieldMovementChangesTheImpactAngleInTheSurfaceFrame() {
        Vec3 normal = new Vec3(1, 0, 0);
        assertEquals(1, DamagePipeline.contactAngle(SHOT, Vec3.ZERO, normal, 0.25), 1e-9);
        assertEquals(0.6, DamagePipeline.contactAngle(SHOT, new Vec3(0, 4, 0), normal, 0.25), 1e-9);
        assertEquals(0.25, DamagePipeline.contactAngle(SHOT, new Vec3(-2.9, 4, 0), normal, 0.25), 1e-9);
    }
}
