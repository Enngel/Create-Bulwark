package com.en001.bulwark.core;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrystalUsesTest {
    @AfterEach
    void restore() {
        CrystalUses.setTable(null);
    }

    @Test
    void knownCrystalItemsHaveRealUses() {
        assertTrue(CrystalUses.containsAmethyst("minecraft:amethyst_shard+-"));
        assertTrue(CrystalUses.containsRoseQuartz("-+create:rose_quartz"));
        assertFalse(CrystalUses.containsAmethyst("-+-"));
        assertEquals(1.10, CrystalUses.integrityMultiplier("minecraft:amethyst_shard+-"), 1e-9);
        assertEquals(1.10, CrystalUses.regenMultiplier("-+create:rose_quartz"), 1e-9);
        assertEquals(1.0, CrystalUses.integrityMultiplier("minecraft:diamond+-"), 1e-9);
    }

    @Test
    void aSubstringOfAKnownIdNeverMatches() {
        assertFalse(CrystalUses.containsAmethyst("othermod:minecraft:amethyst_shard_extra+-"));
        assertFalse(CrystalUses.containsAmethyst("minecraft:amethyst_shard_extra+-"));
        assertEquals(1.0, CrystalUses.integrityMultiplier("minecraft:amethyst_shard_extra+-"), 1e-9);
        assertEquals(1.0, CrystalUses.regenMultiplier("create:rose_quartz_lamp+-"), 1e-9);
    }

    @Test
    void theSameItemTwiceCountsOnceAndDifferentCrystalsMultiply() {
        assertEquals(1.10, CrystalUses.integrityMultiplier("minecraft:amethyst_shard+minecraft:amethyst_shard"), 1e-9);
        assertEquals(1.10, CrystalUses.integrityMultiplier("minecraft:amethyst_shard+create:rose_quartz"), 1e-9);
        assertEquals(1.10, CrystalUses.regenMultiplier("minecraft:amethyst_shard+create:rose_quartz"), 1e-9);
    }

    @Test
    void theLoadedDataReplacesTheBuiltInTable() {
        CrystalUses.setTable(Map.of("minecraft:diamond", new CrystalUses.Bonus(1.25, 1.05)));
        assertEquals(1.25, CrystalUses.integrityMultiplier("minecraft:diamond+-"), 1e-9);
        assertEquals(1.05, CrystalUses.regenMultiplier("-+minecraft:diamond"), 1e-9);
        assertEquals(1.0, CrystalUses.integrityMultiplier("minecraft:amethyst_shard+-"), 1e-9, "a datapack can remove a bonus");
    }

    @Test
    void emptyOrMissingKeysHaveNoBonus() {
        assertEquals(1.0, CrystalUses.integrityMultiplier(""), 1e-9);
        assertEquals(1.0, CrystalUses.integrityMultiplier(null), 1e-9);
        assertEquals(1.0, CrystalUses.regenMultiplier("-+-"), 1e-9);
    }
}
