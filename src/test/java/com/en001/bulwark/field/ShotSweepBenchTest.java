package com.en001.bulwark.field;

import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ShotSweepBenchTest {
    @Tag("perf")
    @Test
    void fiveHundredShotsNearTwentyFields() {
        List<BulwarkFieldEngine.Shell> shells = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            double r = 16 + (i % 5) * 6;
            ShapeSpec spec = i % 2 == 0 ? ShapeSpec.sphere(0.5, 0.5, 0.5, r) : ShapeSpec.dome(0.5, 0, 0.5, r);
            shells.add(BulwarkFieldEngine.detachedShell(new BlockPos((i % 5) * 90, 64, (i / 5) * 90),
                    ShellMesh.of(ShapeMesher.mesh(spec, 4000, 1.0))));
        }
        Random rnd = new Random(5);
        Vec3[][] shots = new Vec3[500][];
        for (int i = 0; i < shots.length; i++) {
            Vec3 at = new Vec3(rnd.nextDouble() * 400 - 20, 50 + rnd.nextDouble() * 60, rnd.nextDouble() * 300 - 20);
            Vec3 move = new Vec3(rnd.nextGaussian(), rnd.nextGaussian() * 0.3, rnd.nextGaussian()).normalize()
                    .scale(rnd.nextBoolean() ? 3 : 12);
            shots[i] = new Vec3[]{at, at.add(move)};
        }
        int hits = 0;
        for (int warm = 0; warm < 50; warm++) {
            hits = tick(shells, shots);
        }
        int ticks = 400;
        long start = System.nanoTime();
        for (int t = 0; t < ticks; t++) {
            tick(shells, shots);
        }
        double msPerTick = (System.nanoTime() - start) / 1.0e6 / ticks;
        System.out.printf(Locale.ROOT, "[bench] 500 shots x 20 fields: %.3f ms per tick, %d crossings%n", msPerTick, hits);
        assertTrue(hits > 0, "some shots cross a field");
        assertTrue(msPerTick < 5.0, "a tick's sweep stays cheap: " + msPerTick + " ms");
    }

    private static int tick(List<BulwarkFieldEngine.Shell> shells, Vec3[][] shots) {
        int hits = 0;
        for (int i = 0; i < shots.length; i++) {
            double best = 2;
            for (BulwarkFieldEngine.Shell s : shells) {
                if (s.passes(i, 0)) {
                    continue;
                }
                double[] h = s.clipRaw(shots[i][0], shots[i][1]);
                if (h != null && h[0] < best) {
                    best = h[0];
                }
            }
            hits += best <= 1 ? 1 : 0;
        }
        return hits;
    }
}
