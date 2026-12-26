package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExplosionLedgerTest {
    @Test
    void deduplicatesWithinOneTickAndAllowsLaterTicks() {
        ExplosionLedger ledger = new ExplosionLedger();
        assertTrue(ledger.accept(123L, 10));
        assertFalse(ledger.accept(123L, 10));
        assertTrue(ledger.accept(456L, 10));
        assertTrue(ledger.accept(123L, 11));
    }

    @Test
    void clearRemovesAllAccountedExplosions() {
        ExplosionLedger ledger = new ExplosionLedger();
        assertTrue(ledger.accept(7L, 3));
        ledger.clear();
        assertTrue(ledger.accept(7L, 3));
    }

    @Test
    void staysBoundedAndKeepsTheNewestKeysOfTheTick() {
        ExplosionLedger ledger = new ExplosionLedger();
        for (long k = 0; k <= ExplosionLedger.CAPACITY; k++) {
            assertTrue(ledger.accept(k, 5), "key " + k);
        }
        assertEquals(ExplosionLedger.CAPACITY, ledger.size());
        assertFalse(ledger.accept(ExplosionLedger.CAPACITY, 5));
        assertFalse(ledger.accept(1, 5));
        assertTrue(ledger.accept(1, 6));
        assertEquals(1, ledger.size());
    }
}
