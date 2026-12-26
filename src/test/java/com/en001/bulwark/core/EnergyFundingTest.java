package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnergyFundingTest {
    @Test
    void gracePreservesEffectiveFundingButNotActualPayment() {
        EnergyFunding.State first = EnergyFunding.advance(0.25, 0, true, 2, false);
        EnergyFunding.State second = EnergyFunding.advance(first.actualPaid(), first.shortTicks(), true, 2, false);
        EnergyFunding.State third = EnergyFunding.advance(second.actualPaid(), second.shortTicks(), true, 2, false);

        assertEquals(0.25, first.actualPaid());
        assertEquals(1.0, first.funded());
        assertEquals(1.0, second.funded());
        assertEquals(0.25, third.funded());
        assertEquals(3, third.shortTicks());
    }

    @Test
    void replenishingTheReserveAndDisabledEnergyResetTheShortageWindow() {
        EnergyFunding.State shortfall = EnergyFunding.advance(0.5, 5, true, 2, false);
        EnergyFunding.State paid = EnergyFunding.advance(1.0, shortfall.shortTicks(), true, 2, true);
        EnergyFunding.State disabled = EnergyFunding.advance(0.1, 8, false, 2, false);

        assertEquals(0, paid.shortTicks());
        assertEquals(1.0, paid.funded());
        assertEquals(1.0, disabled.actualPaid());
        assertEquals(1.0, disabled.funded());
        assertEquals(0, disabled.shortTicks());
    }

    @Test
    void onePaidTickDoesNotRestartStarvationGraceWhenTheReserveIsEmpty() {
        EnergyFunding.State paid = EnergyFunding.advance(1, 2, true, 2, false);
        EnergyFunding.State shortfall = EnergyFunding.advance(0, paid.shortTicks(), true, 2, false);
        assertEquals(1, paid.funded());
        assertEquals(0, shortfall.funded());
        assertEquals(3, shortfall.shortTicks());
    }
}
