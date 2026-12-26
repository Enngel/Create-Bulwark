package com.en001.bulwark.core;

import static com.en001.bulwark.core.MooringRules.Wish.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.en001.bulwark.core.MooringRules.Wish;
import org.junit.jupiter.api.Test;

class MooringRulesTest {
    @Test
    void aBaseFillsAShipByItself() {
        assertEquals(1, MooringRules.direction(AUTO, false, 0.3, AUTO, true, 0.9));
        assertEquals(-1, MooringRules.direction(AUTO, true, 0.9, AUTO, false, 0.3));
    }

    @Test
    void twoOfAKindFindABalanceAndStop() {
        assertEquals(1, MooringRules.direction(AUTO, true, 0.9, AUTO, true, 0.3));
        assertEquals(-1, MooringRules.direction(AUTO, false, 0.3, AUTO, false, 0.9));
        assertEquals(0, MooringRules.direction(AUTO, true, 0.52, AUTO, true, 0.5));
    }

    @Test
    void aSetWishWins() {
        assertEquals(1, MooringRules.direction(GIVE, true, 0.3, AUTO, false, 0.9), "a tanker unloads into a base");
        assertEquals(-1, MooringRules.direction(TAKE, false, 0.9, AUTO, true, 0.3));
        assertEquals(1, MooringRules.direction(AUTO, true, 0.3, TAKE, true, 0.3));
        assertEquals(0, MooringRules.direction(GIVE, false, 1, GIVE, true, 0));
        assertEquals(0, MooringRules.direction(TAKE, false, 1, TAKE, true, 0));
        assertEquals(0, MooringRules.direction(OFF, false, 1, TAKE, true, 0));
    }

    @Test
    void bothEndsAlwaysAgree() {
        for (Wish a : Wish.values()) for (Wish b : Wish.values()) for (int s = 0; s < 4; s++) for (double f : new double[]{0.1, 0.5, 0.9}) {
            assertEquals(MooringRules.direction(a, (s & 1) != 0, f, b, (s & 2) != 0, 0.5),
                    -MooringRules.direction(b, (s & 2) != 0, 0.5, a, (s & 1) != 0, f), a + " " + b + " " + s + " " + f);
        }
    }

    @Test
    void theGiverKeepsItsReserveAndNothingIsWasted() {
        assertEquals(2000, MooringRules.leaves(90_000, 100_000, 0.25, 50_000, 2000, 0.1));
        assertEquals(500, MooringRules.leaves(25_500, 100_000, 0.25, 50_000, 2000, 0.1));
        assertEquals(0, MooringRules.leaves(20_000, 100_000, 0.25, 50_000, 2000, 0.1));
        int left = MooringRules.leaves(90_000, 100_000, 0.25, 900, 2000, 0.1);
        assertEquals(1000, left);
        assertTrue(MooringRules.arrives(left, 0.1) <= 900);
        assertEquals(0, MooringRules.leaves(Double.NaN, 100_000, 0.25, 900, 2000, 0.1));
    }

    @Test
    void energyIsNeverMade() {
        for (double loss : new double[]{-1, 0, 0.1, 0.5, 2}) {
            for (int left = 0; left < 5000; left += 37) {
                assertTrue(MooringRules.arrives(left, loss) <= left);
            }
        }
    }
}
