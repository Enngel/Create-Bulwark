package com.en001.bulwark.content.module;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleLinkTest {
    private static final BlockPos ONE = new BlockPos(3, -60, 7), TWO = new BlockPos(-20, 64, 1);

    private static ModuleLink claimed(BlockPos core, long now, int depth) {
        ModuleLink l = new ModuleLink();
        assertTrue(l.canClaim(core, now, depth));
        assertTrue(l.claim(core, now, depth));
        return l;
    }

    @Test
    void aClaimIsToldOnceAndSoIsTheCut() {
        ModuleLink l = claimed(ONE, 1000, 2);
        assertFalse(l.claim(ONE, 1020, 2), "the same claim again is no news");
        assertFalse(l.lapse(1079));
        assertEquals(ONE, l.field());
        assertTrue(l.lapse(1080), "60 ticks after the last claim");
        assertFalse(l.lapse(1090), "told once");
        assertNull(l.field());
        assertEquals(ONE, l.core(), "permissions still ask the last generator");
        assertFalse(l.connected(1090));
        assertFalse(l.live(1090));
        assertTrue(l.claim(ONE, 1100, 2), "joined again: news");
        assertEquals(ONE, l.field());
        assertTrue(l.connected(1100));
        assertFalse(l.claim(ONE, 1120, 2));
    }

    @Test
    void anotherGeneratorTakesItOnlyWhenCloserOrFree() {
        ModuleLink l = claimed(ONE, 1000, 2);
        assertFalse(l.canClaim(TWO, 1010, 2));
        assertTrue(l.canClaim(TWO, 1010, 1));
        assertTrue(l.canClaim(TWO, 1010, -1), "a fleet leader");
        assertTrue(l.canClaim(TWO, 1060, 9), "the last claim ran out");
        assertTrue(l.claim(TWO, 1060, 9));
        assertEquals(TWO, l.field());
    }

    @Test
    void aModuleJustLoadedWaitsForTheFirstScan() {
        CompoundTag saved = new CompoundTag();
        claimed(ONE, 1000, 0).write(saved, "Core");
        ModuleLink l = new ModuleLink();
        l.read(saved, "Core");
        l.loaded(5000);
        assertTrue(l.connected(5099));
        assertFalse(l.live(5000), "but nothing moves energy before the scan");
        assertFalse(l.lapse(5099), "no flicker while the generator loads");
        assertEquals(ONE, l.field());
        assertTrue(l.lapse(5100));
    }

    @Test
    void aCutModuleStaysCutWhenItLoads() {
        ModuleLink l = claimed(ONE, 1000, 0);
        assertTrue(l.lapse(2000));
        for (boolean asLong : new boolean[]{false, true}) {
            CompoundTag tag = new CompoundTag();
            if (asLong) {
                l.writeLong(tag, "Core");
            } else {
                l.write(tag, "Core");
            }
            ModuleLink loaded = new ModuleLink();
            loaded.read(tag, "Core");
            loaded.loaded(3000);
            assertEquals(ONE, loaded.core());
            assertNull(loaded.field());
            assertFalse(loaded.connected(3001), "5 s of grace are for modules that were connected");
            assertFalse(loaded.lapse(9000), "the clients know already");
            assertTrue(loaded.claim(ONE, 3020, 0));
        }
    }

    @Test
    void savesOfOlderVersionsLoadConnected() {
        CompoundTag asLong = new CompoundTag(), none = new CompoundTag();
        asLong.putLong("Core", ONE.asLong());
        ModuleLink l = new ModuleLink();
        l.read(asLong, "Core");
        assertEquals(ONE, l.field());
        l.read(none, "Core");
        assertNull(l.core());
        assertFalse(l.lapse(1_000_000), "never connected, never cut");
        l.write(none, "Core");
        l.writeLong(none, "Core");
        assertTrue(none.isEmpty());
    }
}
