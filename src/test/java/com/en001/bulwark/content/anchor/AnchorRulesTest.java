package com.en001.bulwark.content.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.en001.bulwark.core.GeneratorClass;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class AnchorRulesTest {
    @Test
    void aTransferNeverMakesEnergyAndNeverOverdrawsTheGenerator() {
        Random r = new Random(39);
        for (int i = 0; i < 20_000; i++) {
            int accepts = r.nextInt(200_000);
            double surplus = r.nextDouble() * 300_000, eff = 0.05 + 0.95 * r.nextDouble();
            var t = AnchorRules.transfer(accepts, surplus, eff);
            assertTrue(t.delivered() <= accepts && t.drawn() <= surplus, "limits");
            assertTrue(t.delivered() <= t.drawn() + 1e-9, "never more out than in");
            assertEquals(t.drawn() * eff, t.delivered(), 1e-6, "the loss is exactly the line's");
        }
        assertEquals(0, AnchorRules.transfer(100, 0, 1).drawn());
        assertEquals(0, AnchorRules.transfer(0, 100, 1).drawn());
        assertEquals(0, AnchorRules.transfer(100, 100, 0).drawn());
        assertEquals(0, AnchorRules.transfer(100, Double.NaN, 1).drawn());
        assertEquals(0, AnchorRules.transfer(100, 0.4, 0.9).drawn(), "less than one FE: nothing leaves either");
    }

    @Test
    void theLineLosesMoreTheLongerItIsAndEndsAtItsRange() {
        assertEquals(1.0, AnchorRules.efficiency(0, 96, 0.5), 1e-9);
        assertEquals(0.75, AnchorRules.efficiency(48, 96, 0.5), 1e-9);
        assertEquals(0.5, AnchorRules.efficiency(96, 96, 0.5), 1e-9);
        assertEquals(0.0, AnchorRules.efficiency(96.01, 96, 0.5));
        assertEquals(0.0, AnchorRules.efficiency(Double.NaN, 96, 0.5));
        assertTrue(AnchorRules.efficiency(96, 96, 5) > 0, "a silly config still leaves something");
    }

    @Test
    void theFirstBrokenConditionIsTheOneShown() {
        assertEquals(LinkState.NONE, AnchorRules.check(false, true, true, true, true, true, 1, 96, true));
        assertEquals(LinkState.OTHER_DIMENSION, AnchorRules.check(true, false, true, true, true, true, 1, 96, true));
        assertEquals(LinkState.ASLEEP, AnchorRules.check(true, true, false, false, false, false, 1, 96, true));
        assertEquals(LinkState.GONE, AnchorRules.check(true, true, true, false, false, false, 1, 96, true));
        assertEquals(LinkState.ASLEEP, AnchorRules.check(true, true, true, true, false, true, 1, 96, true), "loaded but not ticking");
        assertEquals(LinkState.NOT_ALLOWED, AnchorRules.check(true, true, true, true, true, false, 1, 96, true));
        assertEquals(LinkState.TOO_FAR, AnchorRules.check(true, true, true, true, true, true, 97, 96, true));
        assertEquals(LinkState.TOO_FAR, AnchorRules.check(true, true, true, true, true, true, Double.NaN, 96, true));
        assertEquals(LinkState.GENERATOR_DOWN, AnchorRules.check(true, true, true, true, true, true, 96, 96, false));
        assertEquals(LinkState.SUPPLIED, AnchorRules.check(true, true, true, true, true, true, 96, 96, true));
    }

    @Test
    void onlyTheOwnerAndTrustedPlayersMayDraw() {
        UUID a = new UUID(0, 1), b = new UUID(0, 2);
        assertTrue(AnchorRules.mayDraw(a, a, Set.of()));
        assertFalse(AnchorRules.mayDraw(a, b, Set.of()));
        assertTrue(AnchorRules.mayDraw(a, b, Set.of(b)));
        assertFalse(AnchorRules.mayDraw(null, b, Set.of(b)));
        assertFalse(AnchorRules.mayDraw(a, null, Set.of()));
        assertFalse(AnchorRules.mayDraw(null, null, null), "two unowned machines are not the same owner");
    }

    @Test
    void biggerGeneratorsFeedMoreAnchorsAndAnchorsNeverChain() {
        int last = 0;
        for (GeneratorClass c : GeneratorClass.values()) {
            if (c == GeneratorClass.ANCHOR) {
                continue;
            }
            assertTrue(AnchorRules.seats(c, -1) >= 1);
            assertEquals(3, AnchorRules.seats(c, 3));
            assertEquals(0, AnchorRules.seats(c, 0));
        }
        for (GeneratorClass c : new GeneratorClass[]{GeneratorClass.SMALL, GeneratorClass.MEDIUM, GeneratorClass.BIG, GeneratorClass.LARGE, GeneratorClass.GIGANTIC}) {
            assertTrue(AnchorRules.seats(c, -1) > last);
            last = AnchorRules.seats(c, -1);
        }
        assertEquals(0, AnchorRules.seats(GeneratorClass.ANCHOR, -1));
        assertEquals(0, AnchorRules.seats(GeneratorClass.ANCHOR, 5));
        assertEquals(0, AnchorRules.seats(null, 5));
    }

    @Test
    void itStopsBeforeItStarvesAndRestartsWithAMargin() {
        assertTrue(AnchorRules.mayRun(true, 12, 12));
        assertFalse(AnchorRules.mayRun(true, 11.9, 12), "clean switch-off instead of a collapse");
        assertFalse(AnchorRules.mayRun(false, 12 * 199, 12));
        assertTrue(AnchorRules.mayRun(false, 12 * 200, 12));
        assertFalse(AnchorRules.mayRun(true, 0, 0));
    }

    @Test
    void aCellIsOpenedOnlyWhenTheLineIsCutAndTheStoreIsLow() {
        assertTrue(AnchorRules.opensCell(false, 0, 49, 100));
        assertFalse(AnchorRules.opensCell(true, 0, 49, 100));
        assertFalse(AnchorRules.opensCell(false, 1, 49, 100), "the open one first");
        assertFalse(AnchorRules.opensCell(false, 0, 50, 100));
        assertEquals(60, AnchorRules.endurance(6_000, 6_000, 10), 1e-9);
    }

    @Test
    void aCellNeverGivesBackWhatItCostToCharge() {
        Random r = new Random(40);
        for (int i = 0; i < 1_000; i++) {
            double cell = r.nextDouble() * 80_000, price = r.nextDouble() * 8, cost = 1 + r.nextDouble() * 3, pulse = r.nextDouble() * 2_000;
            double into = Math.min(cell, pulse), fe = AnchorRules.cellFe(cell, into, price);
            assertTrue(fe + into * price <= cell * price + 1.0e-6, "no Pulse counts twice");
            assertTrue(fe + into * price <= cell * cost * price + 1.0e-6, "a rack takes at least one Pulse per Pulse it stores");
        }
        assertEquals(76_000, AnchorRules.cellFe(40_000, 2_000, 2), 1e-9);
        assertEquals(0, AnchorRules.cellFe(40_000, 0, 0));
        assertEquals(0, AnchorRules.cellFe(1_000, 2_000, 2));
    }

    @Test
    void onlySmallVehiclesFit() {
        assertTrue(AnchorRules.fitsVehicle(24, 10, 24));
        assertFalse(AnchorRules.fitsVehicle(25, 10, 24));
    }

    @Test
    void theOldestAnchorsKeepTheirSeats() {
        AnchorSeats s = new AnchorSeats();
        BlockPos old = new BlockPos(1, 0, 0), mid = new BlockPos(2, 0, 0), young = new BlockPos(3, 0, 0);
        long now = 1_000;
        assertTrue(s.request(young, 300, now, 2));
        assertTrue(s.request(mid, 200, now, 2));
        for (int i = 0; i < 25; i++, now++) {
            s.request(old, 100, now, 2);
            s.request(mid, 200, now, 2);
            s.request(young, 300, now, 2);
        }
        assertTrue(s.request(old, 100, now, 2));
        assertTrue(s.request(mid, 200, now, 2));
        assertFalse(s.request(young, 300, now, 2));
        for (int i = 0; i < 65; i++, now++) {
            s.request(mid, 200, now, 2);
            s.request(young, 300, now, 2);
        }
        assertTrue(s.request(young, 300, now, 2));
        assertFalse(s.request(young, 300, now, 0));
    }

    @Test
    void anAnchorThatMovesWithAShipKeepsItsSeatAtOnce() {
        AnchorSeats s = new AnchorSeats();
        BlockPos ground = new BlockPos(1, 0, 0), plot = new BlockPos(20_481_041, 130, 4), other = new BlockPos(2, 0, 0);
        for (long now = 1_000; now < 1_033; now++) {
            if (now < 1_030) {
                s.request(ground, 100, now, 2);
            }
            s.request(other, 100, now, 2);
        }
        assertTrue(s.request(plot, 100, 1_033, 2));
        assertTrue(s.request(other, 100, 1_033, 2));
        s.shown(1_033);
        assertEquals(2, s.asking(), "the old place no longer counts");
        AnchorSeats alone = new AnchorSeats();
        alone.request(ground, 100, 1_000, 1);
        assertTrue(alone.request(plot, 100, 1_002, 1), "no two seconds of 'no free place' after an assembly");
    }

    @Test
    void onlyALastingChangeOfTheLineCounts() {
        assertEquals(AnchorRules.SETTLE_SECONDS, AnchorRules.settleSeconds(LinkState.SUPPLIED, LinkState.NO_SURPLUS));
        assertEquals(AnchorRules.SETTLE_SECONDS, AnchorRules.settleSeconds(LinkState.NO_SURPLUS, LinkState.SUPPLIED));
        assertEquals(AnchorRules.MISSING_SECONDS, AnchorRules.settleSeconds(LinkState.SUPPLIED, LinkState.GONE));
        assertEquals(0, AnchorRules.settleSeconds(LinkState.SUPPLIED, LinkState.GENERATOR_DOWN));
        assertEquals(0, AnchorRules.settleSeconds(LinkState.GONE, LinkState.SUPPLIED));
        assertEquals(0, AnchorRules.settleSeconds(LinkState.SUPPLIED, LinkState.SUPPLIED));
    }

    @Test
    void theLinkSurvivesSavingWithAndWithoutAnId() {
        for (Optional<UUID> id : new Optional[]{Optional.empty(), Optional.of(new UUID(3, 4))}) {
            AnchorLink link = new AnchorLink(Level.NETHER, new BlockPos(20_481_043, 130, -7), id);
            var json = AnchorLink.CODEC.encodeStart(JsonOps.INSTANCE, link).getOrThrow();
            assertEquals(link, AnchorLink.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        }
        assertEquals(6, GeneratorClass.ANCHOR.ordinal(), "saved and sent by number: never move it");
        assertFalse(GeneratorClass.ANCHOR.joinsBus());
    }

    @Test
    void aHotGeneratorSendsNoPulse() {
        assertEquals(AnchorRules.PULSE_RATE, AnchorRules.pulse(500, false));
        assertEquals(3.5, AnchorRules.pulse(3.5, false));
        assertEquals(0.0, AnchorRules.pulse(500, true));
    }

    @Test
    void theServedCountReachesTheClient() {
        AnchorSeats server = new AnchorSeats(), client = new AnchorSeats();
        for (long now = 1; now <= 40; now++) {
            if (server.request(BlockPos.ZERO, 0, now, 1)) {
                server.drew(20);
            }
            if (now % 20 == 0) {
                server.shown(now);
            }
        }
        CompoundTag tag = new CompoundTag();
        server.write(tag);
        client.read(tag);
        assertEquals(1, client.count());
        assertEquals(1, client.asking());
        assertEquals(20, client.fePerTick());
    }
}
