package com.en001.bulwark.core;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.field.ShieldSizing;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneratorSizingTest {
    @Test
    void nativeGeneratorsExposeTheTableSettingsForEveryClass() {
        assertTrue(ShieldSizing.class.isAssignableFrom(BulwarkGeneratorBlockEntity.class));
        for (GeneratorClass cls : GeneratorClass.values()) {
            CoreAssembly field = new CoreAssembly();
            field.bindClass(cls);
            assertEquals(cls.defaultRadius(), field.sizingSettings(false).size());
            assertEquals(cls.maxRadius(), field.sizingSettings(false).maximum());
            field.setClassRadius(-50);
            assertEquals(Math.max(1, cls.minRadius()), field.classRadius());
            field.setClassRadius(500);
            assertEquals(cls.maxRadius(), field.classRadius());
            field.setClassRadius(Double.NaN);
            assertEquals(cls.maxRadius(), field.sizingSettings(false).size());
            if (!cls.vehicle()) {
                assertEquals(2, field.shipClearance());
                assertEquals(0, field.sizingSettings(true).maximum(), "fixed ship clearance has no slider");
            }
        }
    }

    @Test
    void hullClearanceCanBeZeroButGroundRadiusNeverCan() {
        CoreAssembly field = new CoreAssembly();
        field.bindClass(GeneratorClass.HULL);
        assertEquals(8, field.sizingSettings(true).maximum());
        for (double clearance : new double[]{0, 0.5, 1, 2, 8}) {
            field.setClassRadius(clearance);
            CoreAssembly restored = new CoreAssembly();
            restored.bindClass(GeneratorClass.HULL);
            restored.load(field.save());
            assertEquals(clearance, restored.shipClearance());
            assertEquals(clearance, restored.sizingSettings(true).size());
            assertEquals(Math.max(1, clearance), restored.sizingSettings(false).size());
        }
        field.setClassRadius(0.26);
        assertEquals(0.5, field.shipClearance());
        field.setClassRadius(Double.POSITIVE_INFINITY);
        assertEquals(0.5, field.shipClearance());
    }
}
