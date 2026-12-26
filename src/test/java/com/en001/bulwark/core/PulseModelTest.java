package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PulseModelTest {
    @Test
    void referenceShotUsesOneAndAHalfPercentOfCapacity() {
        assertEquals(300, PulseModel.shotCost(20_000, 0.015), 1e-9);
        assertEquals(330, PulseModel.shotCost(22_000, 0.015), 1e-9);
    }

    @Test
    void resonanceTurnsOnAtQuarterAndHasHysteresisAtTwentyPercent() {
        assertFalse(PulseModel.resonanceQualified(5_499, 22_000, false));
        assertTrue(PulseModel.resonanceQualified(5_500, 22_000, false));
        assertTrue(PulseModel.resonanceQualified(4_400, 22_000, true));
        assertFalse(PulseModel.resonanceQualified(4_399, 22_000, true));
        assertFalse(PulseModel.resonanceQualified(100, 0, true));
    }

    @Test
    void actionHeatTracksTheFractionOfCapacitySpent() {
        assertEquals(0.75, PulseModel.actionHeat(330, 22_000, 50), 1e-9);
        assertEquals(7.5, PulseModel.actionHeat(3_300, 22_000, 50), 1e-9);
    }
}
