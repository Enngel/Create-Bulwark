package com.en001.bulwark.field;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShotStateTest {
    @AfterEach
    void clear() {
        ShotState.clear();
    }

    @Test
    void evictsTheLeastRecentlyUsedAndKeepsTheShotInFlight() {
        ShotState inFlight = ShotState.of(-1);
        inFlight.reflections = 2;
        for (int i = 0; i < ShotState.CAPACITY + 500; i++) {
            ShotState.of(i);
            if (i % 100 == 0) {
                assertNotNull(ShotState.get(-1));
            }
        }
        assertEquals(ShotState.CAPACITY, ShotState.size());
        assertEquals(2, ShotState.get(-1).reflections, "the counter of the shot still in use survives");
        assertNull(ShotState.get(0), "the oldest untouched record went first");
    }

    @Test
    void oneRollPerShotAndTick() {
        ShotState s = ShotState.of(7);
        double[] next = {0.1, 0.9, 0.5};
        int[] i = {0};
        java.util.function.DoubleSupplier rng = () -> next[i[0]++];
        assertEquals(0.1, s.roll(100, rng));
        assertEquals(0.1, s.roll(100, rng), "asked again the same tick: the same roll");
        assertEquals(0.9, s.roll(101, rng));
        assertEquals(2, i[0]);
    }

    @Test
    void endingAnImpactKeepsTheCounters() {
        ShotState s = ShotState.of(3);
        s.reflections = 1;
        s.bounces = 2;
        s.mirrorFailed = true;
        s.turnedBack = true;
        s.endImpact();
        assertEquals(1, s.reflections);
        assertEquals(2, s.bounces);
        assertEquals(false, s.mirrorFailed);
        assertEquals(false, s.turnedBack);
    }

    @Test
    void rollingOnOneFieldDoesNotBypassAnotherFieldsPolicy() {
        ShotState shot = ShotState.of(8);
        shot.bounced(BlockPos.ZERO, 105);
        shot.endImpact();
        assertTrue(shot.rollingOn(BlockPos.ZERO, 105));
        assertFalse(shot.rollingOn(BlockPos.ZERO.above(), 105));
        assertFalse(shot.rollingOn(BlockPos.ZERO, 106));
    }

    @Test
    void aShotBetweenTwoFieldsRollsOnBoth() {
        ShotState shot = ShotState.of(9);
        shot.bounced(BlockPos.ZERO, 105);
        shot.bounced(BlockPos.ZERO.above(), 107);
        assertTrue(shot.rollingOn(BlockPos.ZERO, 105));
        assertTrue(shot.rollingOn(BlockPos.ZERO.above(), 107));
        assertFalse(shot.rollingOn(BlockPos.ZERO, 106));
        shot.spent = true;
        assertTrue(shot.rollingOn(BlockPos.ZERO, 5000));
        assertFalse(shot.rollingOn(BlockPos.ZERO.below(), 105), "a field it has not met yet");
    }

    @Test
    void postTickTurnUsesTheCrossingSideWithoutConvertingDistanceIntoSpeed() {
        ShotState shot = ShotState.of(8);
        shot.impactHit = Vec3.ZERO;
        shot.impactNormal = new Vec3(1, 0, 0);
        shot.impactVel = shot.reflectIn = new Vec3(-0.02, 0, 0);
        shot.useSegment(new Vec3(40, 0, 0), new Vec3(40, 0, 0));
        assertTrue(CannonShells.approachSidePoint(shot.impactHit, shot.impactVel, shot.impactNormal).x < 0);
        assertEquals(0.02, shot.approachVelocity.x, 1e-12);
        assertEquals(0.02, shot.reflectIn.x, 1e-12);
        shot.endImpact();
        assertNull(shot.approachVelocity);
    }
}
