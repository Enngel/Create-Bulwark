package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PanelStressTest {
    @Test
    void directionsMapToDistinctPanels() {
        int east = PanelStress.panelOf(1, 0.1, 0), west = PanelStress.panelOf(-1, 0.1, 0);
        int top = PanelStress.panelOf(0, 1, 0), bottom = PanelStress.panelOf(0, -1, 0);
        assertNotEquals(east, west);
        assertNotEquals(top, bottom);
        for (int p : new int[]{east, west, top, bottom}) {
            assertTrue(p >= 0 && p < PanelStress.COUNT);
        }
        for (int p = 0; p < PanelStress.COUNT; p++) {
            for (int n : PanelStress.neighbours(p)) {
                assertTrue(n >= 0 && n < PanelStress.COUNT && n != p);
            }
        }
    }

    @Test
    void focusedHitsOpenABreachThatResealsAsStressFades() {
        PanelStress s = new PanelStress();
        int p = PanelStress.panelOf(1, 0.1, 0);
        assertFalse(s.add(p, 0.6, 0.5));
        assertFalse(s.open(p));
        assertTrue(s.add(p, 0.6, 0.5));
        assertTrue(s.open(p));
        assertEquals(1, s.openCount());
        int ticks = 0;
        while (s.open(p) && ticks < 10000) {
            s.tick(0.004, 0.3);
            ticks++;
        }
        assertFalse(s.open(p));
        assertTrue(ticks > 50 && ticks < 400, "resealed after " + ticks + " ticks");
    }

    @Test
    void hitsNextToABreachWidenItAndBigHolesHealFromTheEdges() {
        PanelStress s = new PanelStress();
        int p = PanelStress.panelOf(1, 0.1, 0);
        s.add(p, 1.0, 0.5);
        int n = PanelStress.neighbours(p)[0];
        assertTrue(s.add(n, 0.7, 0.5));
        PanelStress far = new PanelStress();
        assertFalse(far.add(n, 0.7, 0.5));
        double before = s.stress(p);
        s.tick(0.01, 0.0);
        double hole = before - s.stress(p);
        PanelStress lone = new PanelStress();
        lone.add(p, 1.0, 0.5);
        double b2 = lone.stress(p);
        lone.tick(0.01, 0.0);
        assertTrue(hole < b2 - lone.stress(p));
        s.clear();
        assertEquals(0, s.openCount());
    }
}
