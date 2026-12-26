package com.en001.bulwark.core;

import com.en001.bulwark.shape.PerkAbility;
import com.en001.bulwark.shape.ShieldTypeDef.Perk;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerkStateTest {
    private static final String BLAST = "create_bulwark:explosive", SHOT = "create_bulwark:kinetic", LASER = "create_bulwark:thermal";
    private final PerkState state = new PerkState();

    private static Perk perk(PerkAbility ability, Map<String, Double> params) {
        return new Perk("test:" + ability.id(), 1, Map.of(), Map.of(), ability, params);
    }

    private double hit(Perk p, String type, long now) {
        double m = state.multiplier(p, type, 100, 1000, false, now);
        state.landed(p, type, false, now);
        return m;
    }

    @Test
    void oneRimHitIsCappedAtAShareOfTheShield() {
        Perk p = perk(PerkAbility.HIT_CAP, Map.of("cap", 0.08));
        assertEquals(80, 400 * state.multiplier(p, SHOT, 400, 1000, true, 0), 1e-9);
        assertEquals(1, state.multiplier(p, SHOT, 400, 1000, false, 0), "only the rim");
        assertEquals(1, state.multiplier(p, SHOT, 50, 1000, true, 0), "a small hit is not touched");
        assertEquals(1, state.multiplier(p, SHOT, 50, 0, true, 0), "a field that is not up yet");
    }

    @Test
    void repeatedAttacksCostLessUntilTheKindChangesOrTimePasses() {
        Perk p = perk(PerkAbility.MEMORY, Map.of("step", 0.07, "max", 0.42, "window", 10.0, "first", 1.1));
        assertEquals(1.1, hit(p, SHOT, 0), 1e-9);
        assertEquals(0.93, hit(p, SHOT, 10), 1e-9);
        assertEquals(0.86, hit(p, SHOT, 12), 1e-9, "a volley on the same ticks counts once");
        assertEquals(0.86, hit(p, SHOT, 14), 1e-9);
        for (int i = 0; i < 20; i++) {
            hit(p, SHOT, 20 + i * 10);
        }
        assertEquals(0.58, state.multiplier(p, SHOT, 100, 1000, false, 211), 1e-9, "never below the floor");
        assertEquals(1, state.charge(p, 1000, 210, 211), 1e-9);
        assertEquals(1.1, hit(p, LASER, 212), 1e-9);
        assertEquals(1.1, hit(p, SHOT, 220), 1e-9, "the old kind is forgotten");
        assertEquals(1.1, state.multiplier(p, SHOT, 100, 1000, false, 421), 1e-9, "forgotten after ten seconds");
    }

    @Test
    void onlyAFollowUpBlastIsDamped() {
        Perk p = perk(PerkAbility.CHAIN_BLAST, Map.of("share", 0.5, "window", 2.0));
        assertEquals(1, hit(p, BLAST, 100));
        assertEquals(1, state.multiplier(p, BLAST, 100, 1000, false, 100), "the same tick is the same blast");
        assertEquals(0.5, hit(p, BLAST, 140));
        assertEquals(1, state.multiplier(p, SHOT, 100, 1000, false, 141));
        assertEquals(1, state.multiplier(p, BLAST, 100, 1000, false, 181));
    }

    @Test
    void theDebtOfAnElasticShellIsPaidInFullOverItsTime() {
        Perk p = perk(PerkAbility.ELASTIC, Map.of("seconds", 6.0));
        state.owe(p, 240);
        double paid = 0;
        for (int i = 0; i < 60; i++) {
            paid += state.due();
        }
        assertEquals(120, paid, 1e-6);
        CompoundTag saved = new CompoundTag();
        state.save(saved);
        PerkState again = new PerkState();
        again.load(saved);
        for (int i = 0; i < 60; i++) {
            paid += again.due();
        }
        assertEquals(240, paid, 1e-6, "a reload does not cancel the debt");
        assertEquals(0, again.owed());
        state.owe(p, Double.NaN);
        assertTrue(Double.isFinite(state.owed()));
        state.fell();
        assertEquals(0, state.due());
    }

    @Test
    void speedProtectsAFlyingShipAndRestHealsADockedOne() {
        Perk ram = perk(PerkAbility.RAM_ENERGY, Map.of("brace", 0.75, "hold", 6.0));
        PerkState crash = new PerkState();
        crash.moved(20, 5, 0);
        crash.moved(16, 5, 5);
        assertEquals(1, crash.multiplier(ram, BLAST, 100, 1000, false, 5), "braking is not a crash");
        crash.moved(1, 5, 10);
        assertEquals(0.75, crash.multiplier(ram, BLAST, 100, 1000, false, 11), 1e-9);
        assertEquals(1, crash.charge(ram, 1000, 0, 10), 1e-9);
        assertEquals(1, crash.multiplier(ram, BLAST, 100, 1000, false, 131), "the bracing ends");
        Perk slip = perk(PerkAbility.SLIPSTREAM, Map.of("max", 0.4, "from", 4.0, "full", 20.0, "still", 1.1));
        assertEquals(1.1, state.multiplier(slip, SHOT, 100, 1000, false, 0), 1e-9);
        state.moved(12, 0);
        assertEquals(0.8, state.multiplier(slip, SHOT, 100, 1000, false, 0), 1e-9);
        state.moved(200, 0);
        assertEquals(0.6, state.multiplier(slip, SHOT, 100, 1000, false, 0), 1e-9);
        assertEquals(1, state.multiplier(slip, BLAST, 100, 1000, false, 0), "blasts do not care about speed");

        Perk dock = perk(PerkAbility.DOCK, Map.of("boost", 2.0, "wait", 5.0, "moving", 0.75));
        assertEquals(0.75, state.regen(dock, 0));
        state.moved(0, 100);
        assertEquals(1, state.regen(dock, 150));
        state.moved(0.1, 200);
        assertEquals(2, state.regen(dock, 200));
        assertEquals(50, state.regenDelay(dock, 100, true, 200));
        assertEquals(100, state.regenDelay(dock, 100, false, 200), "without Pulse the crew gives nothing");
        state.moved(3, 205);
        assertEquals(0.75, state.regen(dock, 205));
    }

    @Test
    void secondDawnComesOnceAndSurvivesAReload() {
        Perk p = perk(PerkAbility.SECOND_DAWN, Map.of("cooldown", 600.0));
        assertTrue(state.dawnReady(p, 0));
        state.startDawn(p, 1000);
        assertTrue(state.dawning());
        assertFalse(state.dawnReady(p, 12_999));
        CompoundTag saved = new CompoundTag();
        state.save(saved);
        PerkState again = new PerkState();
        again.load(saved);
        assertTrue(again.dawning());
        assertFalse(again.dawnReady(p, 12_999));
        assertTrue(again.dawnReady(p, 13_000));
    }

    @Test
    void aSilentHullShowsAfterAHitAndWithoutPulse() {
        Perk p = perk(PerkAbility.SILENT, Map.of("reveal", 10.0));
        assertFalse(state.hidden(p, Long.MIN_VALUE / 2, 1000), "no upkeep paid");
        state.auraUntil(1025);
        assertTrue(state.hidden(p, Long.MIN_VALUE / 2, 1000));
        assertFalse(state.hidden(p, 900, 1000), "hit five seconds ago");
        assertFalse(state.hidden(p, Long.MIN_VALUE / 2, 1026));
    }

    @Test
    void aDawnFromAnotherWorldsClockIsForgotten() {
        Perk p = perk(PerkAbility.SECOND_DAWN, Map.of("cooldown", 600.0));
        state.startDawn(p, 5_000_000);
        assertFalse(state.dawnReady(p, 5_000_001));
        assertTrue(state.dawnReady(p, 100), "a core copied into a young world does not wait for days");
    }

    @Test
    void aDebtKeepsItsShareWhenTheStrengthChanges() {
        Perk p = perk(PerkAbility.ELASTIC, Map.of("seconds", 6.0));
        state.owe(p, 600);
        state.scaleDebt(1 / 3.0);
        assertEquals(200, state.owed(), 1e-9);
        for (double bad : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            state.scaleDebt(bad);
        }
        for (int i = 0; i < 119; i++) {
            state.due();
        }
        assertTrue(state.owed() > 0);
        state.due();
        assertEquals(0, state.owed(), 1e-3, "still paid in the same six seconds");
    }
}
