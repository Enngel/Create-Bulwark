package com.en001.bulwark.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ForecastTest {
    private static Forecast attacked(double start, double perHit, int every, int seconds) {
        Forecast f = new Forecast();
        double i = start;
        for (int s = 0; s < seconds; s++) {
            f.push(i, 1000, 20);
            i -= s % every == 0 ? perHit : 0;
        }
        return f;
    }

    @Test
    void aSteadyAttackGivesTheTimeLeft() {
        assertEquals(81, attacked(1000, 10, 1, 20).fall(), 0.5);
        assertEquals(810 / 10.0, attacked(1000, 40, 4, 20).fall(), 25);
    }

    @Test
    void itSaysNothingWithoutAnAttack() {
        assertEquals(Forecast.UNKNOWN, new Forecast().fall());
        assertEquals(Forecast.UNKNOWN, attacked(1000, 0, 1, 40).fall());
        assertEquals(Forecast.UNKNOWN, attacked(1000, 10, 1, 4).fall(), "too few seconds");
        assertEquals(Forecast.UNKNOWN, attacked(1000, 300, 60, 8).fall(), "one blow is not a trend");
    }

    @Test
    void anAttackThatStoppedIsForgotten() {
        Forecast f = attacked(1000, 10, 1, 20);
        for (int s = 0; s <= Forecast.QUIET; s++) {
            f.push(810, 1000, 20);
        }
        assertEquals(Forecast.UNKNOWN, f.fall());
    }

    @Test
    void aFieldThatHealsFasterThanItIsHurtDoesNotFall() {
        Forecast f = new Forecast();
        double i = 500;
        for (int s = 0; s < 30; s++) {
            i += s % 2 == 0 ? -10 : 15;
            f.push(i, 1000, 20);
        }
        assertEquals(Forecast.UNKNOWN, f.fall());
    }

    @Test
    void aRescueStartsANewStory() {
        Forecast f = attacked(200, 10, 1, 19);
        f.push(350, 1000, 20);
        assertEquals(Forecast.UNKNOWN, f.fall());
    }

    private static Forecast warmed(double start, double balance, double perSecond, int seconds) {
        Forecast f = new Forecast();
        double t = start;
        for (int s = 0; s < seconds; s++) {
            f.push(1000, 1000, t);
            t += (balance - t) * perSecond;
        }
        return f;
    }

    @Test
    void coilsThatSettleUnderTheLimitNeverOverheat() {
        assertEquals(Forecast.UNKNOWN, warmed(20, 110, 0.02, 40).overheat(120));
        assertEquals(Forecast.UNKNOWN, warmed(100, 20, 0.02, 40).overheat(120), "cooling down");
        assertEquals(Forecast.UNKNOWN, warmed(20, 500, 0.02, 10).overheat(120), "too few samples");
    }

    @Test
    void coilsOnTheirWayOverTheLimitAreTimed() {
        assertEquals(16.1, warmed(20, 200, 0.02, 25).overheat(120), 0.3);
        assertEquals(0, warmed(20, 200, 0.02, 60).overheat(120));
        Forecast line = new Forecast();
        for (int s = 0; s < 25; s++) {
            line.push(1000, 1000, 20 + 2 * s);
        }
        assertEquals((120 - 68) / 2.0, line.overheat(120), 0.1);
    }

    @Test
    void whatIsFarAwayIsNotInSight() {
        assertEquals(Forecast.UNKNOWN, attacked(1000, 0.1, 1, 20).fall());
    }
}
