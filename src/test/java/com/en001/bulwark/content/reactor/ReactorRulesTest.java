package com.en001.bulwark.content.reactor;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ReactorRulesTest {
    @Test
    void couplingsAreServedByPriorityAndShareEvenly() {
        assertArrayEquals(new long[]{100, 50, 0}, ReactorRules.split(150, new long[]{100, 100, 100}, new int[]{0, 1, 2}));
        assertArrayEquals(new long[]{50, 100}, ReactorRules.split(150, new long[]{100, 200}, new int[]{1, 1}));
        assertArrayEquals(new long[]{100, 200}, ReactorRules.split(1000, new long[]{100, 200}, new int[]{1, 1}));
        assertArrayEquals(new long[]{3, 3, 4}, ReactorRules.split(10, new long[]{100, 100, 100}, new int[]{1, 1, 1}), "nothing is lost by rounding");
        assertArrayEquals(new long[]{0, 0}, ReactorRules.split(-5, new long[]{3, 3}, new int[]{0, 0}));
        assertArrayEquals(new long[0], ReactorRules.split(5, new long[0], new int[0]));
    }

    @Test
    void aSplitNeverGivesMoreThanThereIsOrWasAsked() {
        Random r = new Random(7);
        for (int i = 0; i < 20_000; i++) {
            int n = 1 + r.nextInt(6);
            long[] ask = new long[n];
            int[] prio = new int[n];
            for (int k = 0; k < n; k++) {
                ask[k] = r.nextInt(5) == 0 ? 0 : r.nextInt(8) == 0 ? Integer.MAX_VALUE : r.nextInt(1000);
                prio[k] = r.nextInt(3);
            }
            long have = r.nextInt(4) == 0 ? 100_000_000L : r.nextInt(3000);
            long[] got = ReactorRules.split(have, ask, prio);
            for (int k = 0; k < n; k++) {
                assertTrue(got[k] >= 0 && got[k] <= ask[k]);
            }
            assertEquals(Math.min(have, Arrays.stream(ask).sum()), Arrays.stream(got).sum(), "everything that is wanted is given");
        }
    }

    @Test
    void theComparatorShowsAnyHeat() {
        assertEquals(0, ReactorRules.comparator(0));
        assertEquals(1, ReactorRules.comparator(0.001));
        assertEquals(12, ReactorRules.comparator((ReactorRules.HOT - ReactorRules.AMBIENT) / (ReactorRules.TRIP - ReactorRules.AMBIENT)),
                "12 or more = too hot");
        assertEquals(15, ReactorRules.comparator(1));
        assertEquals(15, ReactorRules.comparator(5));
        assertEquals(0, ReactorRules.comparator(Double.NaN));
    }

    @Test
    void coolingStartsWhereItShould() {
        assertEquals(0, ReactorRules.valve(500), 1e-9);
        assertEquals(1, ReactorRules.valve(700), 1e-9);
        assertEquals(ReactorRules.dryCooling(1, 0, 399, 0), ReactorRules.dryCooling(1, 16, 399, 0), 1e-9, "fins stay shut while it is cool");
        assertTrue(ReactorRules.dryCooling(1, 16, 820, 1) < ReactorRules.dryCooling(1, 16, 820, 0), "slag insulates");
        assertEquals(1.0, ReactorRules.levelCap(850, 0), 1e-9);
        assertEquals(0.6, ReactorRules.levelCap(1000, 0), 1e-9);
        assertEquals(0.5, ReactorRules.levelCap(20, 1), 1e-9);
    }

    @Test
    void redstoneModes() {
        assertTrue(ReactorControl.SCRAM.run(0));
        assertFalse(ReactorControl.SCRAM.run(1));
        assertTrue(ReactorControl.RUN.run(1));
        assertFalse(ReactorControl.RUN.run(0));
        assertFalse(ReactorControl.THROTTLE.run(0));
        assertEquals(1.0, ReactorControl.THROTTLE.limit(1.0, 15), 1e-9);
        assertTrue(ReactorControl.THROTTLE.limit(1.0, 5) < 0.5);
        assertEquals(0.4, ReactorControl.SCRAM.limit(0.4, 0), 1e-9);
    }
}
