package com.en001.bulwark.shape;

import com.en001.bulwark.content.shape.ShapeSource;
import com.en001.bulwark.core.EnergyEstimate;
import com.en001.bulwark.core.EnergyModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SizeRangeTest {
    @Test
    void oneRangeEverywhere() {
        assertEquals(0.5, SizeRange.clamp(0.1), 1e-9);
        assertEquals(3.0, SizeRange.clamp(9), 1e-9);
        assertEquals(1.25, SizeRange.clamp(1.24), 1e-9);
        assertEquals(1.0, SizeRange.clamp(Double.NaN), 1e-9);
        assertEquals(SizeRange.clamp(2.37), ShapeSource.clampSize(2.37), 1e-12, "the lens and the range agree");
        assertEquals(11, SizeRange.TABLE_POINTS);
        assertEquals(0.5, SizeRange.tableSize(0), 1e-9);
        assertEquals(3.0, SizeRange.tableSize(SizeRange.TABLE_POINTS - 1), 1e-9);
    }

    @Test
    void interpolatesTheMeasuredTable() {
        float[] t = new float[SizeRange.TABLE_POINTS];
        for (int i = 0; i < t.length; i++) {
            t[i] = (float) (100 * SizeRange.tableSize(i));
        }
        assertEquals(100, SizeRange.interpolate(t, 1.0), 1e-4);
        assertEquals(115, SizeRange.interpolate(t, 1.15), 1e-4);
        assertEquals(300, SizeRange.interpolate(t, 3.0), 1e-4);
        assertTrue(Double.isNaN(SizeRange.interpolate(new float[0], 1.0)));
        t[4] = Float.NaN;
        assertTrue(Double.isNaN(SizeRange.interpolate(t, 1.5)));
    }

    @Test
    void aCappedRadiusNoLongerPromisesAPriceTheServerDoesNotCharge() {
        double area = 2 * Math.PI * 64 * 64;
        double upkeep = EnergyModel.upkeep(area, 1, 1, 20, 1.25, 2);
        assertEquals(upkeep, EnergyEstimate.afterArea(upkeep, area, area, 2, 3, 1, 1, 1.25, 2), 1e-6);
        assertTrue(EnergyEstimate.after(upkeep, 2, 3, 1, 1, 1.25, 2) > 2 * upkeep);
        double a1 = 402, a2 = 905;
        double now = EnergyModel.upkeep(a1, 1, 1, 20, 1.25, 2);
        assertEquals(EnergyModel.upkeep(a2, 2, 1, 20, 1.25, 2), EnergyEstimate.afterArea(now, a1, a2, 1, 1.5, 1, 2, 1.25, 2), 1e-6);
        assertEquals(EnergyEstimate.after(now, 1, 2, 1, 1, 1.25, 2), EnergyEstimate.afterArea(now, Double.NaN, a2, 1, 2, 1, 1, 1.25, 2), 1e-9);
    }
}
