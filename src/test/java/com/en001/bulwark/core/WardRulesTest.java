package com.en001.bulwark.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WardRulesTest {
    @Test
    void theWardFadesTowardItsEdge() {
        assertEquals(1, WardRules.weight(0, 6));
        assertEquals(1, WardRules.weight(4, 6));
        assertEquals(0, WardRules.weight(6, 6));
        assertEquals(0, WardRules.weight(Double.NaN, 6));
        double before = 1;
        for (double d = 0; d < 7; d += 0.1) {
            double w = WardRules.weight(d, 6);
            assertTrue(w <= before && w >= 0);
            before = w;
        }
    }

    @Test
    void whatTheFieldIsSparedIsPaidInPulse() {
        WardRules.Cut c = WardRules.soften(100, 1, 0.4, 2, 5000);
        assertEquals(0.6, c.multiplier(), 1e-9);
        assertEquals(80, c.pulse(), 1e-9);
        for (double pulse : new double[]{0, 10, 79, 80, 1000}) {
            WardRules.Cut p = WardRules.soften(100, 1, 0.4, 2, pulse);
            assertEquals(100, 100 * p.multiplier() + p.pulse() / 2, 1e-9, "nothing is free with " + pulse);
        }
    }

    @Test
    void withoutPulseOrOutsideItDoesNothing() {
        assertEquals(WardRules.Cut.NONE, WardRules.soften(100, 1, 0.4, 2, 0));
        assertEquals(WardRules.Cut.NONE, WardRules.soften(100, 0, 0.4, 2, 5000));
        assertEquals(WardRules.Cut.NONE, WardRules.soften(0, 1, 0.4, 2, 5000));
        assertEquals(WardRules.Cut.NONE, WardRules.soften(Double.NaN, 1, 0.4, 2, 5000));
    }

    @Test
    void theStoreNeverOverfillsNorTakesMoreThanThereIs() {
        assertEquals(4, WardRules.charge(0, 800, 4, 2, 1000));
        assertEquals(1, WardRules.charge(799, 800, 4, 2, 1000));
        assertEquals(1.5, WardRules.charge(0, 800, 4, 2, 3));
        assertEquals(0, WardRules.charge(900, 800, 4, 2, 1000), "a smaller field after a change of size");
    }

    @Test
    void aLastStandNeedsAHalfFullStoreAndEndsInTime() {
        assertFalse(WardRules.ready(399, 800));
        assertTrue(WardRules.ready(400, 800));
        assertFalse(WardRules.ready(0, 0));
        double left = 800;
        int ticks = 0;
        while (left > 1e-9 && ticks < 1000) {
            left -= WardRules.fade(800, 200);
            ticks++;
        }
        assertEquals(200, ticks);
    }
}
