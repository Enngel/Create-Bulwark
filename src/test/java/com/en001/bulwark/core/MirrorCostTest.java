package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MirrorCostTest {
    private static final double CAPACITY = 22_000, BASE = 0.15, REF = 250, GROWTH = 2, FLOOR = 0.001875;

    private static double cost(double capacity, double damage, int n) {
        return ProjectilePolicy.mirrorPulseCost(capacity, damage, n, BASE, REF, GROWTH, FLOOR);
    }

    @Test
    void referenceHeavyShellAndArmorPiercingCostsAreCapacityFractions() {
        assertEquals(3_300, cost(CAPACITY, 250, 0), 1e-9);
        assertEquals(0.3372, cost(CAPACITY, 562, 0) / CAPACITY, 1e-9);
        assertEquals(1_584, cost(CAPACITY, 120, 0), 1e-9);
    }

    @Test
    void reflectionCostDoublesAndScalesWithCapacitorCapacity() {
        double first = cost(CAPACITY, 250, 0);
        for (int n = 1; n <= 3; n++) {
            assertEquals(first * Math.pow(2, n), cost(CAPACITY, 250, n), 1e-9);
        }
        assertEquals(first * 4, cost(CAPACITY * 4, 250, 0), 1e-9);
    }

    @Test
    void keepsAMinimumForVeryLightProjectilesAndRejectsBadCapacity() {
        assertEquals(CAPACITY * FLOOR, cost(CAPACITY, 0, 0), 1e-9);
        assertTrue(cost(CAPACITY, 4, 0) >= CAPACITY * FLOOR);
        assertEquals(0, cost(0, 250, 0), 1e-9);
        assertEquals(0, cost(Double.NaN, 250, 0), 1e-9);
    }
}
