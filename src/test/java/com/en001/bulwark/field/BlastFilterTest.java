package com.en001.bulwark.field;

import com.en001.bulwark.shape.ShapeFit;
import com.en001.bulwark.shape.ShapeKind;
import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlastFilterTest {
    private static final BlockPos GENERATOR = new BlockPos(0, 64, 0);
    private final BulwarkFieldEngine.Shell bubble = BulwarkFieldEngine.detachedShell(GENERATOR,
            ShellMesh.of(ShapeMesher.mesh(ShapeSpec.sphere(0.5, 0.5, 0.5, 15), 3000, 1.0)));
    private final BulwarkFieldEngine.Shell dome = BulwarkFieldEngine.detachedShell(GENERATOR,
            ShellMesh.of(ShapeMesher.mesh(ShapeSpec.dome(0.5, 0, 0.5, 15), 3000, 1.0)));

    @Test
    void aBlastOutsideDoesNotReachInsideOrBehindTheField() {
        Vec3 centre = new Vec3(-25, 64.5, 0.5);
        assertEquals(BlastFilter.Line.ENTERS, line(bubble, centre, new Vec3(0.5, 64.5, 0.5)), "the generator");
        assertEquals(BlastFilter.Line.ENTERS, line(bubble, centre, new Vec3(30, 64.5, 0.5)), "behind the field");
        assertEquals(BlastFilter.Line.CLEAR, line(bubble, centre, new Vec3(-18, 64.5, 0.5)), "this side of it");
        assertEquals(BlastFilter.Line.CLEAR, line(bubble, centre, new Vec3(-25, 90, 0.5)), "beside it");
    }

    @Test
    void aBlastInsideMeetsTheShellOnTheWayOut() {
        Vec3 centre = new Vec3(3, 66, 2);
        assertEquals(BlastFilter.Line.LEAVES, line(bubble, centre, new Vec3(30, 64.5, 0.5)));
        assertEquals(BlastFilter.Line.CLEAR, line(bubble, centre, new Vec3(5, 64.5, 0.5)), "a target inside too");
    }

    @Test
    void underADomeTheGroundIsNotShielded() {
        Vec3 centre = new Vec3(2, 66, 2);
        assertEquals(BlastFilter.Line.CLEAR, line(dome, centre, new Vec3(2, 60, 2)), "straight down, under the open edge");
        assertEquals(BlastFilter.Line.LEAVES, line(dome, centre, new Vec3(2, 90, 2)), "through the roof");
    }

    @Test
    void aGroundDomeKeepsAGroundBlastOutOfTheGeneratorsLayer() {
        BulwarkFieldEngine.Shell ground = BulwarkFieldEngine.detachedShell(GENERATOR, ShellMesh.of(ShapeMesher.mesh(
                ShapeFit.ground(ShapeKind.DOME, 12, new double[]{0, 0, 1}, Math.toRadians(60), 0.6), 3000, 1.0)));
        Vec3 tntOutside = new Vec3(-13.5, 64.0625, 0.5);
        assertEquals(BlastFilter.Line.ENTERS, line(ground, tntOutside, new Vec3(-9.5, 64.5, 0.5)),
                "a block on the generator's layer, just inside the rim");
        assertEquals(BlastFilter.Line.ENTERS, line(ground, tntOutside, new Vec3(0.5, 64.5, 0.5)), "the generator");
        assertTrue(ground.contains(new Vec3(3.5, 64.0625, 0.5)), "a TNT on the ground inside is a blast inside");
        assertFalse(ground.contains(new Vec3(3.5, 63.5, 0.5)), "the ground under the field is not inside");
    }

    private static BlastFilter.Line line(BulwarkFieldEngine.Shell shell, Vec3 centre, Vec3 target) {
        return BlastFilter.line(shell.clipRaw(centre, target), centre, target);
    }
}
