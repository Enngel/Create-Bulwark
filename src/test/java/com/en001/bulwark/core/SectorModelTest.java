package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SectorModelTest {
    private static SectorModel full(double max) {
        SectorModel m = new SectorModel();
        m.reconcile(max, max);
        return m;
    }

    @Test
    void classifiesRelativeToFore() {
        assertEquals(SectorModel.FORE, SectorModel.classify(0, 0, -5, 0, -1));
        assertEquals(SectorModel.AFT, SectorModel.classify(0, 0, 5, 0, -1));
        assertEquals(SectorModel.STARBOARD, SectorModel.classify(5, 0, 0, 0, -1));
        assertEquals(SectorModel.PORT, SectorModel.classify(-5, 0, 0, 0, -1));
        assertEquals(SectorModel.DORSAL, SectorModel.classify(1, 6, 1, 0, -1));
        assertEquals(SectorModel.VENTRAL, SectorModel.classify(1, -6, 1, 0, -1));
        assertEquals(SectorModel.FORE, SectorModel.classify(5, 0, 0, 1, 0));
        assertEquals(SectorModel.STARBOARD, SectorModel.classify(0, 0, 5, 1, 0));
        assertEquals(SectorModel.PORT, SectorModel.classify(0, 0, -5, 1, 0));
        assertEquals(SectorModel.FORE, SectorModel.classify(0, 0, -5, 0, 0));
    }

    @Test
    void sectorsSumToTheIntegrityAndFollowItsChanges() {
        SectorModel m = full(1200);
        assertEquals(1200, m.total(), 1e-9);
        assertEquals(200, m.pool(SectorModel.FORE), 1e-9);
        m.reconcile(600, 1200);
        assertEquals(600, m.total(), 1e-9);
        m.reconcile(600, 2400);
        assertEquals(600, m.total(), 1e-9);
        m.reconcile(0, 2400);
        assertEquals(0, m.total(), 1e-9);
        assertFalse(m.allDown());
    }

    @Test
    void aBrokenSectorOpensSpillsAndTheOthersHold() {
        SectorModel m = full(600);
        SectorModel.Hit h = m.damage(SectorModel.FORE, 140, 0.5);
        assertTrue(h.fell());
        assertTrue(h.leaks());
        assertEquals(100, h.absorbed(), 1e-9);
        assertEquals(20, h.spilled(), 1e-9);
        assertEquals(20, h.lost(), 1e-9);
        assertTrue(m.down(SectorModel.FORE));
        assertEquals(95, m.pool(SectorModel.PORT), 1e-9);
        assertEquals(100, m.pool(SectorModel.AFT), 1e-9);
        SectorModel.Hit again = m.damage(SectorModel.FORE, 50, 0.5);
        assertTrue(again.wasDown());
        assertEquals(480, m.total(), 1e-9);
        assertFalse(m.allDown());
    }

    @Test
    void balanceMovesIntegrityToTheHitSectorAndConservesIt() {
        SectorModel m = full(600);
        m.damage(SectorModel.FORE, 60, 0.5);
        double before = m.total();
        for (int i = 0; i < 50; i++) {
            m.balance(0.2);
        }
        assertEquals(before, m.total(), 1e-9);
        assertEquals(m.pool(SectorModel.AFT), m.pool(SectorModel.FORE), 1e-3);
    }

    @Test
    void regenFavoursTheThreatSectorAndReopensAtTheThreshold() {
        SectorModel m = full(600);
        m.damage(SectorModel.FORE, 100, 0.5);
        m.damage(SectorModel.AFT, 50, 0.5);
        assertTrue(m.down(SectorModel.FORE));
        double used = m.regen(20, SectorModel.FORE, 0.5, 0.25);
        assertEquals(20, used, 1e-9);
        assertTrue(m.pool(SectorModel.FORE) >= 10 - 1e-9);
        assertTrue(m.down(SectorModel.FORE));
        m.regen(40, SectorModel.FORE, 0.5, 0.25);
        assertFalse(m.down(SectorModel.FORE));
        m.regen(10_000, -1, 0, 0.25);
        assertEquals(600, m.total(), 1e-9);
    }

    @Test
    void savedFractionsComeBackAgainstTheNewMaximum() {
        SectorModel m = full(600);
        m.damage(SectorModel.PORT, 150, 0.5);
        double[] f = m.fills();
        int down = m.downMask();
        SectorModel loaded = new SectorModel();
        loaded.loadFractions(f, down, 1200);
        for (int i = 0; i < SectorModel.COUNT; i++) {
            assertEquals(f[i], loaded.fill(i), 1e-9);
            assertEquals(m.down(i), loaded.down(i));
        }
        assertEquals(m.total() * 2, loaded.total(), 1e-9);
    }

    @Test
    void threatSectorTurnsWithTheShip() {
        double[] ex = {1, 0, 0}, ey = {0, 1, 0}, ez = {0, 0, 1};
        assertEquals(SectorModel.FORE, SectorModel.classifyWorld(new double[]{0, 2, -30}, ex, ey, ez, 0, -1));
        assertEquals(SectorModel.DORSAL, SectorModel.classifyWorld(new double[]{3, 40, -2}, ex, ey, ez, 0, -1));
        double[] rx = {0, 0, -1}, ry = {0, 1, 0}, rz = {1, 0, 0};
        assertEquals(SectorModel.STARBOARD, SectorModel.classifyWorld(new double[]{0, 0, -30}, rx, ry, rz, 0, -1));
        assertEquals(SectorModel.AFT, SectorModel.classifyWorld(new double[]{30, 0, 0}, rx, ry, rz, 0, -1));
    }

    @Test
    void everySectorDownMeansCollapse() {
        SectorModel m = full(600);
        for (int s = 0; s < SectorModel.COUNT; s++) {
            m.damage(s, 1000, 0.5);
        }
        assertTrue(m.allDown());
        assertEquals(0b111111, m.downMask());
    }

    @Test
    void aDebtFallsOnASideThatStands() {
        SectorModel m = full(1200);
        assertEquals(SectorModel.AFT, m.standing(SectorModel.AFT));
        assertEquals(SectorModel.FORE, m.standing(-1), "no hit yet");
        m.damage(SectorModel.AFT, 5000, 0);
        m.damage(SectorModel.PORT, 50, 0);
        int s = m.standing(SectorModel.AFT);
        assertTrue(s != SectorModel.AFT && s != SectorModel.PORT && !m.down(s), "the fullest standing side, got " + s);
        double before = m.total();
        m.damage(s, 40, 0);
        assertEquals(before - 40, m.total(), 1e-9);
    }
}
