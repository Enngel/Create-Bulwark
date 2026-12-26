package com.en001.bulwark.field;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BlastCostTest {
    @Test
    void tracingAndAirSamplingCanShareOneBlockStateLookupPerCandidate() {
        BlockPos air = new BlockPos(0, 70, 0);
        BlockPos solid = new BlockPos(1, 70, 0);
        List<BlockPos> candidates = List.of(air, solid, air);
        AtomicInteger reads = new AtomicInteger();
        BlastCost.AirTargets snapshot = BlastCost.AirTargets.capture(candidates, pos -> {
            reads.incrementAndGet();
            return pos.equals(air);
        });

        assertEquals(2, snapshot.count());
        assertEquals(1, snapshot.remaining(List.of(solid, air)));
        assertEquals(1, snapshot.positions().size());
        assertEquals(candidates.size(), reads.get());
    }
}
