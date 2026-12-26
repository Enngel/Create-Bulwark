package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolStateTest {
    @Test
    void everyProtocolHasAPrice() {
        for (Protocol p : Protocol.values()) {
            if (p == Protocol.BALANCED || p == Protocol.AUTOMATIC) {
                continue;
            }
            boolean better = p.upkeep() < 1 || p.damage() < 1 || p.regen(10_000) > 1;
            boolean worse = p.upkeep() > 1 || p.damage() > 1 || p.regen(0) < 1;
            assertTrue(better && worse, p.id());
        }
    }

    @Test
    void theChangeoverHasTheWorseSideOfBoth() {
        ProtocolState s = new ProtocolState();
        assertTrue(s.choose(Protocol.CONSERVATION));
        assertTrue(s.tick(false, 9_999, 1, 100, 0));
        assertEquals(1.0, s.upkeep(50), 1e-9);
        assertEquals(1.2, s.damage(50), 1e-9);
        assertEquals(0.6, s.upkeep(100), 1e-9);
        s.choose(Protocol.FORTIFY);
        s.tick(false, 9_999, 1, 100, 200);
        assertEquals(1.6, s.upkeep(250), 1e-9);
        assertEquals(1.2, s.damage(250), 1e-9, "no protection before the changeover ends");
        assertEquals(0.75, s.damage(300), 1e-9);
    }

    @Test
    void automaticFollowsTheFightAndNeedsASensor() {
        ProtocolState s = new ProtocolState();
        s.choose(Protocol.AUTOMATIC);
        s.tick(false, 0, 0.5, 60, 0);
        assertEquals(Protocol.BALANCED, s.running(), "no sensor, no reaction");
        s.tick(true, 0, 0.5, 60, 0);
        assertEquals(Protocol.FORTIFY, s.running());
        assertFalse(s.tick(true, 300, 0.5, 60, 30), "it finishes a changeover first");
        s.tick(true, 300, 0.5, 60, 300);
        assertEquals(Protocol.RECOVERY, s.running());
        s.tick(true, 2_000, 1, 60, 2_300);
        assertEquals(Protocol.CONSERVATION, s.running());
        assertEquals(0.6 * ProtocolState.AUTOMATIC_OVERHEAD, s.upkeep(9_000), 1e-9);
    }

    @Test
    void recoveryHealsOnlyInPeace() {
        assertEquals(1, Protocol.RECOVERY.regen(10), 1e-9);
        assertEquals(2, Protocol.RECOVERY.regen(61), 1e-9);
    }

    @Test
    void loadsWhatItSavedAndSurvivesRubbish() {
        ProtocolState s = new ProtocolState();
        s.load("fortify", "conservation", 40);
        assertEquals(Protocol.FORTIFY, s.chosen());
        assertEquals(Protocol.CONSERVATION, s.running());
        s.load("nonsense", "", 0);
        assertEquals(Protocol.BALANCED, s.chosen());
        assertEquals(Protocol.BALANCED, s.running());
    }

    @Test
    void aLinkStandsInForTheChoiceWhileItsSignalLasts() {
        ProtocolState p = new ProtocolState();
        p.choose(Protocol.CONSERVATION);
        p.tick(true, 5000, 1, 0, 10);
        p.ask(Protocol.FORTIFY);
        assertTrue(p.tick(true, 5000, 1, 0, 11));
        assertEquals(Protocol.FORTIFY, p.running());
        assertEquals(Protocol.CONSERVATION, p.chosen(), "the owner's choice stays on file");
        p.ask(null);
        p.tick(true, 5000, 1, 0, 12);
        assertEquals(Protocol.CONSERVATION, p.running());
    }

    @Test
    void aChangeoverFromAnotherWorldsClockIsOver() {
        ProtocolState p = new ProtocolState();
        p.load("automatic", "fortify", Long.MAX_VALUE);
        assertFalse(p.changing(100));
        assertTrue(p.tick(false, 10_000, 1.0, 100, 100), "Automatic is not stuck in its last protocol");
        assertTrue(p.changing(101));
        assertFalse(p.changing(200));
    }
}
