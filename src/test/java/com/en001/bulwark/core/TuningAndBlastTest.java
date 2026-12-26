package com.en001.bulwark.core;

import com.en001.bulwark.damage.DamagePipeline;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TuningAndBlastTest {
    @Test
    void balancedChangesNothing() {
        for (String t : new String[]{"create_bulwark:kinetic", "create_bulwark:explosive", "create_bulwark:energy", "create_bulwark:fluid"}) {
            assertEquals(1.0, Tuning.BALANCED.multiplier(t), 1e-9, t);
        }
    }

    @Test
    void tuningIsStrongAgainstItsFamilyAndWeakAgainstTheOthers() {
        assertEquals(Tuning.STRONG, Tuning.EXPLOSIVE.multiplier("create_bulwark:explosive"), 1e-9);
        assertEquals(Tuning.WEAK, Tuning.EXPLOSIVE.multiplier("create_bulwark:kinetic"), 1e-9);
        assertEquals(Tuning.WEAK, Tuning.EXPLOSIVE.multiplier("create_bulwark:energy"), 1e-9);
        assertEquals(Tuning.STRONG, Tuning.KINETIC.multiplier("create_bulwark:piercing"), 1e-9, "AP shells are kinetic");
        assertEquals(Tuning.STRONG, Tuning.ENERGY.multiplier("create_bulwark:thermal"), 1e-9, "lasers and fire are energy");
        assertEquals(1.0, Tuning.KINETIC.multiplier("create_bulwark:fluid"), 1e-9, "fluid is never tuned");
        assertNull(Tuning.family("create_bulwark:environmental"));
        assertTrue(Tuning.STRONG < 1 && Tuning.WEAK > 1, "strength is always paid for");
    }

    @Test
    void presetsCycleAndSurviveBadIds() {
        assertEquals(Tuning.KINETIC, Tuning.BALANCED.next());
        assertEquals(Tuning.BALANCED, Tuning.ENERGY.next());
        assertEquals(Tuning.BALANCED, Tuning.byId(99));
        assertEquals(Tuning.BALANCED, Tuning.byId(-1));
    }

    @Test
    void explosionsUseUncappedRawDamageWithConservativeFalloff() {
        double he8 = DamagePipeline.blastDamage(20 * 8 * 8, 8, 0);
        double he12 = DamagePipeline.blastDamage(20 * 12 * 12, 12, 0);
        assertEquals(1280, he8, 1e-9);
        assertEquals(2880, he12, 1e-9);

        double tnt = DamagePipeline.blastDamage(20 * 4 * 4, 4, 0);
        assertEquals(320, tnt, 1e-9);

        assertEquals(1280, DamagePipeline.blastDamage(1280, 8, 2), 1e-9);
        assertEquals(800, DamagePipeline.blastDamage(1280, 8, 4), 1e-9);
        assertEquals(320, DamagePipeline.blastDamage(1280, 8, 6), 1e-9);
        assertEquals(320, DamagePipeline.blastDamage(1280, 8, 16), 1e-9);
        assertEquals(0, DamagePipeline.blastDamage(1280, 8, 16.01), 1e-9);
        assertEquals(0, DamagePipeline.blastDamage(1280, 8, 34.6), 1e-9);
    }
}
