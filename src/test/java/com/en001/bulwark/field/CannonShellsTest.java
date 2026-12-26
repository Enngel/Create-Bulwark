package com.en001.bulwark.field;

import org.junit.jupiter.api.Test;
import net.minecraft.world.phys.Vec3;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CannonShellsTest {
    @Test
    void repelIsAProbabilityAndZeroAlwaysDetonates() {
        assertFalse(CannonShells.shouldBounce(0.0, 0.0));
        assertFalse(CannonShells.shouldBounce(0.49, 0.0));
        assertTrue(CannonShells.shouldBounce(0.49, 0.50));
        assertFalse(CannonShells.shouldBounce(0.50, 0.50));
        assertTrue(CannonShells.shouldBounce(0.99, 1.0));
    }

    @Test
    void repelIsClampedToValidRange() {
        assertFalse(CannonShells.shouldBounce(0.5, -1.0));
        assertFalse(CannonShells.shouldBounce(0.5, Double.NaN));
        assertTrue(CannonShells.shouldBounce(0.5, 1.0));
    }

    @Test
    void mirrorTargetsLivingOwnerOnlyWhenItIsOnTheIncomingSide() {
        Vec3 incoming = new Vec3(1, 0, 0);
        Vec3 rackFallback = ImpactHooks.mirrorDirection(incoming, null, new Vec3(4, 0, 0));
        assertEquals(-1.0, rackFallback.x, 1e-9);
        assertEquals(0.0, rackFallback.y, 1e-9);
        assertEquals(0.0, rackFallback.z, 1e-9);

        Vec3 ownerOnApproachSide = ImpactHooks.mirrorDirection(incoming, new Vec3(3, 0, 0), new Vec3(4, 0, 0));
        assertEquals(-1.0, ownerOnApproachSide.x, 1e-9);

        Vec3 ownerBehindField = ImpactHooks.mirrorDirection(incoming, new Vec3(5, 0, 0), new Vec3(4, 0, 0));
        assertEquals(-1.0, ownerBehindField.x, 1e-9);
    }

    @Test
    void detonationPointUsesTheOutwardShellNormal() {
        Vec3 point = CannonShells.approachSidePoint(new Vec3(4, 5, 6), new Vec3(1, 0, 0), new Vec3(0, 0, 2));
        assertEquals(4.0, point.x, 1e-9);
        assertEquals(5.0, point.y, 1e-9);
        assertEquals(6.75, point.z, 1e-9);
    }

    @Test
    void detonationPointStaysOnTheSideTheShotCameFrom() {
        Vec3 normal = new Vec3(0, 0, 1);
        Vec3 comingIn = CannonShells.approachSidePoint(new Vec3(4, 5, 6), new Vec3(0, 0, -3), normal);
        Vec3 goingOut = CannonShells.approachSidePoint(new Vec3(4, 5, 6), new Vec3(0, 0, 3), normal);
        Vec3 unpaidOwnShot = CannonShells.approachSidePoint(new Vec3(4, 5, 6), new Vec3(0, 0, 3), normal.scale(-1));
        assertEquals(6.75, comingIn.z, 1e-9, "a shot coming in stops outside");
        assertEquals(5.25, goingOut.z, 1e-9, "a hostile shot from inside stops inside");
        assertEquals(5.25, unpaidOwnShot.z, 1e-9, "an own shot that could not pay stops inside");
        assertEquals(new Vec3(4, 5, 6), CannonShells.approachSidePoint(new Vec3(4, 5, 6), null, null));
    }

    @Test
    void reflectedProjectileIsMovedBackToTheSideItHitFrom() {
        Vec3 incoming = CannonShells.bouncePoint(new Vec3(4, 5, 6), new Vec3(0, 0, -2), new Vec3(0, 0, 1));
        Vec3 outgoing = CannonShells.bouncePoint(new Vec3(4, 5, 6), new Vec3(0, 0, 2), new Vec3(0, 0, 1));
        assertEquals(6.35, incoming.z, 1e-9, "incoming shot returns to the outside");
        assertEquals(5.65, outgoing.z, 1e-9, "outgoing shot returns to the inside");
    }

    @Test
    void discardingProjectilesCanBePreservedByTheBaseResultContract() {
        assertTrue(ImpactHooks.canPreserveDiscardingProjectile(),
                "the supported Shield Generators contract must expose BLOCKED for a paid Mirror reflection");
    }

    static final class FakeMissile {
        Vec3 heading = new Vec3(1, 0, 0);
        final java.util.Set<java.util.UUID> friendlyShips = new java.util.HashSet<>(java.util.List.of(java.util.UUID.randomUUID()));
    }

    static final class PlainShot {
        Vec3 velocity = new Vec3(1, 0, 0);
    }

    @Test
    void aReflectedMissileThrustsAlongTheNewCourseAndMayHitItsLauncher() {
        FakeMissile m = new FakeMissile();
        assertTrue(CannonShells.steer(m, new Vec3(-2, 0, 0)));
        assertEquals(-1.0, m.heading.x, 1e-9);
        assertEquals(0.0, m.heading.y, 1e-9);
        assertTrue(m.friendlyShips.isEmpty());
        PlainShot p = new PlainShot();
        assertFalse(CannonShells.steer(p, new Vec3(-1, 0, 0)));
        assertEquals(1.0, p.velocity.x, 1e-9);
        assertFalse(CannonShells.steer(m, Vec3.ZERO));
    }
}
