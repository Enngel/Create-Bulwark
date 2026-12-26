package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EmergencyRulesTest {
    @Test
    void theChargePaysTheHitThenTheFieldThenTheStore() {
        EmergencyRules.Rescue r = EmergencyRules.rescue(40_000, 1_000, 14_000, 0.35, 5_000);
        assertEquals(4_900, r.integrity(), 1e-9);
        assertEquals(5_000, r.pulse(), 1e-9);
        assertEquals(40_000, 1_000 * 2 + r.integrity() * 2 + r.pulse() + r.unused(), 1e-6, "nothing appears from nowhere");
    }

    @Test
    void aSmallChargeRestoresLess() {
        EmergencyRules.Rescue r = EmergencyRules.rescue(3_000, 500, 60_000, 0.35, 1_000);
        assertEquals(1_000, r.integrity(), 1e-9);
        assertEquals(0, r.pulse(), 1e-9);
    }

    @Test
    void aHitBeyondTheCellIsNotSaved() {
        assertNull(EmergencyRules.rescue(40_000, 20_000, 14_000, 0.35, 5_000));
        assertNull(EmergencyRules.rescue(0, 0, 14_000, 0.35, 5_000));
        assertNull(EmergencyRules.rescue(40_000, Double.NaN, 14_000, 0.35, 5_000));
        assertNull(EmergencyRules.rescue(40_000, 0, 0, 0.35, 5_000));
    }

    @Test
    void distanceCostsCharge() {
        assertEquals(40_000, EmergencyRules.delivered(40_000, 0, 128, 0.5), 1e-9);
        assertEquals(30_000, EmergencyRules.delivered(40_000, 64, 128, 0.5), 1e-9);
        assertEquals(0, EmergencyRules.delivered(40_000, 128.1, 128, 0.5), "out of range");
        assertEquals(0, EmergencyRules.delivered(40_000, 1, 0, 0.5), "links switched off");
    }

    @Test
    void feedingStopsAtTheFloorAndAtTheEndOfTheCell() {
        assertEquals(500, EmergencyRules.feed(40_000, 2, 500, 1_000, 1e9), 1e-9);
        assertEquals(20, EmergencyRules.feed(10, 2, 0, 1_000, 1e9), 1e-9);
        assertEquals(0, EmergencyRules.feed(40_000, 2, 1_500, 1_000, 1e9), 1e-9);
        assertEquals(0, EmergencyRules.feed(40_000, 0, 0, 1_000, 1e9), 1e-9);
    }
}
