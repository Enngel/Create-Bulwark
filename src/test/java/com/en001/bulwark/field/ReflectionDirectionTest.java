package com.en001.bulwark.field;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReflectionDirectionTest {
    private static final Vec3 CONTACT = new Vec3(420, 20, -96);
    private static final Vec3 GUESS = new Vec3(-1, 0, 0);

    @Test
    void mirrorsDoNotAccelerateSlowOrStoppedShots() {
        for (double speed : new double[]{0, 1e-8, 0.01, 0.349, 0.35, 7}) {
            Vec3 incoming = new Vec3(speed, 0, 0);
            Vec3 reverse = ImpactHooks.mirrorDirection(incoming, null, CONTACT);
            Vec3 aimed = ImpactHooks.mirrorDirection(incoming, CONTACT.add(-3, 4, 0), CONTACT);
            assertEquals(-0.95 * speed, ImpactHooks.mirrorVelocity(incoming, reverse).x, 1e-12);
            assertEquals(0.95 * speed, ImpactHooks.mirrorVelocity(incoming, aimed).length(), 1e-12);
        }
    }

    @Test
    void theOwnerCanBeOffTheIncomingLine() {
        Vec3 aimed = ImpactHooks.mirrorDirection(new Vec3(2, 0, 0), CONTACT.add(-3, 4, 0), CONTACT);
        Vec3 direction = ImpactHooks.reflectionDirection(CONTACT, aimed, Vec3.ZERO, p -> p, GUESS);
        assertEquals(-0.6, direction.x, 1e-10);
        assertEquals(0.8, direction.y, 1e-10);
    }

    @Test
    void movingRotatedShipSubtractsSurfaceMotionBeforeConvertingToPlot() {
        Vec3 direction = ImpactHooks.reflectionDirection(CONTACT, new Vec3(1, 0, 2), new Vec3(1, 0, 0),
                p -> new Vec3(10000 + p.z, p.y, -20000 - p.x), GUESS);
        assertEquals(1, direction.x, 1e-10);
        assertEquals(0, direction.z, 1e-10);
    }

    @Test
    void stationaryOrInvalidTransformKeepsTheArmedFallback() {
        assertSame(GUESS, ImpactHooks.reflectionDirection(CONTACT, GUESS, GUESS, p -> p, GUESS));
        assertSame(GUESS, ImpactHooks.reflectionDirection(CONTACT, GUESS, Vec3.ZERO, p -> Vec3.ZERO, GUESS));
    }
}
