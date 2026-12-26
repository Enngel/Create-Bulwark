package com.en001.bulwark.field;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShieldStopsTest {
    @Test
    void defaultsAreWellFormedAndUnique() {
        assertEquals(ShieldStops.DEFAULTS.size(), new HashSet<>(ShieldStops.DEFAULTS).size(), "no duplicates");
        for (String n : ShieldStops.DEFAULTS) {
            assertTrue(n.matches("[a-z][a-z0-9_]*(\\.[a-z0-9_]+)*\\.[A-Z][A-Za-z0-9_$]*"), "a fully qualified class name: " + n);
            assertFalse(n.contains("Visual"), "visual-only effects are left out: " + n);
            assertFalse(n.endsWith("EntityBoulderSculptor"), "the boulder sculptor is a building effect, not a weapon");
        }
    }

    @Test
    void defaultsCoverTheThreeModsFromTheScan() {
        String all = String.join(" ", ShieldStops.DEFAULTS);
        assertTrue(all.contains("com.bobmowzie.mowziesmobs."));
        assertTrue(all.contains("net.sweenus.simplyswords."));
        assertTrue(all.contains("com.drmangotea.tfmg."));
    }

    @Test
    void configEntriesAreTrimmedAndBlanksDropped() {
        List<String> raw = Arrays.asList("  a.b.C  ", "", "   ", null, "d.e.F");
        assertEquals(List.of("a.b.C", "d.e.F"), ShieldStops.normalise(raw));
        assertEquals(List.of(), ShieldStops.normalise(List.of()));
    }
}
