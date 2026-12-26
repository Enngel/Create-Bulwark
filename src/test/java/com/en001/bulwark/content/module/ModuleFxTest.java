package com.en001.bulwark.content.module;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleFxTest {
    private static final float NEVER = -1e9f;

    private static ModuleFx.FieldCues cues(int bars, float hit, float collapse, float online, boolean charging, boolean fizzle,
                                           boolean spent) {
        return new ModuleFx.FieldCues(bars, hit, collapse, online, charging, fizzle, spent);
    }

    private static ModuleFx.MatrixOverlay run(ModuleFx.FieldCues c, float now, boolean reducedMotion, boolean reducedFlash) {
        ModuleFx.MatrixOverlay o = new ModuleFx.MatrixOverlay(5);
        ModuleFx.matrix(c, now, reducedMotion, reducedFlash, o);
        return o;
    }

    @Test
    void flashStartsFullAndEndsOnTime() {
        assertEquals(1f, ModuleFx.flash(0, 6), 1e-6);
        assertEquals(0f, ModuleFx.flash(6, 6), 1e-6);
        assertEquals(0f, ModuleFx.flash(-1, 6), 1e-6);
        assertTrue(ModuleFx.flash(1, 6) > ModuleFx.flash(3, 6));
    }

    @Test
    void aQuietFieldDrawsNothing() {
        ModuleFx.MatrixOverlay o = run(cues(5, NEVER, NEVER, NEVER, false, false, false), 1000, false, false);
        assertFalse(o.any());
    }

    @Test
    void aHitFlashesOnlyTheLitBarsAndIsShort() {
        ModuleFx.MatrixOverlay o = run(cues(3, 100, NEVER, NEVER, false, false, false), 101, false, false);
        for (int i = 0; i < 3; i++) {
            assertTrue(o.slot[i] > 0.4f, "lit bar " + i);
            assertEquals(ModuleFx.WHITE, o.rgb[i]);
        }
        assertEquals(0f, o.slot[3]);
        assertEquals(0f, o.slot[4]);
        assertFalse(run(cues(3, 100, NEVER, NEVER, false, false, false), 100 + ModuleFx.HIT_TICKS, false, false).any());
    }

    @Test
    void reducedFlashingSoftensEveryFlashAndDropsFlicker() {
        float full = run(cues(5, 100, NEVER, NEVER, false, false, false), 100, false, false).slot[0];
        float soft = run(cues(5, 100, NEVER, NEVER, false, false, false), 100, false, true).slot[0];
        assertEquals(full * ModuleFx.REDUCED_FLASH, soft, 1e-6);
        for (float t = 0; t < 200; t += 1) {
            assertFalse(run(cues(0, NEVER, NEVER, NEVER, false, true, false), t, false, true).any(), "no fizzle flicker");
        }
    }

    @Test
    void aCollapseFlashesEverySlotRed() {
        ModuleFx.MatrixOverlay o = run(cues(0, NEVER, 50, NEVER, false, false, false), 52, false, false);
        for (int i = 0; i < 5; i++) {
            assertTrue(o.slot[i] > 0.4f);
            assertEquals(ModuleFx.RED, o.rgb[i]);
        }
    }

    @Test
    void theRebootSweepsUpwardUnlessMotionIsReduced() {
        float t = 10 + 2 * ModuleFx.BOOT_STEP;
        ModuleFx.MatrixOverlay o = run(cues(0, NEVER, NEVER, 10, false, false, false), t, false, false);
        assertTrue(o.slot[2] > o.slot[1], "the bar that just lit is the brightest");
        assertEquals(0f, o.slot[3]);
        assertEquals(0f, o.slot[4]);
        ModuleFx.MatrixOverlay still = run(cues(0, NEVER, NEVER, 10, false, false, false), 11, true, false);
        for (int i = 1; i < 5; i++) {
            assertEquals(still.slot[0], still.slot[i], 1e-6, "all bars together with reduced motion");
        }
    }

    @Test
    void theChargingBarIsTheNextOneToFill() {
        for (int bars = 0; bars < 5; bars++) {
            ModuleFx.MatrixOverlay o = run(cues(bars, NEVER, NEVER, NEVER, true, false, false), 500, false, false);
            for (int i = 0; i < 5; i++) {
                if (i == bars) {
                    assertTrue(o.slot[i] > 0f);
                    assertEquals(ModuleFx.CHARGE, o.rgb[i]);
                } else {
                    assertEquals(0f, o.slot[i]);
                }
            }
        }
        assertFalse(run(cues(5, NEVER, NEVER, NEVER, true, false, false), 500, false, false).any(), "full: nothing to fill");
        float a = run(cues(2, NEVER, NEVER, NEVER, true, false, false), 10, true, false).slot[2];
        float b = run(cues(2, NEVER, NEVER, NEVER, true, false, false), 30, true, false).slot[2];
        assertEquals(a, b, 1e-6);
    }

    @Test
    void fizzleNeverChangesFasterThanItsStep() {
        float last = -1;
        int changes = 0;
        for (float t = 0; t < 20 * 10; t += 1) {
            float v = run(cues(0, NEVER, NEVER, NEVER, false, true, false), t, false, false).slot[0];
            if (last >= 0 && v != last) {
                changes++;
            }
            last = v;
        }
        assertTrue(changes <= 200 / ModuleFx.FIZZLE_STEP, "at most one change per step: " + changes);
    }

    @Test
    void dumpTimelinesForTheReferenceSheets() throws java.io.IOException {
        java.nio.file.Path dir = java.nio.file.Path.of("build", "reports", "module_fx");
        java.nio.file.Files.createDirectories(dir);
        java.util.Map<String, ModuleFx.FieldCues> events = new java.util.LinkedHashMap<>();
        events.put("hit", cues(4, 0, NEVER, NEVER, false, false, false));
        events.put("collapse", cues(0, NEVER, 0, NEVER, false, false, false));
        events.put("reboot", cues(0, NEVER, NEVER, 0, false, false, false));
        events.put("charging", cues(2, NEVER, NEVER, NEVER, true, false, false));
        events.put("fizzle", cues(0, NEVER, NEVER, NEVER, false, true, false));
        events.put("outer_spent", cues(5, NEVER, NEVER, NEVER, false, false, true));
        for (var e : events.entrySet()) {
            StringBuilder sb = new StringBuilder("tick,s0,c0,s1,c1,s2,c2,s3,c3,s4,c4,crystal,crystal_c\n");
            for (int t = 0; t <= 80; t++) {
                ModuleFx.MatrixOverlay o = run(e.getValue(), t, false, false);
                sb.append(t);
                for (int i = 0; i < 5; i++) {
                    sb.append(',').append(String.format(java.util.Locale.ROOT, "%.3f", o.slot[i])).append(',')
                            .append(String.format("%06X", o.rgb[i]));
                }
                sb.append(',').append(String.format(java.util.Locale.ROOT, "%.3f", o.crystal)).append(',')
                        .append(String.format("%06X", o.crystalRgb)).append('\n');
            }
            java.nio.file.Files.writeString(dir.resolve("matrix_" + e.getKey() + ".csv"), sb.toString());
        }
        assertTrue(java.nio.file.Files.exists(dir.resolve("matrix_hit.csv")));
    }

    @Test
    void aSpentOuterShellLightsTheCrystal() {
        ModuleFx.MatrixOverlay o = run(cues(5, NEVER, NEVER, NEVER, false, false, true), 30, false, false);
        assertTrue(o.crystal > 0f);
        assertEquals(ModuleFx.AMBER, o.crystalRgb);
    }
}
