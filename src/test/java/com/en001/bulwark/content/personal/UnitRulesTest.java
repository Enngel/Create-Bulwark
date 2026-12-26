package com.en001.bulwark.content.personal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.Random;
import org.junit.jupiter.api.Test;

class UnitRulesTest {
    private static UnitState unit(UnitProtocol p, int charge) {
        return new UnitState(charge, p, 0, 0, 0, 0);
    }

    @Test
    void everyPointTakenIsPaidAndTheChargeRunsOut() {
        Random r = new Random(40);
        for (UnitProtocol p : UnitProtocol.values()) {
            UnitState s = unit(p, UnitRules.CAPACITY);
            double taken = 0;
            for (int i = 0; i < 5_000; i++) {
                double damage = r.nextDouble() * 30;
                var o = UnitRules.hit(s, damage, 5, 1_000 + i * 2_000L, 1_000);
                assertTrue(o.absorbed() >= 0 && o.absorbed() <= damage && o.absorbed() <= p.most());
                assertTrue(s.charge() - o.after().charge() >= o.absorbed() * 1_000 - 1.0e-3, "never cheaper than its price");
                taken += o.absorbed();
                s = o.after();
            }
            assertTrue(taken <= 40.0 + 1.0e-6 && taken > 39, p + " took " + taken);
            assertTrue(s.charge() < 1);
            assertEquals(0, UnitRules.hit(s, 10, 5, 99_000_000, 1_000).absorbed());
        }
    }

    @Test
    void reserveAndGridTakeAShareUpToTheirLimit() {
        assertEquals(5, UnitRules.hit(unit(UnitProtocol.RESERVE, 40_000), 10, 20, 50, 1_000).absorbed(), 1e-9);
        assertEquals(8, UnitRules.hit(unit(UnitProtocol.RESERVE, 40_000), 60, 20, 50, 1_000).absorbed(), 1e-9);
        assertEquals(3, UnitRules.hit(unit(UnitProtocol.GRID, 40_000), 10, 20, 50, 1_000).absorbed(), 1e-9);
        assertEquals(5, UnitRules.hit(unit(UnitProtocol.GRID, 40_000), 60, 20, 50, 1_000).absorbed(), 1e-9);
        var last = UnitRules.hit(unit(UnitProtocol.RESERVE, 1_500), 10, 20, 50, 1_000);
        assertEquals(1.5, last.absorbed(), 1e-9);
        assertEquals(0, last.after().charge());
    }

    @Test
    void emergencyWaitsOpensAndRests() {
        UnitState s = unit(UnitProtocol.EMERGENCY, 40_000);
        assertSame(s, UnitRules.hit(s, 10, 20, 1_000, 1_000).after(), "10 health left: not yet");
        var first = UnitRules.hit(s, 15, 20, 1_000, 1_000);
        assertTrue(first.opened());
        assertEquals(15, first.absorbed(), 1e-9);
        var second = UnitRules.hit(first.after(), 15, 20, 1_030, 1_000);
        assertFalse(second.opened());
        assertEquals(5, second.absorbed(), 1e-9, "20 points per opening");
        assertEquals(20_000, second.after().charge());
        assertEquals(0, UnitRules.hit(second.after(), 15, 4, 1_100, 1_000).absorbed(), "resting, even at the last heart");
        assertTrue(UnitRules.hit(second.after(), 15, 4, 1_000 + UnitRules.OPEN_TICKS + UnitRules.REST_TICKS, 1_000).opened());
    }

    @Test
    void aClockSetBackDoesNotBlockItForEver() {
        UnitState s = UnitRules.hit(unit(UnitProtocol.EMERGENCY, 40_000), 19, 20, 5_000_000, 1_000).after();
        assertFalse(UnitRules.open(s, 100));
        assertFalse(UnitRules.resting(s, 100));
        assertEquals(0, UnitRules.protocolLock(s, 100));
    }

    @Test
    void onlyTheGridProtocolFillsUpAndTheFieldKeepsItsHalf() {
        assertEquals(1_000, UnitRules.gridWants(unit(UnitProtocol.GRID, 0), 500, 10));
        assertEquals(200, UnitRules.gridWants(unit(UnitProtocol.GRID, 15_800), 500, 10));
        assertEquals(0, UnitRules.gridWants(unit(UnitProtocol.GRID, 40_000), 500, 10), "a cell filled it: nothing is lost");
        assertEquals(0, UnitRules.gridWants(unit(UnitProtocol.RESERVE, 0), 500, 10));
        assertEquals(0, UnitRules.gridWants(unit(UnitProtocol.EMERGENCY, 0), 500, 10));
        UnitState hit = new UnitState(0, UnitProtocol.GRID, 450, 0, 0, 0);
        assertEquals(0, UnitRules.gridWants(hit, 500, 10));
        assertEquals(1_000, UnitRules.gridWants(hit, 550, 10));
        assertEquals(1_000, UnitRules.gridGives(1_000, 20_000, 20_000, false));
        assertEquals(300, UnitRules.gridGives(1_000, 10_300, 20_000, false));
        assertEquals(0, UnitRules.gridGives(1_000, 9_000, 20_000, false));
        assertEquals(0, UnitRules.gridGives(1_000, 20_000, 20_000, true));
    }

    @Test
    void protocolsWaitAfterAHitAndCellsAreNotWasted() {
        UnitState hit = new UnitState(30_000, UnitProtocol.RESERVE, 1_000, 0, 0, 0);
        assertEquals(UnitRules.PROTOCOL_DELAY, UnitRules.protocolLock(hit, 1_000));
        assertEquals(0, UnitRules.protocolLock(hit, 1_000 + UnitRules.PROTOCOL_DELAY));
        assertEquals(0, UnitRules.protocolLock(unit(UnitProtocol.RESERVE, 0), 5));
        assertTrue(UnitRules.takesCell(hit));
        assertFalse(UnitRules.takesCell(unit(UnitProtocol.RESERVE, 39_000)));
    }

    @Test
    void theStateSurvivesSavingAndRejectsNonsense() {
        UnitState s = new UnitState(12_345, UnitProtocol.EMERGENCY, 7, 8, 9, 1.5);
        assertEquals(s, UnitState.CODEC.parse(JsonOps.INSTANCE, UnitState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow());
        assertEquals(new UnitState(500, UnitProtocol.RESERVE, 0, 0, 0, 0), UnitState.CODEC.parse(JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseString("{charge:500,protocol:'unheard_of',hit_at:'soon'}")).getOrThrow());
        assertEquals(UnitRules.CAPACITY, new UnitState(Integer.MAX_VALUE, null, 0, 0, 0, Double.NaN).charge());
        assertEquals(UnitProtocol.RESERVE, UnitProtocol.byId(99));
        assertEquals(UnitProtocol.RESERVE, UnitProtocol.EMERGENCY.next());
    }
}
