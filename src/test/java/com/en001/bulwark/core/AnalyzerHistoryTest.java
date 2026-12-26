package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AnalyzerHistoryTest {
    @Test
    void keepsTheLastSixtySamplesOldestFirst() {
        AnalyzerHistory h = new AnalyzerHistory();
        assertEquals(0, h.series(AnalyzerHistory.INTEGRITY).length);
        for (int i = 0; i < 75; i++) {
            h.push(i / 100f, 0.5f, 2f, i);
        }
        assertEquals(AnalyzerHistory.LENGTH, h.size());
        float[] integ = h.series(AnalyzerHistory.INTEGRITY);
        assertEquals(0.15f, integ[0], 1e-6);
        assertEquals(0.74f, integ[59], 1e-6);
        assertEquals(1f, h.series(AnalyzerHistory.FE)[10], 1e-6, "shares are clamped to 0..1");
        assertEquals(74f, h.series(AnalyzerHistory.TEMPERATURE)[59], 1e-6, "temperature is not clamped");
    }

    @Test
    void aShortHistoryIsReturnedAsIs() {
        AnalyzerHistory h = new AnalyzerHistory();
        h.push(0.2f, Float.NaN, -1f, 30f);
        h.push(0.3f, 1f, 0.5f, 31f);
        assertArrayEquals(new float[]{0.2f, 0.3f}, h.series(AnalyzerHistory.INTEGRITY), 1e-6f);
        assertArrayEquals(new float[]{0f, 1f}, h.series(AnalyzerHistory.PULSE), 1e-6f);
        h.clear();
        assertEquals(0, h.size());
    }
}
