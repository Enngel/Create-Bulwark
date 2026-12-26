package com.en001.bulwark.core;

import com.en001.bulwark.damage.DamagePipeline;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LaserBalanceTest {
    private static final double PER_STEP = 25.0 * 4 * 0.9;
    private static final double ENERGY_PANEL = 1.25, ENERGY_HEAT = 0.6;
    private static final double PANEL_CAPACITY = 0.15, DECAY_PER_SECOND = 0.08, RESEAL = 0.3;

    private record Run(double seconds, double drainedShare) {
    }

    private static Run fire(double maxIntegrity, double panelScale) {
        PanelStress panels = new PanelStress();
        double left = maxIntegrity;
        for (int tick = 0; tick < 20 * 600; tick++) {
            panels.tick(DECAY_PER_SECOND / 20.0, RESEAL);
            if (tick % 4 != 0) {
                continue;
            }
            boolean broke = panels.add(5, PER_STEP * ENERGY_PANEL * panelScale / (maxIntegrity * PANEL_CAPACITY), 0.5);
            left = Math.max(0.0, left - PER_STEP);
            if (broke || left == 0) {
                return new Run(tick / 20.0, 1.0 - left / maxIntegrity);
            }
        }
        return new Run(600, 1.0 - left / maxIntegrity);
    }

    @Test
    void aLargeFieldIsDrainedBeforeItBreaches() {
        Run r = fire(7350, 0.2);
        assertEquals(1.0, r.drainedShare(), 1e-9);
        assertTrue(r.seconds() > 12 && r.seconds() < 20, "seconds " + r.seconds());
    }

    @Test
    void aSmallFieldBreachesOnlyWhenNearlySpent() {
        Run r = fire(2653, 0.2);
        assertTrue(r.drainedShare() > 0.75, "drained " + r.drainedShare());
        assertTrue(r.seconds() > 3 && r.seconds() < 8, "seconds " + r.seconds());
    }

    @Test
    void withoutItsOwnScaleTheStrongerLaserWouldOnlyPunchAHole() {
        Run r = fire(7350, 1.0);
        assertTrue(r.drainedShare() < 0.25, "drained " + r.drainedShare());
    }

    @Test
    void theLaserHeatsAboutAsFastAsBefore() {
        double before = 6.0 * 20 * 0.9 / 10.0 * ENERGY_HEAT;
        double now = 25.0 * 20 * 0.9 / 10.0 * ENERGY_HEAT * new DamagePipeline.BeamScale(0.25, 0.2).heat();
        assertEquals(before, now, before * 0.1);
    }

    @Test
    void aBadScaleFallsBackToTheDamageTypes() {
        DamagePipeline.BeamScale s = new DamagePipeline.BeamScale(Double.NaN, -3);
        assertEquals(1.0, s.heat(), 1e-9);
        assertEquals(0.0, s.panel(), 1e-9);
    }

    @Test
    void coolingBudgetHoldsOneBeamAndCannotBeSpentTwiceOnTwoBeams() {
        double heatPerBeam = 25 * 4 / 10.0 * ENERGY_HEAT * 0.25;
        double fins = BulwarkMath.effectiveFinFaces(48, 48, 0.95);
        double cooling = BulwarkMath.coolingPerSecond(90, 20, 0.25 + 0.15 * fins);
        assertEquals(0, BulwarkMath.uncooledBeamShare(heatPerBeam, cooling, 4, 80, 90, 140), 1e-9);
        assertTrue(BulwarkMath.uncooledBeamShare(heatPerBeam * 2, cooling, 4, 80, 90, 140) > 0.3);
        assertTrue(BulwarkMath.uncooledBeamShare(heatPerBeam, 0.875, 4, 80, 90, 140) > 0.85);
        assertEquals(1, BulwarkMath.uncooledBeamShare(heatPerBeam, cooling, 4, 140, 90, 140), 1e-9);
    }

    @Test
    void productionPackRadiatorSettingsSustainOneOrdinaryBeamAtRoomTemperature() {
        double ratedTemperature = 75;
        double cooling = BulwarkMath.coolingPerSecond(ratedTemperature, 20,
                0.25 + 0.5 * BulwarkMath.effectiveFinFaces(12, 12, 0.85));
        double heat = 25 * 4 / 10.0 * ENERGY_HEAT * 0.25 * 1.1;
        assertEquals(0, BulwarkMath.uncooledBeamShare(heat, cooling, 4, 70, ratedTemperature, 90), 1e-9);
        assertTrue(BulwarkMath.uncooledBeamShare(heat * 2, cooling, 4, 70, ratedTemperature, 90) > 0.45);
    }
}
