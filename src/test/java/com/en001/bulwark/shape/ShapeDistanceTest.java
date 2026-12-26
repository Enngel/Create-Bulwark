package com.en001.bulwark.shape;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapeDistanceTest {
    private static final List<ShapeSpec> CLOSED = List.of(ShapeSpec.sphere(0.5, 0.5, 0.5, 128), ShapeSpec.dome(0.5, 2, 0.5, 64),
            ShapeSpec.capsule(1, 2, 3, new double[]{1, 0, 0.4}, 20, 9), ShapeSpec.roundedBox(-3, 8, 2, 30, 12, 18, 5));

    @Test
    void closestPointMatchesTheMesh() {
        Random r = new Random(11);
        for (ShapeSpec s : CLOSED) {
            ShapeMesh m = ShapeMesher.mesh(s, 60000, 0.2);
            double size = s.reach();
            for (int k = 0; k < 60; k++) {
                double x = s.cx() + (r.nextDouble() * 4 - 2) * size, y = s.cy() + (r.nextDouble() * 4 - 2) * size, z = s.cz() + (r.nextDouble() * 4 - 2) * size;
                double best = Double.MAX_VALUE;
                for (int v = 0; v < m.count() * 3; v++) {
                    double dx = m.px()[v] - x, dy = m.py()[v] - y, dz = m.pz()[v] - z;
                    best = Math.min(best, dx * dx + dy * dy + dz * dz);
                }
                double exact = s.surfaceDistance(x, y, z);
                assertTrue(exact <= Math.sqrt(best) + size * 0.002, s.kind() + ": farther than the mesh");
                assertEquals(Math.sqrt(best), exact, size * 0.03, s.kind() + " at " + x + " " + y + " " + z);
                double[] c = s.closest(x, y, z);
                assertEquals(1, Math.sqrt(c[3] * c[3] + c[4] * c[4] + c[5] * c[5]), 1e-9);
                assertEquals(0, s.surfaceDistance(c[0], c[1], c[2]), 1e-6, "the point lies on the shell");
            }
        }
    }

    @Test
    void centreAndOpenKindsAreSafe() {
        for (ShapeSpec s : CLOSED) {
            for (double v : s.closest(s.cx(), s.cy(), s.cz())) {
                assertTrue(Double.isFinite(v));
            }
        }
        ShapeSpec wall = ShapeSpec.wall(0, 0, 0, new double[]{0, 0, 1}, 5, 5);
        assertNull(wall.closest(0, 0, 9));
        assertEquals(9, wall.surfaceDistance(0, 0, 9), 0.1);
    }

    @Test
    void topOfAColumn() {
        ShapeSpec dome = ShapeSpec.dome(0.5, 10, 0.5, 64);
        assertEquals(74, dome.topAt(0.5, 0.5), 0.01);
        assertEquals(10 + 64 * Math.sqrt(1 - 0.81), dome.topAt(0.5 + 64 * 0.9, 0.5), 0.01);
        assertEquals(10, dome.topAt(200, 0), 0.01, "outside: the base");
    }
}
