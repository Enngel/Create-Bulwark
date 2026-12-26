package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DesignCapsTest {
    @Test
    void aClusterIsOneEventWithTheSameTotal() {
        ImpactAggregator agg = new ImpactAggregator();
        double total = 0;
        for (int i = 0; i < 20; i++) {
            agg.add("create_bulwark:explosive", 40, new double[]{i, 0, 0}, new double[]{0, 1, 0}, (byte) 0);
            total += 40;
        }
        agg.add("create_bulwark:kinetic", 4, null, null, (byte) 1);
        List<ImpactAggregator.Entry> out = agg.drain();
        assertEquals(2, out.size(), "one event per damage type");
        assertEquals("create_bulwark:explosive", out.get(0).damageType(), "in the order the types first hit");
        assertEquals(total, out.get(0).damage(), 1e-9, "the summed damage: the same total");
        assertEquals(20, out.get(0).hits());
        assertEquals(19, out.get(0).at()[0], 1e-9, "the last hit's point");
        assertEquals(1, out.get(1).flags());
        assertTrue(agg.isEmpty(), "drained");
    }

    @Test
    void fieldsTakeTurnsStartingFirst() {
        Set<Integer> starts = new HashSet<>();
        for (long t = 100; t < 105; t++) {
            starts.add(PassageConfig.rotationStart(t, 5));
        }
        assertEquals(5, starts.size(), "over 5 ticks each of 5 fields starts once");
        assertEquals(0, PassageConfig.rotationStart(7, 0));
        assertEquals(2, PassageConfig.rotationStart(-3, 5), "never negative");
    }

    @Test
    void theDefaultsChangeNothingForAnUnlimitedServer() {
        assertEquals(0, com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.MAX_FIELDS_PER_OWNER));
        assertTrue(PassageConfig.globalEntityChecksPerTick() >= PassageConfig.entityChecksPerTick() * 16,
                "the global budget only matters with many busy fields");
    }
}
