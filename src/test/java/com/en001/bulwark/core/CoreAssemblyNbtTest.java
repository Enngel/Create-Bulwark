package com.en001.bulwark.core;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CoreAssemblyNbtTest {
    static final String NBT_078 = "{Schema:1,Integrity:6500.0d,Fc:1200.0d,Temp:41.5d,Lockout:0,ColdStart:0,Transit:0,"
            + "Resonance:0.75d,Collapses:[L;],TotalCollapses:2,SectorFill:[I;10000,9000,10000,10000,8000,10000],SectorDown:0,"
            + "Gates:5,Power:2.0d,FeStored:150000.0d,Tuning:\"kinetic\"}";
    static final String NBT_079 = "{Schema:1,Integrity:4000.0d,Fc:0.0d,Lockout:0,ColdStart:0,Transit:0,Resonance:0.0d,"
            + "Collapses:[L;],TotalCollapses:0,Power:1.5d,SavedShapeType:\"create_bulwark:lance\",SavedShapeSize:2.0d,"
            + "SavedStyle:\"create_bulwark:hex\",SavedStyleColor:65280,SavedStyleOpacity:3.0f,SavedStyleSpeed:0.5f,"
            + "SavedStyleScale:8.0f,OuterSpent:0b}";

    private static CompoundTag parse(String snbt) throws Exception {
        return TagParser.parseTag(snbt);
    }

    private static CoreAssembly loaded(CompoundTag t) {
        CoreAssembly a = new CoreAssembly();
        a.load(t);
        return a;
    }

    @Test
    void a078CoreLoadsEverythingAndHasNoConfigurationYet() throws Exception {
        CoreAssembly a = loaded(parse(NBT_078));
        assertEquals(2.0, a.power(), 1e-9);
        assertEquals(150000, a.feStored(), 1e-6);
        assertFalse(a.config().configured(), "0.7.8 kept the configuration in the modules: adopt them at the first scan");
        assertEquals(0, a.config().loadedSchema());
        assertEquals(1, a.loadedSchema());
        CompoundTag out = a.save();
        assertEquals(CoreAssembly.SCHEMA, out.getInt("Schema"));
        assertTrue(out.contains("Field", 10));
        assertEquals(6500.0, out.getDouble("Integrity"), 1e-9);
        assertEquals("kinetic", out.getString("Tuning"));
        assertEquals(5, out.getInt("Gates"));
    }

    @Test
    void a079CoreKeepsItsCopyIncludingValuesTheOldCoreClampCut() throws Exception {
        CoreAssembly a = loaded(parse(NBT_079));
        FieldConfig c = a.config();
        assertTrue(c.configured());
        assertEquals(1, c.loadedSchema());
        assertEquals("create_bulwark:lance", c.shapeType());
        assertEquals(2.0, c.shapeSize(), 1e-9);
        assertEquals("create_bulwark:hex", c.styleId());
        assertEquals(0x00FF00, c.styleColor());
        assertEquals(3.0f, c.styleOpacity());
        assertEquals(0.5f, c.styleSpeed());
        assertEquals(8.0f, c.styleScale());
        assertEquals(1.5, a.power(), 1e-9);
    }

    @Test
    void everyOptionalValueSurvivesOnItsOwn() throws Exception {
        String[] alone = {"WardPos:4097L,WardStore:320.0d,WardHolding:0b", "WardPos:4097L,WardStore:90.0d,WardHolding:1b",
                "Protocol:\"fortify\",ProtocolNow:\"balanced\",ProtocolReady:1200L", "Gates:5", "Power:1.5d", "Tuning:\"kinetic\"",
                "Brownout:\"weaken\"", "PulsePriority:\"defense\"", "MultiCore:\"shared\"", "Overcharge:40.0d", "Fizzle:1b", "FeStored:900.0d"};
        for (String part : alone) {
            CompoundTag wanted = parse("{" + part + "}");
            CompoundTag full = new CoreAssembly().save();
            full.merge(wanted);
            CompoundTag out = loaded(full).save();
            for (String key : wanted.getAllKeys()) {
                assertEquals(wanted.get(key), out.get(key), part);
            }
        }
    }

    @Test
    void saveLoadSaveIsIdempotent() throws Exception {
        for (String fixture : new String[]{NBT_078, NBT_079}) {
            CompoundTag first = loaded(parse(fixture)).save();
            CompoundTag second = loaded(first).save();
            assertEquals(first, second, fixture);
            assertEquals(first.getCompound("Field"), loaded(second).save().getCompound("Field"));
        }
    }

    @Test
    void lastCollapseCauseSurvivesSaveAndOldCoresDefaultToNone() throws Exception {
        CoreAssembly a = loaded(parse("{LastCollapseReason:4b}"));
        assertEquals(com.en001.bulwark.network.FieldReport.COLLAPSE_PULSE, a.save().getByte("LastCollapseReason"));
        assertEquals(com.en001.bulwark.network.FieldReport.COLLAPSE_NONE, loaded(new CompoundTag()).save().getByte("LastCollapseReason"));
    }

    @Test
    void theNewCompoundWinsOverTheLegacyKeysAndTheLegacyKeysAreStillWritten() throws Exception {
        CoreAssembly a = loaded(parse(NBT_079));
        a.writeShapeSize(2.5);
        a.writeLook(0x123456, 0.4f, 2f, 1f);
        CompoundTag out = a.save();
        assertEquals(2.5, out.getDouble("SavedShapeSize"), 1e-9, "rollback to 0.7.12 keeps the look");
        out.putDouble("SavedShapeSize", 1.0);
        assertEquals(2.5, loaded(out).config().shapeSize(), 1e-9);
        assertEquals(0x123456, loaded(out).config().styleColor());
    }

    @Test
    void corruptValuesAreClampedOnLoad() throws Exception {
        CompoundTag t = parse("{SavedShapeSize:9999.0d,SavedStyleOpacity:-5.0f,SavedStyleScale:1000.0f,SavedStyleColor:-7,"
                + "SavedShapeType:\"this is not an id\",Power:77.0d,FeStored:-40.0d}");
        t.putFloat("SavedStyleSpeed", Float.NaN);
        CoreAssembly a = loaded(t);
        FieldConfig c = a.config();
        assertEquals(3.0, c.shapeSize(), 1e-9);
        assertEquals(StyleLimits.OPACITY_MIN, c.styleOpacity());
        assertEquals(StyleLimits.SCALE_MAX, c.styleScale());
        assertEquals(1f, c.styleSpeed(), "NaN falls back to the default");
        assertEquals(-1, c.styleColor());
        assertEquals("", c.shapeType(), "an id with spaces is dropped");
        assertEquals(3.0, a.power(), 1e-9);
        assertEquals(0, a.feStored(), 1e-9);
        CompoundTag field = new CompoundTag();
        field.putInt("Schema", 2);
        field.putDouble("Size", Double.NaN);
        field.putFloat("Opacity", Float.POSITIVE_INFINITY);
        CompoundTag t2 = new CompoundTag();
        t2.put("Field", field);
        FieldConfig c2 = loaded(t2).config();
        assertEquals(1.0, c2.shapeSize(), 1e-9);
        assertEquals(1f, c2.styleOpacity());
    }

    @Test
    void aNewCoreWithoutNbtStartsUnconfigured() {
        CoreAssembly a = loaded(new CompoundTag());
        assertFalse(a.config().configured());
        assertFalse(a.config().migrated());
        assertEquals("", a.config().shapeType());
    }

    @Test
    void corruptStoredAmountsLoadAsZero() {
        CompoundTag t = new CompoundTag();
        t.putDouble("Integrity", Double.NaN);
        t.putDouble("Fc", -50.0);
        t.putDouble("FeStored", Double.POSITIVE_INFINITY);
        t.putDouble("Resonance", Double.NaN);
        t.putDouble("Overcharge", Double.NEGATIVE_INFINITY);
        t.putDouble("Temp", Double.POSITIVE_INFINITY);
        CoreAssembly a = loaded(t);
        assertEquals(0.0, a.integrity());
        assertEquals(0.0, a.fcStored());
        assertEquals(0.0, a.feStored());
        assertEquals(0.0, a.resonance());
        assertEquals(0.0, a.overcharge());
        assertTrue(Double.isFinite(a.temperature()), "an infinite temperature is dropped (ambient is used)");
        CompoundTag out = a.save();
        for (String k : new String[]{"Integrity", "Fc", "FeStored", "Resonance"}) {
            assertTrue(Double.isFinite(out.getDouble(k)), k + " is saved finite");
        }
    }

    @Test
    void aRemovedLookInASaveLoadsAsItsReplacement() throws Exception {
        CoreAssembly a = loaded(parse(NBT_079.replace("create_bulwark:hex", "create_bulwark:holtzmann")));
        assertEquals("create_bulwark:kinetic_barrier", a.config().styleId());
    }

    @Test
    void brokenWaitsAndPerkMemoryAreClampedOnLoad() throws Exception {
        CoreAssembly a = loaded(parse("{Lockout:2147483647,ColdStart:-5,Transit:2147483647,SectorFill:[I;2147483647,-9,10000],"
                + "SectorDown:-1,PerkOwed:1.0d,PerkOwedStep:-3.0d,PerkDawnAt:9223372036854775807L,FleetShare:7.0d}"));
        CompoundTag out = a.save();
        assertTrue(out.getInt("Lockout") > 0 && out.getInt("Lockout") <= 72_000, "lockout " + out.getInt("Lockout"));
        assertEquals(0, out.getInt("ColdStart"));
        assertTrue(out.getInt("Transit") <= 72_000);
        assertEquals(1.0, out.getDouble("FleetShare"), 1e-9);
        for (int q : out.getIntArray("SectorFill")) {
            assertTrue(q >= 0 && q <= 10_000, "side fill " + q);
        }
        PerkState perk = new PerkState();
        perk.load(out);
        assertTrue(perk.due() > 0, "a debt without a pace is still paid");
    }
}
