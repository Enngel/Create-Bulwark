package com.en001.bulwark.core;

import com.en001.bulwark.core.PerkCues.Cue;
import com.en001.bulwark.shape.PerkAbility;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PerkCuesTest {
    private static final long NEVER = Long.MIN_VALUE / 2;
    private final PerkCues cues = new PerkCues();

    private int count(PerkAbility a, long from, long to, java.util.function.LongToDoubleFunction shown, java.util.function.LongUnaryOperator used) {
        int n = 0;
        for (long t = from; t < to; t++) {
            n += cues.step(a, shown.applyAsDouble(t), used.applyAsLong(t), t) == Cue.NONE ? 0 : 1;
        }
        return n;
    }

    @Test
    void aLoadedWorldStartsSilent() {
        assertEquals(Cue.NONE, cues.step(PerkAbility.DOCK, 1, NEVER, 100), "it was docked before we looked");
        assertEquals(0, count(PerkAbility.DOCK, 101, 400, t -> 1, t -> NEVER));
        cues.reset();
        assertEquals(Cue.NONE, cues.step(PerkAbility.HIT_CAP, 0.7, 90, 500), "an old hit is not new");
        assertEquals(Cue.NONE, cues.step(PerkAbility.HIT_CAP, 0.7, 90, 501));
        assertEquals(Cue.WORKS, cues.step(PerkAbility.HIT_CAP, 1, 502, 502));
    }

    @Test
    void aBurstOfHitsIsNotAMachineGunOfSounds() {
        cues.step(PerkAbility.COOL_HITS, 0, NEVER, 0);
        assertEquals(7, count(PerkAbility.COOL_HITS, 1, 201, t -> 1, t -> t), "one every 30 ticks");
    }

    @Test
    void theFirstBlastOpensTheWindowTheSecondMeetsTheBaffles() {
        cues.step(PerkAbility.CHAIN_BLAST, 0, NEVER, 0);
        assertEquals(Cue.NONE, cues.step(PerkAbility.CHAIN_BLAST, 1, 10, 10));
        assertEquals(Cue.WORKS, cues.step(PerkAbility.CHAIN_BLAST, 1, 20, 20));
    }

    @Test
    void silentRunningIsHeardGoingAndComing() {
        cues.step(PerkAbility.SILENT, 0, NEVER, 0);
        assertEquals(Cue.WORKS, cues.step(PerkAbility.SILENT, 1, NEVER, 100));
        assertEquals(Cue.NONE, cues.step(PerkAbility.SILENT, 1, NEVER, 101));
        assertEquals(Cue.ENDS, cues.step(PerkAbility.SILENT, 0, NEVER, 160));
        cues.reset();
        assertEquals(Cue.NONE, cues.step(PerkAbility.SILENT, 0, NEVER, 200), "a field that was switched off says nothing more");
    }

    @Test
    void slipstreamWaitsForAnotherRun() {
        cues.step(PerkAbility.SLIPSTREAM, 0, NEVER, 0);
        assertEquals(1, count(PerkAbility.SLIPSTREAM, 1, 2000, t -> 0.4 + 0.3 * Math.sin(t / 40.0), t -> NEVER), "speed changes are not news");
        assertEquals(0, count(PerkAbility.SLIPSTREAM, 2000, 2010, t -> 0, t -> NEVER));
        assertEquals(1, count(PerkAbility.SLIPSTREAM, 2010, 2020, t -> 0.5, t -> NEVER));
    }

    @Test
    void elasticAndMemoryFollowWhatTheyHold() {
        cues.step(PerkAbility.ELASTIC, 0, NEVER, 0);
        assertEquals(Cue.WORKS, cues.step(PerkAbility.ELASTIC, 0.5, NEVER, 10));
        assertEquals(0, count(PerkAbility.ELASTIC, 11, 100, t -> 0.5 - t * 0.004, t -> NEVER), "paying the debt is silent");
        cues.reset();
        cues.step(PerkAbility.MEMORY, 0, NEVER, 200);
        assertEquals(1, count(PerkAbility.MEMORY, 201, 290, t -> Math.min(1, (t - 200) / 60.0), t -> NEVER), "once, when it knows the blow");
    }
}
