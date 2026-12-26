package com.en001.bulwark.content.service;

import org.junit.jupiter.api.Test;

import static com.en001.bulwark.content.service.MeterRules.HOUR;
import static com.en001.bulwark.content.service.MeterRules.MINUTE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeterRulesTest {
    @Test
    void onePaymentBuysWhatTheBoxSays() {
        assertEquals(MINUTE, MeterRules.bought(1));
        assertEquals(HOUR, MeterRules.bought(60));
        assertEquals(HOUR, MeterRules.bought(61));
        assertEquals(24L * HOUR, MeterRules.bought(84));
        assertEquals(MINUTE, MeterRules.bought(-5), "a damaged save");
        assertEquals(24L * HOUR, MeterRules.bought(900));
    }

    @Test
    void aPaymentIsTakenWholeOrNotAtAll() {
        assertTrue(MeterRules.fits(0, 24L * HOUR, HOUR), "the first one always fits");
        assertTrue(MeterRules.fits(HOUR, HOUR, 2L * HOUR));
        assertFalse(MeterRules.fits(HOUR + 1, HOUR, 2L * HOUR));
        assertFalse(MeterRules.fits(Long.MAX_VALUE - 5, HOUR, 2L * HOUR), "a broken save does not wrap round");
    }

    @Test
    void timeStandsStillWithoutProtection() {
        assertTrue(MeterRules.counts(100, true, true));
        assertFalse(MeterRules.counts(100, true, false), "nobody pays for a field that is down");
        assertTrue(MeterRules.counts(100, false, false), "on its own it is a plain timer");
        assertFalse(MeterRules.counts(0, false, true));
    }

    @Test
    void theDialAndTheComparatorEndTogether() {
        assertEquals(15, MeterRules.comparator(HOUR, HOUR));
        assertEquals(1, MeterRules.comparator(1, HOUR), "still running");
        assertEquals(0, MeterRules.comparator(0, HOUR));
        assertEquals(15, MeterRules.comparator(HOUR, 0), "a save without the full mark");
        assertEquals(0.5f, MeterRules.hand(HOUR / 2, HOUR), 1e-6);
        assertEquals(0f, MeterRules.hand(0, 0));
    }

    @Test
    void theClockReadsLikeAClock() {
        assertEquals("0:00", MeterRules.clock(0));
        assertEquals("0:01", MeterRules.clock(1));
        assertEquals("1:05", MeterRules.clock(65 * 20));
        assertEquals("1:00:00", MeterRules.clock(HOUR));
        assertEquals("26:03:09", MeterRules.clock(26L * HOUR + 3L * MINUTE + 9 * 20));
    }
}
