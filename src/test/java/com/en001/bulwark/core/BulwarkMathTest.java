package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BulwarkMathTest {

    @Test
    void regenShapeIsFastestInTheMiddleAndFloored() {
        assertEquals(1.0, BulwarkMath.regenShape(0.5, 0.15), 1e-9);
        assertEquals(0.15, BulwarkMath.regenShape(0.0, 0.15), 1e-9);
        assertEquals(0.15, BulwarkMath.regenShape(1.0, 0.15), 1e-9);
        assertTrue(BulwarkMath.regenShape(0.3, 0.15) > BulwarkMath.regenShape(0.05, 0.15));
        assertTrue(BulwarkMath.regenShape(0.7, 0.15) > BulwarkMath.regenShape(0.95, 0.15));
    }

    @Test
    void lockoutGrowsWithFatigueAndIsCapped() {
        assertEquals(200, BulwarkMath.lockoutTicks(200, 100, 1200, 1));
        assertEquals(300, BulwarkMath.lockoutTicks(200, 100, 1200, 2));
        assertEquals(1200, BulwarkMath.lockoutTicks(200, 100, 1200, 50));
    }

    @Test
    void angleFactorUsesCosineWithFloor() {
        assertEquals(1.0, BulwarkMath.angleFactor(0, 0, -1, 0, 0, 1, 0.25), 1e-9);
        assertEquals(0.25, BulwarkMath.angleFactor(1, 0, 0, 0, 0, 1, 0.25), 1e-9);
        assertEquals(Math.cos(Math.toRadians(60)), BulwarkMath.angleFactor(Math.sin(Math.toRadians(60)), 0, Math.cos(Math.toRadians(60)), 0, 0, 1, 0.25), 1e-9);
    }

    @Test
    void heatForSignalMatchesBaseModRule() {
        assertEquals(0, BulwarkMath.heatForSignal(70, 0));
        assertEquals(70, BulwarkMath.heatForSignal(70, 15));
        assertEquals(5, BulwarkMath.heatForSignal(70, 1));
        assertEquals(1, BulwarkMath.heatForSignal(10, 1));
    }

    @Test
    void combinedHeatIsStrongerThanEitherFeed() {
        int fuel = 60, fc = 70;
        int both = BulwarkMath.combinedHeat(fuel, fc, 1.0);
        assertTrue(both > fuel && both > fc);
        assertEquals(100, BulwarkMath.combinedHeat(100, 100, 1.0));
        assertEquals(70, BulwarkMath.combinedHeat(60, 70, 0.0));
    }

    @Test
    void feedMultipliersFollowDualFeedTable() {
        assertEquals(1.0, BulwarkMath.integrityFeedMultiplier(0.0, 1.75), 1e-9);
        assertEquals(1.75, BulwarkMath.integrityFeedMultiplier(1.0, 1.75), 1e-9);
        assertEquals(0.5, BulwarkMath.regenFeedMultiplier(false, true, 0.0, 0.5, 1.5), 1e-9);
        assertEquals(1.0, BulwarkMath.regenFeedMultiplier(true, false, 0.0, 0.5, 1.5), 1e-9);
        assertEquals(1.5, BulwarkMath.regenFeedMultiplier(true, true, 1.0, 0.5, 1.5), 1e-9);
    }

    @Test
    void heatBandsAreOrdered() {
        assertEquals(HeatBand.NORMAL, HeatBand.of(20, 60, 90, 120, 150));
        assertEquals(HeatBand.WARM, HeatBand.of(60, 60, 90, 120, 150));
        assertEquals(HeatBand.HOT, HeatBand.of(100, 60, 90, 120, 150));
        assertEquals(HeatBand.OVERHEAT, HeatBand.of(130, 60, 90, 120, 150));
        assertEquals(HeatBand.MELTDOWN, HeatBand.of(151, 60, 90, 120, 150));
    }

    @Test
    void coolingOnlyAboveAmbient() {
        assertEquals(0.0, BulwarkMath.coolingPerSecond(15, 20, 1.0), 1e-9);
        assertEquals(0.5, BulwarkMath.coolingPerSecond(30, 20, 1.0), 1e-9);
    }

    @Test
    void kineticDamageIsClamped() {
        assertEquals(1.0, BulwarkMath.kineticDamage(1, 0.001, 0.1, 1, 500), 1e-9);
        assertEquals(500.0, BulwarkMath.kineticDamage(1, 1000, 10, 1, 500), 1e-9);
        assertEquals(9.0, BulwarkMath.kineticDamage(2, 1, 3, 1, 500), 1e-9);
    }
}
