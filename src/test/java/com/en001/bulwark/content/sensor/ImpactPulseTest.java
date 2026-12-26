package com.en001.bulwark.content.sensor;

import com.en001.bulwark.core.io.FieldSignals.Kind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ImpactPulseTest {
    private static int play(ImpactPulse p, int[] hits, int hold, boolean keepPeak) {
        int changes = 0;
        long due = -1;
        for (int t = 0; t < hits.length; t++) {
            if (t == due) {
                changes += p.window(keepPeak, t) ? 1 : 0;
                due = -1;
            }
            if (hits[t] > 0) {
                changes += p.hit(-1, hits[t], hold, t) ? 1 : 0;
            }
            int next = p.next(hold, t);
            if (due < 0 && next > 0) {
                due = t + next;
            }
        }
        return changes;
    }

    @Test
    void oneHitIsOnePulse() {
        int[] hits = new int[40];
        hits[0] = 7;
        ImpactPulse p = new ImpactPulse();
        assertEquals(2, play(p, hits, 10, false), "on and off");
        assertEquals(0, p.max());
    }

    @Test
    void rapidFireDoesNotFlicker() {
        int[] hits = new int[200];
        for (int i = 0; i < 190; i++) {
            hits[i] = 5 + i % 7;
        }
        int changes = play(new ImpactPulse(), hits, 10, false);
        assertTrue(changes <= 30, "190 hits in 190 ticks changed the redstone " + changes + " times");
    }

    @Test
    void aHarderHitShowsAtOnceAndAnAlarmKeepsIt() {
        ImpactPulse p = new ImpactPulse();
        assertTrue(p.hit(-1, 4, 100, 0));
        assertTrue(p.hit(-1, 9, 100, 3));
        assertFalse(p.hit(-1, 2, 100, 5));
        assertFalse(p.window(true, 100), "still inside the time of the last hit");
        assertEquals(9, p.max());
        assertTrue(p.window(true, 105));
        assertEquals(0, p.max());
    }

    @Test
    void facesAnswerForTheirOwnSide() {
        ImpactPulse p = new ImpactPulse();
        p.hit(2, 6, 10, 0);
        p.hit(4, 11, 10, 1);
        assertEquals(6, p.face(2));
        assertEquals(11, p.face(4));
        assertEquals(0, p.face(0));
    }

    @Test
    void aSavedSignalRunsOutAfterLoading() {
        ImpactPulse p = new ImpactPulse();
        p.load(new int[]{3, 3, 3, 3, 3, 99}, 0);
        assertEquals(15, p.max());
        assertTrue(p.window(false, 1));
        assertEquals(0, p.max());
    }

    @Test
    void strengthFollowsTheShareOfTheField() {
        assertEquals(1, ImpactPulse.strength(0.01, 1000));
        assertEquals(8, ImpactPulse.strength(50, 1000));
        assertEquals(15, ImpactPulse.strength(100, 1000));
        assertEquals(15, ImpactPulse.strength(5000, 1000));
    }

    @Test
    void filtersHearWhatTheySay() {
        assertTrue(ImpactClass.ANY.hears(Kind.HIT, ImpactClass.HEAT));
        assertTrue(ImpactClass.BLAST.hears(Kind.HIT, ImpactClass.BLAST));
        assertFalse(ImpactClass.BLAST.hears(Kind.HIT, ImpactClass.SHOT));
        assertFalse(ImpactClass.FALL.hears(Kind.HIT, ImpactClass.FALL));
        assertTrue(ImpactClass.FALL.hears(Kind.COLLAPSE, ImpactClass.FALL));
        assertTrue(ImpactClass.FALL.hears(Kind.RESCUED, ImpactClass.FALL));
        assertFalse(ImpactClass.BLAST.hears(Kind.COLLAPSE, ImpactClass.FALL));
        assertFalse(ImpactClass.ANY.hears(Kind.PROTOCOL, ImpactClass.FALL));
        assertEquals(ImpactClass.SHOT, ImpactClass.parse("something of a data pack"));
        assertEquals(ImpactClass.SHOT, ImpactClass.parse("fall"), "a damage type cannot pose as a fall");
        assertEquals(ImpactClass.ANY, ImpactClass.byId(99));
    }

    @Test
    void hitsPerMinuteFade() {
        ImpactRate r = new ImpactRate();
        for (int i = 0; i < 30; i++) {
            r.add(100 + i);
        }
        assertEquals(30, r.perMinute(200));
        assertEquals(30, r.perMinute(1100));
        assertEquals(0, r.perMinute(1300));
        r.add(5);
        assertEquals(1, r.perMinute(6), "a clock that went back starts over");
    }

    @Test
    void oneBlowThatBreaksAndFellsIsOneHit() {
        ImpactRate r = new ImpactRate();
        assertTrue(r.counts(true, 40), "the shell breaks");
        assertFalse(r.counts(true, 40), "the field falls, or a cell stands it up again: the same blow");
        assertTrue(r.counts(false, 40), "another hit in that tick is a hit");
        assertTrue(r.counts(true, 41));
        assertTrue(r.counts(true, 200), "a field that is switched off by its generator later falls on its own");
    }
}
