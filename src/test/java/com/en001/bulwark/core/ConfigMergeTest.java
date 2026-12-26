package com.en001.bulwark.core;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigMergeTest {
    private static final String LANCE = "create_bulwark:lance", BUBBLE = "create_bulwark:bubble";

    private static ConfigMerge.Modules lens(String type, double size) {
        return new ConfigMerge.Modules(true, type, size, false, "", ConfigMerge.Look.DEFAULT, false, "", 1.0, ConfigMerge.Look.DEFAULT);
    }

    private static ConfigMerge.Modules table(String legacyType, double legacySize, ConfigMerge.Look look) {
        return new ConfigMerge.Modules(false, "", 1.0, false, "", ConfigMerge.Look.DEFAULT, true, legacyType, legacySize, look);
    }

    private static FieldConfig configured(String type, double size) {
        FieldConfig c = new FieldConfig();
        c.setShapeType(type);
        c.setShapeSize(size);
        c.setStyleId("create_bulwark:hex");
        c.setLook(0x00FF00, 0.5f, 2f, 3f);
        c.setMigrated();
        return c;
    }

    @Test
    void aNewEmptyTableNeverOverwritesTheCoresCopy() {
        FieldConfig c = configured(LANCE, 2.0);
        c.setTypeGrandfathered(true);
        ConfigMerge.Result r = ConfigMerge.scan(c, table("", 1.0, ConfigMerge.Look.DEFAULT));
        assertEquals(LANCE, r.type());
        assertEquals(2.0, c.shapeSize(), 1e-9);
        assertEquals("create_bulwark:hex", c.styleId());
        assertEquals(0.5f, c.styleOpacity());
        assertFalse(r.changed());
    }

    @Test
    void aNewEmptyLensOrProjectorNeverOverwritesTheCoresCopy() {
        FieldConfig c = configured(LANCE, 2.0);
        c.setTypeGrandfathered(true);
        ConfigMerge.Modules m = new ConfigMerge.Modules(true, "", 1.0, true, "", ConfigMerge.Look.DEFAULT, false, "", 1.0,
                ConfigMerge.Look.DEFAULT);
        ConfigMerge.Result r = ConfigMerge.scan(c, m);
        assertEquals(LANCE, r.type(), "an empty lens keeps the grandfathered type");
        assertEquals(ConfigMerge.TypeLock.NEEDS_CARD, r.typeLock());
        assertEquals(2.0, c.shapeSize(), 1e-9);
        assertEquals("create_bulwark:hex", r.styleId());
        assertEquals(0x00FF00, c.styleColor());
        assertFalse(r.changed());
    }

    @Test
    void theLensCardIsTheTypeAndEndsGrandfathering() {
        FieldConfig c = configured(LANCE, 1.5);
        c.setTypeGrandfathered(true);
        ConfigMerge.Result r = ConfigMerge.scan(c, lens(BUBBLE, 1.0));
        assertEquals(BUBBLE, r.type());
        assertEquals(ConfigMerge.TypeLock.CARD, r.typeLock());
        assertEquals(BUBBLE, c.shapeType());
        assertFalse(c.typeGrandfathered());
        assertEquals(1.5, c.shapeSize(), 1e-9, "the lens's own size is a mirror, never read");
        assertTrue(r.changed());
        ConfigMerge.Result gone = ConfigMerge.scan(c, ConfigMerge.Modules.none());
        assertEquals("", gone.type());
        assertEquals(ConfigMerge.TypeLock.NEEDS_LENS, gone.typeLock());
        assertEquals(BUBBLE, c.shapeType());
        assertEquals(BUBBLE, ConfigMerge.scan(c, lens(BUBBLE, 1.0)).type());
    }

    @Test
    void withoutALensANewFieldUsesTheBaseShield() {
        FieldConfig c = new FieldConfig();
        ConfigMerge.Result r = ConfigMerge.scan(c, table("", 1.0, ConfigMerge.Look.DEFAULT));
        assertEquals("", r.type());
        assertEquals(ConfigMerge.TypeLock.NEEDS_LENS, r.typeLock());
        assertFalse(c.typeGrandfathered());
    }

    @Test
    void aPre0713TableTypeIsGrandfatheredNotReset() {
        CompoundTag nbt = new CompoundTag();
        nbt.putString("SavedShapeType", LANCE);
        nbt.putDouble("SavedShapeSize", 2.0);
        FieldConfig c = FieldConfig.load(nbt);
        ConfigMerge.Result r = ConfigMerge.scan(c, table(LANCE, 2.0, ConfigMerge.Look.DEFAULT));
        assertEquals(LANCE, r.type(), "the field keeps its shape after the update");
        assertEquals(ConfigMerge.TypeLock.NEEDS_LENS, r.typeLock(), "...but it is locked until a lens takes over");
        assertTrue(c.typeGrandfathered());
        assertTrue(r.clearTableLegacy());
        ConfigMerge.Result again = ConfigMerge.scan(c, table("", 1.0, ConfigMerge.Look.DEFAULT));
        assertEquals(LANCE, again.type());
        assertFalse(again.changed());
        assertFalse(again.clearTableLegacy());
    }

    @Test
    void aTableTypeMissingFromTheCoreCopyMovesOnce() {
        CompoundTag nbt = new CompoundTag();
        nbt.putDouble("SavedShapeSize", 1.0);
        FieldConfig c = FieldConfig.load(nbt);
        ConfigMerge.Result r = ConfigMerge.scan(c, table(BUBBLE, 1.0, ConfigMerge.Look.DEFAULT));
        assertEquals(BUBBLE, r.type());
        assertEquals(BUBBLE, c.shapeType());
        assertTrue(c.typeGrandfathered());
    }

    @Test
    void aLegacyTableTypeIsIgnoredWhenARealLensHasACard() {
        CompoundTag nbt = new CompoundTag();
        nbt.putString("SavedShapeType", BUBBLE);
        FieldConfig c = FieldConfig.load(nbt);
        ConfigMerge.Modules m = new ConfigMerge.Modules(true, BUBBLE, 1.0, false, "", ConfigMerge.Look.DEFAULT, true, LANCE, 1.0,
                ConfigMerge.Look.DEFAULT);
        ConfigMerge.Result r = ConfigMerge.scan(c, m);
        assertEquals(BUBBLE, r.type());
        assertFalse(c.typeGrandfathered());
        assertTrue(r.clearTableLegacy());
    }

    @Test
    void a078CoreAdoptsWhatItsModulesHeldOnce() {
        FieldConfig c = FieldConfig.load(new CompoundTag());
        assertFalse(c.configured());
        ConfigMerge.Look look = new ConfigMerge.Look("create_bulwark:hex", 0x112233, 2f, 0.5f, 4f);
        ConfigMerge.Modules m = new ConfigMerge.Modules(true, LANCE, 2.5, true, "", look, false, "", 1.0, ConfigMerge.Look.DEFAULT);
        ConfigMerge.Result r = ConfigMerge.scan(c, m);
        assertEquals(LANCE, r.type());
        assertEquals(2.5, c.shapeSize(), 1e-9);
        assertEquals("create_bulwark:hex", c.styleId());
        assertEquals(4f, c.styleScale());
        assertTrue(c.configured());
        ConfigMerge.Look other = new ConfigMerge.Look("create_bulwark:plain", 0x445566, 1f, 1f, 1f);
        ConfigMerge.scan(c, new ConfigMerge.Modules(true, LANCE, 1.0, true, "", other, false, "", 1.0, ConfigMerge.Look.DEFAULT));
        assertEquals(2.5, c.shapeSize(), 1e-9);
        assertEquals("create_bulwark:hex", c.styleId());
    }

    @Test
    void theProjectorCardSetsTheStyleIdButNotTheNumbers() {
        FieldConfig c = configured("", 1.0);
        ConfigMerge.Modules m = new ConfigMerge.Modules(false, "", 1.0, true, "create_bulwark:aurora",
                new ConfigMerge.Look("create_bulwark:aurora", -1, 1f, 1f, 1f), false, "", 1.0, ConfigMerge.Look.DEFAULT);
        ConfigMerge.Result r = ConfigMerge.scan(c, m);
        assertEquals("create_bulwark:aurora", r.styleId());
        assertEquals(0.5f, c.styleOpacity(), "numbers stay the core's");
        assertTrue(r.changed());
    }
}
