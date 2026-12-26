package com.en001.bulwark.core;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SectorsPerFieldTest {
    private static void set(CoreAssembly a, String field, double v) throws Exception {
        Field f = CoreAssembly.class.getDeclaredField(field);
        f.setAccessible(true);
        f.setDouble(a, v);
    }

    @Test
    void anOlderFieldTakesTheServerValueAndThenKeepsItsOwn() {
        FieldConfig c = FieldConfig.load(new CompoundTag());
        assertFalse(c.sectorsSet());
        assertTrue(c.sectorsEnabled(true), "until set, the server value");
        assertFalse(c.sectorsEnabled(false));
        c.setSectors(false);
        assertTrue(c.sectorsSet());
        assertFalse(c.sectorsEnabled(true), "its own value wins over the server's from then on");
    }

    @Test
    void roundTripsInNbtAndAbsentMeansNotSet() {
        FieldConfig c = new FieldConfig();
        c.setSectors(true);
        CompoundTag t = new CompoundTag();
        c.save(t);
        assertTrue(FieldConfig.load(t).sectorsEnabled(false));
        CompoundTag t2 = new CompoundTag();
        new FieldConfig().save(t2);
        assertFalse(FieldConfig.load(t2).sectorsSet());
        assertFalse(c.setSectors(true), "no change");
        assertFalse(c.configured(), "a sector setting is not an adoption of module values");
    }

    @Test
    void switchingOnSplitsTheIntegrityAndOffJoinsItWithoutLoss() throws Exception {
        CoreAssembly a = new CoreAssembly();
        set(a, "maxIntegrity", 12000);
        set(a, "integrity", 7500);
        assertTrue(a.setSectorMode(true));
        assertTrue(a.sectorMode());
        assertEquals(7500, a.sectors().total(), 1e-6, "the six pools hold the whole integrity");
        for (int i = 0; i < SectorModel.COUNT; i++) {
            assertFalse(a.sectors().down(i), "every side starts open again");
            assertEquals(7500.0 / 12000, a.sectors().fill(i), 1e-6);
        }
        Field sf = CoreAssembly.class.getDeclaredField("sectors");
        sf.setAccessible(true);
        SectorModel raw = (SectorModel) sf.get(a);
        raw.damage(0, 1000, 0);
        set(a, "integrity", raw.total());
        assertTrue(a.setSectorMode(false));
        assertFalse(a.sectorMode());
        assertEquals(6500, a.integrity(), 1e-6);
        assertFalse(a.setSectorMode(false), "already off");
    }
}
