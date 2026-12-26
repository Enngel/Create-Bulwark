package com.en001.bulwark.field;

import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShellMeshTest {
    private static final double R = 20;
    private final ShellMesh sphere = ShellMesh.of(ShapeMesher.mesh(ShapeSpec.sphere(0.5, 0.5, 0.5, R), 3000, 1.0));

    @Test
    void aShotFromOutsideHitsTheNearSideWithAnOutwardNormal() {
        double[] h = sphere.clip(-40, 0.5, 0.5, 0.5, 0.5, 0.5);
        assertNotNull(h);
        assertEquals(0.5 - R, h[1], 0.6, "hit near the sphere's west side");
        assertTrue(h[4] < -0.9, "outward normal points west, back at the shooter");
    }

    @Test
    void aShotFromInsideHitsOnTheWayOutWithANormalAlongItsPath() {
        double[] h = sphere.clip(0.5, 0.5, 0.5, 60, 0.5, 0.5);
        assertNotNull(h);
        assertEquals(0.5 + R, h[1], 0.6);
        assertTrue(h[4] > 0.9, "leaving: the outward normal points along the move");
    }

    @Test
    void brokenNumbersMissAndReturn() {
        double nan = Double.NaN, inf = Double.POSITIVE_INFINITY;
        double[][] bad = {{0, 0, 0, nan, nan, nan}, {nan, nan, nan, 0, 0, 0}, {nan, nan, nan, nan, nan, nan}, {0, 0, 0, nan, 0, 0},
                {0, 0, 0, inf, 0, 0}, {-inf, 0, 0, inf, 0, 0}, {0, 0, 0, inf, inf, inf}, {1e300, 0, 0, -1e300, 0, 0}};
        for (double[] c : bad) {
            assertNull(org.junit.jupiter.api.Assertions.assertTimeoutPreemptively(java.time.Duration.ofSeconds(2),
                    () -> sphere.clip(c[0], c[1], c[2], c[3], c[4], c[5])), java.util.Arrays.toString(c));
        }
    }

    @Test
    void segmentsThatStayOnOneSideMiss() {
        assertNull(sphere.clip(-5, 0.5, 0.5, 5, 0.5, 0.5), "inside the whole time");
        assertNull(sphere.clip(-60, 40, 0.5, 60, 40, 0.5), "passes above");
        assertNull(sphere.clip(-60, 0.5, 0.5, -30, 0.5, 0.5), "stops short");
    }

    @Test
    void aFastShotCannotSkipTheShell() {
        double[] h = sphere.clip(-30, 3, 2, 0, 3, 2);
        assertNotNull(h);
        assertTrue(h[0] > 0 && h[0] < 1);
        assertTrue(h[4] < -0.8, "met from outside");
    }

    @Test
    void theFirstCrossingCountsWhenASegmentGoesRightThrough() {
        double[] h = sphere.clip(60, 0.5, 0.5, -60, 0.5, 0.5);
        assertNotNull(h);
        assertEquals(0.5 + R, h[1], 0.6, "east side first");
        assertTrue(h[4] > 0.9);
    }

    @Test
    void noShotSlipsThroughASeam() {
        Random rnd = new Random(11);
        int shots = 0, through = 0;
        for (ShapeSpec spec : new ShapeSpec[]{ShapeSpec.sphere(0.5, 0.5, 0.5, 3), ShapeSpec.sphere(0.5, 0.5, 0.5, 8), ShapeSpec.sphere(0.5, 0.5, 0.5, 35),
                ShapeSpec.dome(0.5, 0.5, 0.5, 3), ShapeSpec.dome(0.5, 0.5, 0.5, 20)}) {
            var mesh = ShapeMesher.mesh(spec, 3000, 1.0);
            ShellMesh shell = ShellMesh.of(mesh);
            for (int i = 0; i < 40_000; i++) {
                int o = rnd.nextInt(mesh.count()) * 3, from = o + rnd.nextInt(3), to = o + rnd.nextInt(3);
                double along = rnd.nextInt(3) == 0 ? 0 : rnd.nextDouble();
                double[] p = {mesh.px()[from] + along * (mesh.px()[to] - mesh.px()[from]), mesh.py()[from] + along * (mesh.py()[to] - mesh.py()[from]),
                        mesh.pz()[from] + along * (mesh.pz()[to] - mesh.pz()[from])};
                if (p[1] < 1.0) {
                    continue;
                }
                org.joml.Quaterniond turn = new org.joml.Quaterniond().rotateXYZ(rnd.nextDouble() * 6, rnd.nextDouble() * 6, rnd.nextDouble() * 6);
                org.joml.Vector3d in = there(turn, new org.joml.Vector3d(0.5, 0.75, 0.5)), out = there(turn, new org.joml.Vector3d(
                        0.5 + (p[0] - 0.5) * 1.5, 0.75 + (p[1] - 0.75) * 1.5, 0.5 + (p[2] - 0.5) * 1.5));
                shots += 2;
                through += shell.clip(in.x, in.y, in.z, out.x, out.y, out.z) == null ? 1 : 0;
                through += shell.clip(out.x, out.y, out.z, in.x, in.y, in.z) == null ? 1 : 0;
            }
        }
        assertEquals(0, through, "of " + shots + " shots at a seam went through unseen");
    }

    private static org.joml.Vector3d there(org.joml.Quaterniond turn, org.joml.Vector3d p) {
        org.joml.Vector3d world = turn.transform(p, new org.joml.Vector3d()).add(-5_499_512.25, -60.5, 3_583_545.75);
        return turn.transformInverse(world.sub(-5_499_512.25, -60.5, 3_583_545.75));
    }

    @Test
    void theGridGivesTheSameAnswerAsTestingEveryTriangle() {
        Random rnd = new Random(7);
        ShellMesh dome = ShellMesh.of(ShapeMesher.mesh(ShapeSpec.dome(0.5, 0, 0.5, 35), 4000, 1.0));
        int hits = 0;
        for (int i = 0; i < 2000; i++) {
            double ax = rnd.nextDouble() * 100 - 50, ay = rnd.nextDouble() * 60 - 10, az = rnd.nextDouble() * 100 - 50;
            double bx = rnd.nextDouble() * 100 - 50, by = rnd.nextDouble() * 60 - 10, bz = rnd.nextDouble() * 100 - 50;
            double[] fast = dome.clip(ax, ay, az, bx, by, bz);
            double[] slow = dome.clipEveryTriangle(ax, ay, az, bx, by, bz);
            if (slow == null) {
                assertNull(fast, "segment " + i);
            } else {
                hits++;
                assertNotNull(fast, "segment " + i);
                assertEquals(slow[0], fast[0], 1.0e-9, "segment " + i);
            }
        }
        assertTrue(hits > 200, "enough segments cross the dome: " + hits);
    }
}
