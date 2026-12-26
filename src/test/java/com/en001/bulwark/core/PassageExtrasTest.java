package com.en001.bulwark.core;

import com.en001.bulwark.core.PassageRules.Category;
import com.en001.bulwark.core.PassageRules.Extra;
import com.en001.bulwark.core.PassageRules.Gate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PassageExtrasTest {
    private static PassageRules base() {
        return PassageRules.base();
    }

    @Test
    void extrasRoundTripAndOldTextStillReads() {
        PassageRules r = base().set(Extra.SOLID, true).set(Extra.WEATHER, true).set(Extra.POCKET, true);
        String text = r.encode();
        assertTrue(text.contains(";extras=solid+pocket+weather"), text);
        PassageRules back = PassageRules.decode(text);
        assertEquals(r, back);
        assertTrue(back.has(Extra.SOLID) && back.has(Extra.WEATHER) && back.has(Extra.POCKET));
        assertFalse(back.has(Extra.MUFFLE));
        assertFalse(base().encode().contains("extras"));
        assertEquals(0, PassageRules.decode(base().encode()).extrasMask());
        assertFalse(base().set(Extra.MUFFLE, true).isBase());
        assertNotEquals(base(), base().set(Extra.TELEPORT, true));
    }

    @Test
    void unknownExtrasAreReportedAndIgnored() {
        assertEquals(1, PassageRules.unknownParts("extras=solid+wings").size());
        assertTrue(PassageRules.unknownParts("extras=solid+weather").isEmpty());
        assertTrue(PassageRules.unknownParts("extras=none").isEmpty());
        PassageRules r = base().set(Extra.SOLID, true).with("extras=bogus");
        assertTrue(r.has(Extra.SOLID), "a bad value keeps the old extras");
        assertEquals(0, base().set(Extra.SOLID, true).with("extras=none").extrasMask());
    }

    @Test
    void solidModeShutsEverythingBothWays() {
        PassageRules r = base().set(Extra.SOLID, true).setWalkSpeed(0.3);
        for (Category c : Category.values()) {
            assertEquals(Gate.BLOCK, r.effectiveGate(c));
            assertFalse(r.allows(c, true, 0.01), c + " in");
            assertFalse(r.allows(c, false, 0.01), c + " out");
        }
        assertEquals(Gate.PASS, r.gate(Category.PLAYERS));
        assertTrue(r.watchesEntities());
        assertFalse(r.allows(Category.PROJECTILES, true, 0.0), "a solid field stops even a resting shot");
        r.set(Extra.SOLID, false);
        assertTrue(r.allows(Category.PLAYERS, true, 1.0));
    }

    @Test
    void repulsionWatchesEntitiesAndFluidsIncludeThePocket() {
        assertFalse(base().watchesEntities());
        assertTrue(base().set(Extra.REPULSE, true).watchesEntities());
        assertTrue(base().set(Extra.FLUIDS, true).blocksFluids());
        assertTrue(base().set(Extra.POCKET, true).blocksFluids());
        assertFalse(base().set(Extra.WEATHER, true).blocksFluids());
    }

    private static SectorModel full(double max) {
        SectorModel m = new SectorModel();
        m.reconcile(max, max);
        return m;
    }

    @Test
    void sharesAreScaledToOneWithAFloor() {
        double[] w = SectorModel.normalized(new double[]{100, 0, 0, 0, 0, 0});
        double sum = 0;
        for (double v : w) {
            sum += v;
            assertTrue(v >= SectorModel.MIN_WEIGHT - 1e-9, "floor " + v);
        }
        assertEquals(1.0, sum, 1e-9);
        assertEquals(0.75, w[0], 1e-9);
        double[] eq = SectorModel.normalized(null);
        for (double v : eq) {
            assertEquals(1.0 / 6, v, 1e-12);
        }
    }

    @Test
    void weightsMoveCapacityAndKeepFills() {
        SectorModel m = full(1200);
        assertEquals(200, m.capacity(SectorModel.FORE), 1e-9);
        assertTrue(m.setWeights(new double[]{40, 12, 12, 12, 12, 12}));
        assertEquals(1200 * 0.4, m.capacity(SectorModel.FORE), 1e-9);
        assertEquals(1200, m.total(), 1e-6, "a full field stays full");
        assertEquals(1.0, m.fill(SectorModel.FORE), 1e-9);
        assertFalse(m.setWeights(new double[]{40, 12, 12, 12, 12, 12}), "no change");
        m.damage(SectorModel.FORE, 240, 0.5);
        assertEquals(0.5, m.fill(SectorModel.FORE), 1e-9);
        m.balance(1.0);
        double f = m.fill(SectorModel.FORE);
        for (int i = 0; i < SectorModel.COUNT; i++) {
            assertEquals(f, m.fill(i), 1e-9);
        }
        assertEquals(960, m.total(), 1e-6);
    }

    @Test
    void boostTakesFromTheOthersAndGivesItBack() {
        SectorModel m = full(1200);
        assertTrue(m.boost(SectorModel.PORT, 60));
        assertEquals(SectorModel.PORT, m.boosted());
        assertEquals(300, m.capacity(SectorModel.PORT), 1e-9);
        assertEquals(300, m.pool(SectorModel.PORT), 1e-9);
        assertEquals(1200, m.total(), 1e-6, "a boost moves integrity, it does not make any");
        assertEquals(180, m.pool(SectorModel.FORE), 1e-9);
        m.balance(1.0);
        assertEquals(300, m.pool(SectorModel.PORT), 1e-9);
        for (int t = 0; t < 59; t++) {
            assertFalse(m.tickBoost());
        }
        assertTrue(m.tickBoost());
        assertEquals(-1, m.boosted());
        assertEquals(200, m.pool(SectorModel.PORT), 1e-9);
        assertEquals(200, m.pool(SectorModel.FORE), 1e-9);
        assertEquals(1200, m.total(), 1e-6);
    }

    @Test
    void anOpenSectorCannotBeBoosted() {
        SectorModel m = full(600);
        m.damage(SectorModel.AFT, 500, 0.0);
        assertTrue(m.down(SectorModel.AFT));
        assertFalse(m.boost(SectorModel.AFT, 60));
        assertEquals(-1, m.boosted());
    }
}
