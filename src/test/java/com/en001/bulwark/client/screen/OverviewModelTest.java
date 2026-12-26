package com.en001.bulwark.client.screen;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OverviewModelTest {
    @Test
    void integrityAndOvercharge() {
        assertEquals(0.5, OverviewModel.integrityFraction(1750, 3500), 1e-9);
        assertEquals(1.0, OverviewModel.integrityFraction(4000, 3500), 1e-9, "overcharge does not overfill the bar");
        assertEquals(500.0 / 3500, OverviewModel.overchargeFraction(4000, 3500), 1e-6);
        assertEquals(0.0, OverviewModel.overchargeFraction(3000, 3500), 1e-9);
        assertEquals(0.0, OverviewModel.integrityFraction(10, 0), 1e-9, "no pool");
    }

    @Test
    void durationIsShortAndReadable() {
        assertNull(OverviewModel.duration(-1), "the intake covers the draw");
        assertEquals("0 s", OverviewModel.duration(0));
        assertEquals("35 s", OverviewModel.duration(35.2f));
        assertEquals("4 m 10 s", OverviewModel.duration(250));
        assertEquals("1 h 02 m", OverviewModel.duration(3720));
    }

    @Test
    void theBalanceBarShowsDeficitAndSurplus() {
        assertArrayEquals(new double[]{1.0, 0.5}, OverviewModel.balance(200, 100), 1e-9);
        assertArrayEquals(new double[]{0.25, 1.0}, OverviewModel.balance(30, 120), 1e-9);
        assertArrayEquals(new double[]{0.0, 0.0}, OverviewModel.balance(0, 0), 1e-9);
    }

    @Test
    void ratesCarryASign() {
        assertEquals("+634", OverviewModel.signed(Locale.ROOT, 634));
        assertEquals("-1,200", OverviewModel.signed(Locale.ROOT, -1200));
        assertEquals("0", OverviewModel.signed(Locale.ROOT, 0.2));
    }

    @Test
    void theHeatScaleEndsAboveOverheat() {
        assertEquals(150.0, OverviewModel.heatScale(120f), 1e-9);
    }
}
