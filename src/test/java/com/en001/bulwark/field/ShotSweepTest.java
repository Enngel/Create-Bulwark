package com.en001.bulwark.field;

import com.en001.bulwark.core.PassageMath;
import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShotSweepTest {
    private static final double EPS = 1e-9;

    @Test
    void aFastShotChecksEveryOverlappingFieldInTravelOrder() {
        ShellMesh mesh = ShellMesh.of(ShapeMesher.mesh(ShapeSpec.sphere(0.5, 0.5, 0.5, 20), 3000, 1));
        List<BulwarkFieldEngine.Shell> shells = new ArrayList<>();
        for (int x : new int[]{5, 0, 3, 2, 4, 1}) {
            shells.add(BulwarkFieldEngine.detachedShell(new BlockPos(x, 0, 0), mesh));
        }
        Vec3 from = new Vec3(-200, 3, 2);
        Vec3 to = new Vec3(200, 3, 2);
        var hits = ShotSweep.crossings(shells, 17, 100, from, to);
        assertEquals(6, hits.size());
        for (int i = 0; i < hits.size(); i++) {
            assertEquals(i, hits.get(i).shell().generator.getX());
            if (i < 4) {
                hits.get(i).shell().allowThrough(17, 100);
            }
        }
        var actual = ShotSweep.crossings(shells, 17, 100, from, to);
        assertEquals(2, actual.size(), "the post-tick pass skips only those shells already paid for");
        assertEquals(4, actual.getFirst().shell().generator.getX());
        assertEquals(6, ShotSweep.crossings(shells, 18, 100, from, to).size());
        assertEquals(6, ShotSweep.crossings(shells, 17, 102, from, to).size());
    }

    @Test
    void aShipThatOvertakesAShotIsEnteredByIt() {
        ShellMesh mesh = ShellMesh.of(ShapeMesher.mesh(ShapeSpec.sphere(0.5, 0.5, 0.5, 5), 3000, 1));
        BlockPos core = new BlockPos(20_000_000, 128, 20_000_000);
        Vec3 there = new Vec3(20_000_000.5, 128.5, 20_000_000.5);
        Pose3d last = new Pose3d(new Vector3d(100, 80, 100), new Quaterniond().rotateY(Math.PI / 2), new Vector3d(20_000_000.5, 128.5, 20_000_000.5), new Vector3d(1));
        Pose3d now = new Pose3d(new Vector3d(101, 80, 100), new Quaterniond().rotateY(Math.PI / 2), new Vector3d(20_000_000.5, 128.5, 20_000_000.5), new Vector3d(1));
        var shell = BulwarkFieldEngine.detachedShell(core, mesh, ship(last, now));
        Vec3 from = new Vec3(105.6, 80, 100), to = from.add(0.2, 0, 0);
        var hit = ShotSweep.crossings(List.of(shell), 17, 100, from, to).getFirst();
        Vec3 normal = shell.hit(hit.raw()).normal(), past = shell.past(from, to);
        assertEquals(0, past.distanceTo(new Vec3(-0.8, 0, 0)), 1e-6, "past the shell: " + past);
        assertTrue(normal.x > 0.9 && PassageMath.incoming(past.x, past.y, past.z, normal.x, normal.y, normal.z), "normal " + normal);
        assertFalse(shell.contains(new Vec3(95.6, 80, 100)), "half a block behind the stern");
        assertTrue(shell.contains(new Vec3(96.6, 80, 100)) && shell.contains(new Vec3(105.6, 80, 100)), "inside, at the stern and at the bow");
        assertNotNull(shell.clipNow(new Vec3(95.6, 80, 100), new Vec3(101, 80, 100)));
        var fresh = BulwarkFieldEngine.detachedShell(core, mesh, ship(null, now));
        assertEquals(0, fresh.past(from, to).distanceTo(new Vec3(0.2, 0, 0)), 1e-6);
        assertEquals(1, ShotSweep.crossings(List.of(fresh), 17, 100, new Vec3(110, 80, 100), new Vec3(101, 80, 100)).size());
        assertEquals(to.subtract(from), BulwarkFieldEngine.detachedShell(core, mesh).past(from, to));
        var turning = BulwarkFieldEngine.detachedShell(core, mesh, ship(new Pose3d(new Vector3d(100, 80, 100), new Quaterniond(), new Vector3d(there.x, there.y, there.z), new Vector3d(1)),
                new Pose3d(new Vector3d(100, 80, 100), new Quaterniond().rotateY(0.1), new Vector3d(there.x, there.y, there.z), new Vector3d(1))));
        Vec3 hangs = new Vec3(105.6, 80, 100), slides = turning.past(hangs, hangs);
        assertEquals(5.6 * 2 * Math.sin(0.05), slides.length(), 1e-6, "past the turning shell: " + slides);
        Vec3 v = ShotSweep.reflected(new Vec3(0.2, 0, 0).subtract(1, 0, 0), new Vec3(1, 0, 0), past).add(1, 0, 0);
        assertEquals(1.8, v.x, EPS);
    }

    private static SubLevelAccess ship(Pose3d last, Pose3d now) {
        return (SubLevelAccess) java.lang.reflect.Proxy.newProxyInstance(ShotSweepTest.class.getClassLoader(), new Class<?>[]{SubLevelAccess.class},
                (self, m, args) -> m.getName().equals("lastPose") ? last : m.getName().equals("logicalPose") ? now : null);
    }

    @Test
    void aTinyMoveAcrossARealTriangleIsStillAHit() {
        ShellMesh mesh = ShellMesh.of(ShapeMesher.mesh(ShapeSpec.sphere(0.5, 0.5, 0.5, 20), 3000, 1));
        var shell = BulwarkFieldEngine.detachedShell(BlockPos.ZERO, mesh);
        Vec3 at = shell.clip(new Vec3(-30, 3, 2), new Vec3(0, 3, 2)).orElseThrow().world();
        Vec3 left = at.add(-1e-7, 0, 0), right = at.add(1e-7, 0, 0);
        assertEquals(1, ShotSweep.crossings(List.of(shell), 17, 100, left, right).size());
        assertEquals(1, ShotSweep.crossings(List.of(shell), 17, 100, right, left).size());
        assertEquals(0, ShotSweep.crossings(List.of(shell), 17, 100, at, at).size());
    }

    @Test
    void aShotComingInGoesBackOut() {
        Vec3 v = ShotSweep.reflected(new Vec3(2, 0.3, 0), new Vec3(-1, 0, 0), new Vec3(2, 0.3, 0));
        assertVec(-2, 0.3, 0, v);
    }

    @Test
    void aShotTurnedBackOnItsWayOutGoesBackIn() {
        Vec3 v = ShotSweep.reflected(new Vec3(2, 0, 0), new Vec3(1, 0, 0), new Vec3(2, 0, 0));
        assertVec(-2, 0, 0, v);
    }

    @Test
    void aGlancingShotKeepsItsSpeedAndItsSlide() {
        Vec3 v = ShotSweep.reflected(new Vec3(1, -1, 0), new Vec3(0, 1, 0), new Vec3(1, -1, 0));
        assertVec(1, 1, 0, v);
    }

    @Test
    void aShotAlreadyGoingBackIsLeftAlone() {
        Vec3 v = ShotSweep.reflected(new Vec3(-1, 0, 0), new Vec3(-1, 0, 0), new Vec3(2, 0, 0));
        assertVec(-1, 0, 0, v);
    }

    @Test
    void aShellWithoutANormalSendsTheShotBackAlongItsPath() {
        Vec3 v = ShotSweep.reflected(new Vec3(0, 0, 3), Vec3.ZERO, new Vec3(0, 0, 3));
        assertVec(0, 0, -3, v);
    }

    private static void assertVec(double x, double y, double z, Vec3 v) {
        assertEquals(x, v.x, EPS);
        assertEquals(y, v.y, EPS);
        assertEquals(z, v.z, EPS);
    }
}
