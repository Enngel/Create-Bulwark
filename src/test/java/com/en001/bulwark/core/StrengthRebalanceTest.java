package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrengthRebalanceTest {
    private static final double ALTERNATOR = 360;

    private static double total(double area, double sustain, int matrices) {
        double s = EnergyModel.strengthFactor(matrices, 8, 1.0, 0.25);
        double bulwark = EnergyModel.upkeep(area, 1.0, sustain, 20, 1.25, 2) * s;
        double sgBurn = Math.ceil(20 * Math.min(8192, area / 64)) * s;
        return bulwark + sgBurn;
    }

    @Test
    void theFactor() {
        assertEquals(1.0, EnergyModel.strengthFactor(8, 8, 1, 0.25), 1e-9, "8 matrices: the old cost");
        assertEquals(0.375, EnergyModel.strengthFactor(3, 8, 1, 0.25), 1e-9);
        assertEquals(0.25, EnergyModel.strengthFactor(1, 8, 1, 0.25), 1e-9, "the floor");
        assertEquals(0.25, EnergyModel.strengthFactor(0, 8, 1, 0.25), 1e-9);
        assertEquals(2.0, EnergyModel.strengthFactor(16, 8, 1, 0.25), 1e-9);
        assertEquals(Math.sqrt(3 / 8.0), EnergyModel.strengthFactor(3, 8, 0.5, 0.25), 1e-9);
        assertEquals(0.375, EnergyModel.strengthFactor(3, Double.NaN, Double.NaN, Double.NaN), 1e-9, "bad config: defaults");
    }

    @Test
    void aMediumPlaneWithFewModulesFitsThreeOrFourAlternators() {
        double hullSkinConvex = 999, sphereFit = 2463, boxFit = 2248;
        for (double[] c : new double[][]{{hullSkinConvex, 0.5}, {sphereFit, 1.0}, {boxFit, 1.0}}) {
            double fePerTick = total(c[0], c[1], 3);
            assertTrue(fePerTick <= 4 * ALTERNATOR, "area " + c[0] + ": " + fePerTick + " FE/t");
        }
    }

    @Test
    void bigShipsAndStrongShieldsStillNeedMassiveEnergy() {
        double bigShipHull = 3764;
        assertTrue(total(bigShipHull, 0.5, 16) > 10 * ALTERNATOR, "a strong big-ship shield needs a power plant");
        assertTrue(total(2463, 1.0, 16) > 4 * total(2463, 1.0, 3), "more strength costs more on the same area");
    }
}
