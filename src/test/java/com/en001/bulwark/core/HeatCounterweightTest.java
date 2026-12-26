package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeatCounterweightTest {
    private static final double PASSIVE = 0.25, PER_FACE = 0.15, FALLOFF = 0.95;
    private static final int MAX = 48;

    private static double coef(int faces) {
        return PASSIVE + BulwarkMath.effectiveFinFaces(faces, MAX, FALLOFF) * PER_FACE;
    }

    @Test
    void effectiveFacesHaveACapAndFalloff() {
        assertEquals(0, BulwarkMath.effectiveFinFaces(0, MAX, FALLOFF), 1e-9);
        assertEquals(1, BulwarkMath.effectiveFinFaces(1, MAX, FALLOFF), 1e-9);
        assertEquals((1 - Math.pow(FALLOFF, 6)) / (1 - FALLOFF), BulwarkMath.effectiveFinFaces(6, MAX, FALLOFF), 1e-9);
        double cap = BulwarkMath.effectiveFinFaces(MAX, MAX, FALLOFF);
        assertTrue(BulwarkMath.effectiveFinFaces(12, MAX, FALLOFF) < cap,
                "radiators beyond two fully exposed fins still add cooling");
        assertEquals(cap, BulwarkMath.effectiveFinFaces(100, MAX, FALLOFF), 1e-9, "faces past the cap count for nothing");
        assertTrue(cap > 15 && cap < 20, "diminishing returns keep the cap finite: " + cap);
        assertEquals(6, BulwarkMath.effectiveFinFaces(6, MAX, 1.0), 1e-9, "falloff 1 = the old linear count (below the cap)");
    }

    @Test
    void sustainedDamageReachesHotWithoutFinsAndOneOrTwoFinsStayARisk() {
        double ambient = 20, hot = 90, overheat = 120;
        double dpsHotBare = (hot - ambient) * PASSIVE / 20.0 / 0.02;
        assertTrue(dpsHotBare < 100, "without fins a modest sustained fire heats it to HOT: " + dpsHotBare + " dmg/s");
        double one = coef(6) / PASSIVE, two = coef(12) / PASSIVE, eight = coef(48) / PASSIVE;
        assertTrue(one > 2 && one < 5, "one fin: a real help, not a cure (x" + one + ")");
        assertTrue(two > one && two < 8, "two fins add cooling without removing thermal risk (x" + two + ")");
        assertTrue(eight > two && eight < 20, "more installed fins help, with diminishing returns (x" + eight + ")");
        double t = BulwarkMath.steadyTemperature(ambient, dpsHotBare * 8 * 0.02, coef(48));
        assertTrue(t > 60 && t < overheat, "a sustained heavy fire still reaches HOT: " + t + " C");
    }

    @Test
    void steadyTemperatureMatchesTheCoolingLaw() {
        double t = BulwarkMath.steadyTemperature(20, 1.0, 0.25);
        assertEquals(1.0, BulwarkMath.coolingPerSecond(t, 20, 0.25), 1e-9, "at the steady point cooling = heating");
        assertEquals(Double.POSITIVE_INFINITY, BulwarkMath.steadyTemperature(20, 1, 0), 0);
    }
}
