package com.en001.bulwark.shape;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GroundAreaTableTest {
    private static final double[] SOUTH = {0, 0, 1};

    private static double area(ShapeKind k, double capDegrees, double height) {
        return ShapeFit.ground(k, 8, SOUTH, Math.toRadians(capDegrees), height).area();
    }

    @Test
    void matchesTheBalanceTable() {
        assertEquals(402, area(ShapeKind.DOME, 60, 0.6), 1);
        assertEquals(804, area(ShapeKind.SPHERE, 60, 0.6), 1);
        assertEquals(128, area(ShapeKind.WALL, 60, 0.6), 1);
        assertEquals(172, area(ShapeKind.CONE, 35, 0.6), 1);
        assertEquals(402, area(ShapeKind.CAPSULE, 60, 0.6), 1);
        assertEquals(265, area(ShapeKind.CAP, 70, 0.6), 1);
        assertEquals(241, area(ShapeKind.BAND, 60, 0.6), 1);
        assertEquals(882, area(ShapeKind.ROUNDED_BOX, 60, 0.6), 1);
    }
}
