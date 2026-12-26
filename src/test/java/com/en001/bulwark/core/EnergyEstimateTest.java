package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnergyEstimateTest {
    @Test
    void noChangeCostsTheSame() {
        assertEquals(600, EnergyEstimate.after(600, 1, 1, 1, 1, 1.25, 2), 1e-9);
    }

    @Test
    void powerAndSizeScaleLikeTheModel() {
        assertEquals(2400, EnergyEstimate.after(600, 1, 1, 1, 2, 1.25, 2), 1e-6);
        assertEquals(600 * Math.pow(4, 1.25), EnergyEstimate.after(600, 1, 2, 1, 1, 1.25, 2), 1e-6);
        assertEquals(600, EnergyEstimate.after(600, 2, 2, 3, 3, 1.25, 2), 1e-6);
        double model = EnergyModel.upkeep(256, 1, 1, 10, 1.25, 2) / EnergyModel.upkeep(64, 1, 1, 10, 1.25, 2);
        assertEquals(600 * model, EnergyEstimate.after(600, 1, 2, 1, 1, 1.25, 2), 1e-6);
    }

    @Test
    void negativeUpkeepNeverEstimatesBelowZero() {
        assertEquals(0, EnergyEstimate.after(-5, 1, 2, 1, 2, 1.25, 2), 1e-9);
    }
}
