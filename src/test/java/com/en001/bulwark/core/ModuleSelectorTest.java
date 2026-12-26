package com.en001.bulwark.core;

import com.en001.bulwark.content.module.ModuleType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.en001.bulwark.content.module.ModuleType.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleSelectorTest {
    private static List<ModuleSelector.Candidate> of(ModuleType... types) {
        List<ModuleSelector.Candidate> l = new ArrayList<>();
        for (int i = 0; i < types.length; i++) {
            l.add(new ModuleSelector.Candidate(types[i], i, false));
        }
        return l;
    }

    private static long count(ModuleSelector.Selection s, ModuleSelector.Reason r) {
        return s.ignored().stream().filter(i -> i.reason() == r).count();
    }

    @Test
    void theLimitKeepsTheNearestModulesInScanOrder() {
        ModuleSelector.Selection s = ModuleSelector.select(of(INTEGRITY_MATRIX, INTEGRITY_MATRIX, INTEGRITY_MATRIX), 1, 4);
        assertEquals(1, s.accepted().size());
        assertEquals(0, s.accepted().get(0).key(), "the first in scan order wins");
        assertEquals(2, count(s, ModuleSelector.Reason.OVER_LIMIT));
        assertEquals(1, s.used());
        assertEquals(1, s.limit());
        assertTrue(s.overLimit());
        assertEquals(s, ModuleSelector.select(of(INTEGRITY_MATRIX, INTEGRITY_MATRIX, INTEGRITY_MATRIX), 1, 4), "deterministic");
    }

    @Test
    void theHullsMatricesAreHardwareAndTakeNoSlot() {
        ModuleSelector.Selection s = ModuleSelector.select(of(INTEGRITY_MATRIX, INTEGRITY_MATRIX, INTEGRITY_MATRIX,
                REGENERATOR_COIL, REGENERATOR_COIL), 1, 4, java.util.Set.of(INTEGRITY_MATRIX));
        assertEquals(4, s.accepted().size(), "three matrices plus the one coil that fits the limit");
        assertEquals(1, s.used());
        assertTrue(s.overLimit());
    }

    @Test
    void configurationCarriersNeverUseASlotSoTheLimitCannotDropTheShape() {
        ModuleSelector.Selection s = ModuleSelector.select(
                of(INTEGRITY_MATRIX, INTEGRITY_MATRIX, ARCHITECT_TABLE, SHAPE_LENS, PATTERN_PROJECTOR, FREQUENCY_MODULATOR,
                        SECTOR_DISTRIBUTOR), 2, 4);
        assertEquals(7, s.accepted().size());
        assertEquals(2, s.used());
        assertFalse(s.overLimit());
        ModuleSelector.Selection z = ModuleSelector.select(of(INTEGRITY_MATRIX, SHAPE_LENS, ARCHITECT_TABLE), 0, 4);
        assertEquals(List.of(SHAPE_LENS, ARCHITECT_TABLE), z.accepted().stream().map(ModuleSelector.Candidate::type).toList());
    }

    @Test
    void aSecondCarrierIsIgnoredAsADuplicate() {
        ModuleSelector.Selection s = ModuleSelector.select(of(SHAPE_LENS, SHAPE_LENS, PATTERN_PROJECTOR, PATTERN_PROJECTOR,
                ARCHITECT_TABLE, ARCHITECT_TABLE), 24, 4);
        assertEquals(3, s.accepted().size());
        assertEquals(3, count(s, ModuleSelector.Reason.DUPLICATE));
        assertEquals(List.of(0L, 2L, 4L), s.accepted().stream().map(ModuleSelector.Candidate::key).toList());
    }

    @Test
    void coilsAboveTheWorkingMaximumAreIgnoredAndUseNoSlot() {
        ModuleSelector.Selection s = ModuleSelector.select(of(REGENERATOR_COIL, REGENERATOR_COIL, REGENERATOR_COIL,
                REGENERATOR_COIL, REGENERATOR_COIL, REGENERATOR_COIL, INTEGRITY_MATRIX), 5, 4);
        assertEquals(5, s.accepted().size());
        assertEquals(2, count(s, ModuleSelector.Reason.SURPLUS_COIL));
        assertEquals(5, s.used());
        assertFalse(s.overLimit(), "the surplus coils did not take the matrix's slot");
    }

    @Test
    void foreignModulesAreReportedNotClaimed() {
        List<ModuleSelector.Candidate> l = new ArrayList<>(of(ENERGY_PORT));
        l.add(new ModuleSelector.Candidate(ENERGY_PORT, 9, true));
        ModuleSelector.Selection s = ModuleSelector.select(l, 24, 4);
        assertEquals(1, s.accepted().size());
        assertEquals(1, count(s, ModuleSelector.Reason.FOREIGN));
        assertEquals(9, s.ignored().get(0).key());
    }

    @Test
    void anEnergyPortOverTheLimitIsNotAccepted() {
        ModuleSelector.Selection s = ModuleSelector.select(of(INTEGRITY_MATRIX, ENERGY_PORT), 1, 4);
        assertEquals(List.of(INTEGRITY_MATRIX), s.accepted().stream().map(ModuleSelector.Candidate::type).toList());
        assertEquals(ENERGY_PORT, s.ignored().get(0).type());
    }
}
