package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static com.en001.bulwark.core.FeLedger.Concept.RECOVERY;
import static com.en001.bulwark.core.FeLedger.Concept.STARTUP;
import static com.en001.bulwark.core.FeLedger.Concept.UPKEEP;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FeLedgerTest {
    @Test
    void upkeepAndBaseBurnAreReservedBeforeStartup() {
        FeLedger l = new FeLedger();
        l.expect(UPKEEP, 100, 1);
        l.expect(RECOVERY, 50, 1);
        l.expect(STARTUP, 30, 1);
        double store = 200;
        assertEquals(50, l.available(STARTUP, store, 1), 1e-9, "startup only uses FE left after upkeep and base burn");
        assertEquals(100, l.available(RECOVERY, store, 1), 1e-9);
        assertEquals(200, l.available(UPKEEP, store, 1), 1e-9);
        store -= l.take(UPKEEP, 100, store, 1);
        assertEquals(100, l.available(RECOVERY, store, 1), 1e-9);
        store -= l.take(RECOVERY, 50, store, 1);
        assertEquals(50, l.available(STARTUP, store, 1), 1e-9);
        store -= l.take(STARTUP, 30, store, 1);
        assertEquals(20, store, 1e-9);
    }

    @Test
    void aPartialDeficitIsPaidAsFarAsItGoesAndRecorded() {
        FeLedger l = new FeLedger();
        assertEquals(250, l.take(UPKEEP, 600, 250, 1), 1e-9);
        assertEquals(600, l.requestedNow(UPKEEP), 1e-9);
        assertEquals(250, l.paidNow(UPKEEP), 1e-9);
        l.take(UPKEEP, 600, 600, 2);
        assertEquals(600, l.requested(UPKEEP), 1e-9);
        assertEquals(250, l.paid(UPKEEP), 1e-9);
        assertEquals(1.0, EnergyModel.fundedFraction(250.0 / 600, 5, 20), 1e-9);
    }

    @Test
    void whatTheBaseModDidNotBurnComesBackAndTheNextReserveIsTheRealBurn() {
        FeLedger l = new FeLedger();
        int want = 2000;
        assertEquals(2000, want);
        assertEquals(want, l.take(RECOVERY, want, 5000, 1), 1e-9);
        l.refund(RECOVERY, want - 700, 1);
        assertEquals(700, l.paidNow(RECOVERY), 1e-9, "the margin is no longer lost");
        assertEquals(1000 - 700, l.available(STARTUP, 1000, 2), 1e-9);
    }

    @Test
    void theBaseModMinimumBurnIsNotStarvedByTheUpkeepReserve() {
        FeLedger l = new FeLedger();
        l.expect(UPKEEP, 600, 1);
        l.take(UPKEEP, 600, 10_000, 1);
        assertEquals(50, l.take(RECOVERY, 300, 650, 2), 1e-9, "the margin path stays behind the upkeep");
        assertEquals(250, l.takeOverReserve(RECOVERY, 250, 600, 2), 1e-9, "the minimum is paid anyway");
        assertEquals(0, l.takeOverReserve(RECOVERY, 100, 0, 2), 1e-9, "never more than the store");
        assertEquals(0, l.takeOverReserve(RECOVERY, Double.NaN, 100, 2), 1e-9);
    }

    @Test
    void badNumbersNeverPayOrHold() {
        FeLedger l = new FeLedger();
        assertEquals(0, l.take(UPKEEP, Double.NaN, 100, 1), 1e-9);
        assertEquals(0, l.take(UPKEEP, -5, 100, 1), 1e-9);
        assertEquals(0, l.available(STARTUP, Double.NaN, 1), 1e-9);
    }
}
