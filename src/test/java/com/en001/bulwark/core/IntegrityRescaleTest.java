package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntegrityRescaleTest {
    @Test
    void addingAMatrixInCombatNoLongerHeals() {
        assertEquals(4000, EnergyModel.rescaleIntegrity(4000, 1.0, 1.0, 11000), 1e-9);
        assertEquals(4000, EnergyModel.rescaleIntegrity(4000, 1.0, 1.0, 9000), 1e-9);
        assertEquals(3000, EnergyModel.rescaleIntegrity(4000, 1.0, 1.0, 3000), 1e-9);
    }

    @Test
    void resonanceAndHeatKeepTheFillFraction() {
        assertEquals(17500, EnergyModel.rescaleIntegrity(10000, 1.0, 1.75, 17500), 1e-9);
        assertEquals(10000, EnergyModel.rescaleIntegrity(17500, 1.75, 1.0, 10000), 1e-9);
        assertEquals(4000, EnergyModel.rescaleIntegrity(5000, 1.0, 0.8, 8000), 1e-9);
    }

    @Test
    void bothAtOnceKeepTheStateFractionOnTheOldStructure() {
        double v = EnergyModel.rescaleIntegrity(4000, 1.0, 1.75, 11000 * 1.75);
        assertEquals(7000, v, 1e-9);
        assertTrue(v / (11000 * 1.75) < 0.4, "the fill fraction drops a little: the new matrix starts empty");
    }

    @Test
    void anOverdriveRampsUpAndDropsAtOnce() {
        double p = 1.0;
        int ticks = 0;
        while (p < 3.0 && ticks < 1000) {
            p = EnergyModel.rampPower(p, 3.0, 1.0 / 60);
            ticks++;
        }
        assertEquals(120, ticks, 1, "x1 -> x3 takes 2 x 60 ticks");
        assertEquals(1.0, EnergyModel.rampPower(3.0, 1.0, 1.0 / 60), 1e-9, "lowering is immediate");
        assertEquals(2.0, EnergyModel.rampPower(Double.NaN, 2.0, 1.0 / 60), 1e-9, "a freshly loaded field starts at its setting");
    }

    @Test
    void badInputsStayInRange() {
        assertEquals(0, EnergyModel.rescaleIntegrity(Double.NaN, 1, 1, 100), 1e-9);
        assertEquals(0, EnergyModel.rescaleIntegrity(50, 1, 1, 0), 1e-9);
        assertEquals(50, EnergyModel.rescaleIntegrity(50, 0, 1, 100), 1e-9);
    }
}
