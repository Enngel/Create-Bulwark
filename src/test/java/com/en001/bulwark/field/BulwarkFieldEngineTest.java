package com.en001.bulwark.field;

import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BulwarkFieldEngineTest {
    private static final BlockPos GENERATOR = new BlockPos(100, 64, -40);
    private static final double R = 12;
    private final BulwarkFieldEngine.Shell shell = BulwarkFieldEngine.detachedShell(GENERATOR,
            ShellMesh.of(ShapeMesher.mesh(ShapeSpec.sphere(0.5, 0.5, 0.5, R), 3000, 1.0)));

    @Test
    void aHeldFieldSitsAtItsGenerator() {
        assertEquals(100.5 - R, shell.bounds().minX, 0.05);
        assertEquals(64.5 + R, shell.bounds().maxY, 0.05);
        ShellHit hit = shell.clip(new Vec3(60, 64.5, -39.5), new Vec3(100.5, 64.5, -39.5)).orElse(null);
        assertNotNull(hit);
        assertEquals(100.5 - R, hit.world().x, 0.6, "the west side, in world space");
        assertEquals(0.5 - R, hit.local().x, 0.6, "the same point from the generator's corner");
        assertEquals(hit.world().x - GENERATOR.getX(), hit.local().x, 1e-9);
        assertEquals(hit.world().y - GENERATOR.getY(), hit.local().y, 1e-9);
        assertEquals(hit.world().z - GENERATOR.getZ(), hit.local().z, 1e-9);
        assertTrue(hit.normal().x < -0.9, "outward, back at the shooter");
    }

    @Test
    void insideIsToldFromOutside() {
        assertTrue(shell.contains(new Vec3(100.5, 64.5, -39.5)), "the generator");
        assertTrue(shell.contains(new Vec3(105, 70, -35)), "off centre, inside");
        assertFalse(shell.contains(new Vec3(100.5, 90, -39.5)), "above");
        assertFalse(shell.contains(new Vec3(130, 64.5, -39.5)), "beside");
        assertFalse(shell.contains(new Vec3(100.5, 50, -39.5)), "below");
    }

    @Test
    void aShotLetThroughCrossesThisTickAndTheNextOnly() {
        shell.allowThrough(7, 100);
        assertTrue(shell.passes(7, 100));
        assertTrue(shell.passes(7, 101));
        assertFalse(shell.passes(7, 102));
        assertFalse(shell.passes(8, 100), "only that shot");
    }

    @Test
    void everyGroundShapeIsCrossedWhereEveryTriangleSaysSo() {
        Map<String, ShapeSpec> shapes = Map.of(
                "bubble", ShapeSpec.sphere(0.5, 0.5, 0.5, 18),
                "dome", ShapeSpec.dome(0.5, 0, 0.5, 24),
                "capsule", ShapeSpec.capsule(0.5, 0.5, 0.5, new double[]{1, 0, 0}, 10, 8),
                "rounded box", ShapeSpec.roundedBox(0.5, 0.5, 0.5, 14, 8, 10, 3),
                "band", ShapeSpec.band(0.5, 0.5, 0.5, 16, 6),
                "cap", ShapeSpec.cap(0.5, 0.5, 0.5, 20, new double[]{0, 0, 1}, 0.8),
                "wall", ShapeSpec.wall(0.5, 0.5, 0.5, new double[]{0, 0, 1}, 12, 8),
                "cone", ShapeSpec.cone(0.5, 0.5, 0.5, new double[]{0, 1, 0}, 16, 9));
        Random rnd = new Random(11);
        for (Map.Entry<String, ShapeSpec> e : shapes.entrySet()) {
            ShellMesh mesh = ShellMesh.of(ShapeMesher.mesh(e.getValue(), 2500, 1.0));
            assertTrue(mesh.triangles() > 0, e.getKey());
            double[] b = e.getValue().bounds();
            int hits = 0;
            for (int i = 0; i < 1500; i++) {
                double[] a = point(rnd, b, 10);
                double[] c = point(rnd, b, 10);
                double[] fast = mesh.clip(a[0], a[1], a[2], c[0], c[1], c[2]);
                double[] slow = mesh.clipEveryTriangle(a[0], a[1], a[2], c[0], c[1], c[2]);
                assertEquals(slow == null, fast == null, e.getKey() + " segment " + i);
                if (fast != null) {
                    assertEquals(slow[0], fast[0], 1e-9, e.getKey() + " segment " + i);
                    hits++;
                }
            }
            assertTrue(hits > 100, e.getKey() + ": enough segments cross it (" + hits + ")");
        }
    }

    @Test
    void manyFieldsEachAnswerOnlyForTheirOwnPlace() {
        List<BulwarkFieldEngine.Shell> shells = new java.util.ArrayList<>();
        ShellMesh mesh = ShellMesh.of(ShapeMesher.mesh(ShapeSpec.sphere(0.5, 0.5, 0.5, 10), 2000, 1.0));
        for (int i = 0; i < 20; i++) {
            shells.add(BulwarkFieldEngine.detachedShell(new BlockPos(i * 40, 70, 0), mesh));
        }
        for (int i = 0; i < 20; i++) {
            Vec3 from = new Vec3(i * 40 + 0.5, 100, 0.5);
            Vec3 to = new Vec3(i * 40 + 0.5, 70.5, 0.5);
            for (int j = 0; j < 20; j++) {
                assertEquals(i == j, shells.get(j).clipRaw(from, to) != null, "shot " + i + " against field " + j);
            }
        }
    }

    private static double[] point(Random rnd, double[] b, double pad) {
        return new double[]{
                b[0] - pad + rnd.nextDouble() * (b[3] - b[0] + 2 * pad),
                b[1] - pad + rnd.nextDouble() * (b[4] - b[1] + 2 * pad),
                b[2] - pad + rnd.nextDouble() * (b[5] - b[2] + 2 * pad)};
    }
}
