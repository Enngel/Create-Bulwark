package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnergyModelTest {
    private static final double BASE = 20, AREA_EXP = 1.25, POWER_EXP = 2.0;

    private static double up(double area, double power) {
        return EnergyModel.upkeep(area, power, 1.0, BASE, AREA_EXP, POWER_EXP);
    }

    @Test
    void referenceShellAtPowerOneCostsTheBase() {
        assertEquals(BASE, up(64, 1), 1e-9);
        assertEquals(0, up(0, 1), 1e-9);
    }

    @Test
    void feBufferAndStandbyCostsScaleWithMaintenanceSeconds() {
        assertEquals(597.0 * 600, EnergyModel.bufferCapacity(597.0, 30, 20), 1e-9);
        assertEquals(597.0 * 0.05, EnergyModel.standbyUpkeep(597.0, 0.05), 1e-9);
        assertEquals(597.0 * 200, EnergyModel.startupCost(597.0, 10, 20), 1e-9);
    }

    @Test
    void biggerShieldsCostMoreThanTheirArea() {
        double a = up(400, 1), b = up(800, 1);
        assertTrue(b > 2 * a, a + " -> " + b);
        assertTrue(up(402, 1) < 400, "r8 dome: " + up(402, 1));
    }

    @Test
    void powerIsStrongerAndMuchDearer() {
        assertEquals(4 * up(400, 1), up(400, 2), 1e-6);
        assertTrue(EnergyModel.integrityFactor(2) < 2 && EnergyModel.integrityFactor(2) > 1.5);
        assertTrue(EnergyModel.damageFactor(2) < 1 && EnergyModel.damageFactor(0.5) > 1);
        assertEquals(2, EnergyModel.regenFactor(2), 1e-9);
        assertEquals(0.25 * up(400, 1), up(400, 0.5), 1e-6);
        assertEquals(up(400, 3), up(400, 10), 1e-6);
    }

    @Test
    void opacityIsNotAnInputOfTheEnergyModel() throws Exception {
        for (java.lang.reflect.Method m : EnergyModel.class.getDeclaredMethods()) {
            assertTrue(!m.getName().toLowerCase(java.util.Locale.ROOT).contains("opacity"), m.getName());
        }
        for (java.lang.reflect.Method m : EnergyEstimate.class.getDeclaredMethods()) {
            assertTrue(!m.getName().toLowerCase(java.util.Locale.ROOT).contains("opacity"), m.getName());
            for (java.lang.reflect.Parameter prm : m.getParameters()) {
                assertEquals(double.class, prm.getType(), m.getName());
            }
            assertTrue(m.getParameterCount() == 7 || m.getParameterCount() == 9, m.getName());
        }
    }

    @Test
    void overheatDrainsIntegrityInsteadOfCollapsingDirectly() {
        assertEquals(5, EnergyModel.heatDrain(1000, 10), 1e-9);
        assertEquals(15, EnergyModel.heatDrain(1000, 30), 1e-9);
        assertEquals(0, EnergyModel.heatDrain(1000, 0), 1e-9, "0 turns the heat drain off");
        assertEquals(0, EnergyModel.heatDrain(-5, 10), 1e-9);
        assertEquals(0, EnergyModel.heatDrain(1000, -3), 1e-9);
    }

    @Test
    void unpaidUpkeepDrainsTheField() {
        assertEquals(1, EnergyModel.paidFraction(100, 250), 1e-9);
        assertEquals(0.5, EnergyModel.paidFraction(100, 50), 1e-9);
        assertEquals(0, EnergyModel.paidFraction(100, 0), 1e-9);
        assertEquals(5, EnergyModel.starveDrain(1000, 0, 10), 1e-9);
        assertEquals(0, EnergyModel.starveDrain(1000, 1, 10), 1e-9);
        assertEquals(2.5, EnergyModel.starveDrain(1000, 0.5, 10), 1e-9);
    }

    @Test
    void shortSupplyGapsUseGraceThenTheRealPaidFraction() {
        assertEquals(1.0, EnergyModel.fundedFraction(0.5, 1, 20), 1e-9);
        assertEquals(1.0, EnergyModel.fundedFraction(0.5, 20, 20), 1e-9);
        assertEquals(0.5, EnergyModel.fundedFraction(0.5, 21, 20), 1e-9);
        assertEquals(1.0, EnergyModel.fundedFraction(1.0, 100, 20), 1e-9);
    }

    @Test
    void integrityUpgradeShowsTheNextMatrixAndItsExactBaseGain() {
        EnergyModel.IntegrityUpgrade u = EnergyModel.integrityUpgrade(2, 1000);
        assertEquals(2, u.currentMatrices());
        assertEquals(3, u.nextMatrices());
        assertEquals(2000, u.currentIntegrity(), 1e-9);
        assertEquals(3000, u.nextIntegrity(), 1e-9);
        assertEquals(1000, u.addedIntegrity(), 1e-9);
    }

    @Test
    void maximumChangesPreserveIntegrityFraction() {
        assertEquals(1000, EnergyModel.preserveIntegrity(1750, 1750, 1000), 1e-9);
        assertEquals(1750, EnergyModel.preserveIntegrity(1000, 1000, 1750), 1e-9);
        assertEquals(875, EnergyModel.preserveIntegrity(875, 1750, 1750), 1e-9);
        assertEquals(500, EnergyModel.preserveIntegrity(500, 1000, 1000), 1e-9);
    }
}
