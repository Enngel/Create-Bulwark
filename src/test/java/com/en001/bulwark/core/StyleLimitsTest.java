package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StyleLimitsTest {
    @Test
    void extremesAreClampedToTheOneRange() {
        assertEquals(StyleLimits.OPACITY_MIN, StyleLimits.opacity(-4f));
        assertEquals(StyleLimits.OPACITY_MAX, StyleLimits.opacity(99f));
        assertEquals(StyleLimits.SPEED_MIN, StyleLimits.speed(-1f));
        assertEquals(StyleLimits.SPEED_MAX, StyleLimits.speed(50f));
        assertEquals(StyleLimits.SCALE_MIN, StyleLimits.scale(0f));
        assertEquals(StyleLimits.SCALE_MAX, StyleLimits.scale(1000f));
        assertEquals(3f, StyleLimits.opacity(3f));
        assertEquals(8f, StyleLimits.scale(8f));
        assertEquals(1.5f, StyleLimits.speed(1.5f));
    }

    @Test
    void nanAndInfinityFallBackToTheDefault() {
        for (float bad : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            assertEquals(1f, StyleLimits.opacity(bad));
            assertEquals(1f, StyleLimits.speed(bad));
            assertEquals(1f, StyleLimits.scale(bad));
        }
    }

    @Test
    void colourKeepsMinusOneAsTheStylesOwn() {
        assertEquals(-1, StyleLimits.color(-1));
        assertEquals(-1, StyleLimits.color(-77));
        assertEquals(0xABCDEF, StyleLimits.color(0x12ABCDEF));
    }
}
