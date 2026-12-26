package com.en001.bulwark.visibility;

import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.shape.ShapeSpec;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VisibilityTest {
    @Test
    void mapPermissionAndGeometryStayCurrentEvenWhenTheChunkIsTracked() {
        var dome = ShapeSpec.dome(0.5, 0.5, 0.5, 64);
        var outline = new FieldPresence.Outline(dome, (byte) 4, "dome", "a", -1, 0);
        var sent = new FieldPresence.Sent(outline, 37, true);
        for (boolean tracking : new boolean[]{true, false}) {
            assertTrue(sent.current(outline, 37, true, tracking));
            assertFalse(sent.current(outline, 37, false, tracking), "team or trust revoked, or maps disabled");
            assertFalse(new FieldPresence.Sent(outline, 37, false).current(outline, 37, true, tracking), "access granted");
            assertFalse(sent.current(new FieldPresence.Outline(dome, (byte) 4, "dome", "a", -1, Barrier.PLAYERS_IN), 37, true, tracking));
            assertFalse(sent.current(new FieldPresence.Outline(dome, (byte) 4, "dome", "a", 0xFFAABB, 0), 37, true, tracking));
            assertFalse(sent.current(new FieldPresence.Outline(dome, (byte) 3, "dome", "a", -1, 0), 37, true, tracking));
            var resized = ShapeSpec.dome(0.5, 0.5, 0.5, 120);
            assertFalse(sent.current(new FieldPresence.Outline(resized, (byte) 4, "dome", "a", -1, 0), 37, true, tracking));
        }
        assertTrue(sent.current(outline, 38, true, true), "tracked players already receive visual pulses");
        assertFalse(sent.current(outline, 38, true, false), "leaving tracking catches up with the current look");
    }

    @Test
    void buriedSolidShellGivesShortRangeWarningAndNeverWidensTheConfiguredRange() {
        assertTrue(FieldPresence.visible(48, 384, false, true, Barrier.PLAYERS_IN));
        assertTrue(FieldPresence.visible(0, 384, true, true, Barrier.VEHICLES_OUT));
        assertFalse(FieldPresence.visible(49, 384, true, true, Barrier.PLAYERS_IN));
        assertFalse(FieldPresence.visible(17, 16, false, true, Barrier.PLAYERS_IN));
        assertFalse(FieldPresence.visible(0, 384, false, true, 0));
        assertTrue(FieldPresence.visible(384, 384, false, false, 0));
        assertFalse(FieldPresence.visible(385, 384, false, false, 0));
        assertTrue(FieldPresence.visible(385, 384, true, false, 0));
        assertFalse(FieldPresence.visible(401, 384, true, false, 0));
    }

    @Test
    void rangeGrowsWithTheFieldAndStopsAtTheLimit() {
        assertEquals(112, VisibilityRange.of(4, 384), 1e-9);
        assertEquals(256, VisibilityRange.of(64, 384), 1e-9);
        assertEquals(384, VisibilityRange.of(256, 384), 1e-9);
        assertEquals(64, VisibilityRange.of(256, 64), 1e-9, "a lower configured limit always wins");
    }

    @Test
    void fadeHasNoJump() {
        double previous = VisibilityRange.fade(0, 200);
        assertEquals(1, previous, 1e-9);
        for (double d = 0; d <= 210; d += 0.5) {
            double f = VisibilityRange.fade(d, 200);
            assertTrue(f <= previous + 1e-9 && previous - f < 0.03, "at " + d);
            previous = f;
        }
        assertEquals(0, previous, 1e-9);
    }

    @Test
    void regionIndexNeverMissesAnEntryThatCoversThePoint() {
        Random r = new Random(5);
        RegionIndex<Integer> index = new RegionIndex<>();
        double[][] rects = new double[300][];
        for (int i = 0; i < rects.length; i++) {
            double x = r.nextDouble() * 20000 - 10000, z = r.nextDouble() * 20000 - 10000, half = 50 + r.nextDouble() * 600;
            rects[i] = new double[]{x - half, z - half, x + half, z + half};
            index.put(i, rects[i][0], rects[i][1], rects[i][2], rects[i][3]);
        }
        for (int i = 0; i < rects.length; i += 3) {
            rects[i] = new double[]{rects[i][0] + 900, rects[i][1], rects[i][2] + 900, rects[i][3]};
            index.put(i, rects[i][0], rects[i][1], rects[i][2], rects[i][3]);
        }
        for (int i = 1; i < rects.length; i += 3) {
            index.remove(i);
            rects[i] = null;
        }
        int visited = 0;
        for (int k = 0; k < 4000; k++) {
            double x = r.nextDouble() * 22000 - 11000, z = r.nextDouble() * 22000 - 11000;
            Set<Integer> near = new HashSet<>(index.near(x, z));
            visited += near.size();
            for (int i = 0; i < rects.length; i++) {
                if (rects[i] != null && x >= rects[i][0] && x <= rects[i][2] && z >= rects[i][1] && z <= rects[i][3]) {
                    assertTrue(near.contains(i));
                }
                assertFalse(rects[i] == null && near.contains(i), "a removed entry is gone");
            }
        }
        assertTrue(visited / 4000.0 < 10, "a lookup only sees its own region");
        for (int i = 0; i < rects.length; i++) {
            index.remove(i);
        }
        assertTrue(index.isEmpty());
        assertEquals(0, index.cellCount(), "no empty cell is kept");
    }

    @Test
    void barrierFollowsTheGates() {
        PassageRules open = PassageRules.base();
        assertFalse(Barrier.solid(Barrier.of(open)));
        assertFalse(Barrier.solid(Barrier.of(null)));
        int inOnly = Barrier.of(open.copy().setGate(PassageRules.Category.PLAYERS, PassageRules.Gate.IN_ONLY));
        assertFalse(Barrier.stops(inOnly, false, false));
        assertTrue(Barrier.stops(inOnly, true, false));
        int ships = Barrier.of(open.copy().setGate(PassageRules.Category.CONTRAPTIONS, PassageRules.Gate.BLOCK));
        assertFalse(Barrier.stops(ships, false, false), "someone on foot walks through");
        assertTrue(Barrier.stops(ships, false, true));
        int solid = Barrier.of(open.copy().set(PassageRules.Extra.SOLID, true).setAlliesPass(true));
        assertTrue(Barrier.stops(solid, false, false) && Barrier.stops(solid, true, true));
        assertTrue((solid & Barrier.ALLIES_PASS) != 0);
        assertEquals(0, Barrier.of(open.copy().setAlliesPass(true)), "nothing to pass through");
        for (PassageRules.Extra e : PassageRules.Extra.values()) {
            assertEquals(0, e.bit() & (Barrier.PLAYERS_IN | Barrier.PLAYERS_OUT | Barrier.VEHICLES_IN | Barrier.VEHICLES_OUT | Barrier.ALLIES_PASS));
        }
    }
}
