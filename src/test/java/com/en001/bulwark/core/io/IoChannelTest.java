package com.en001.bulwark.core.io;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IoChannelTest {
    private static final List<String> SAVED = List.of("STANDBY", "ENABLE", "SIZE", "STYLE", "TYPE", "INTEGRITY", "ONLINE", "STRAINED",
            "CRITICAL", "COLLAPSED", "HIT", "TEMPERATURE", "CHARGE", "HOSTILE", "LANDING", "GATE_FORE", "GATE_AFT", "GATE_PORT",
            "GATE_STARBOARD", "GATE_TOP", "SECTORS_OPEN", "WEAKEST_SECTOR", "THREAT_SIDE", "THREAT_DISTANCE", "POWER",
            "ENERGY", "STARVED", "OVERHEAT", "PERK", "BOOST_SIDE", "PROTOCOL", "CELLS", "FALLING");

    @Test
    void savedChannelNumbersStillMeanTheSame() {
        for (int i = 0; i < SAVED.size(); i++) {
            assertEquals(SAVED.get(i), IoChannel.byId(i).name(), "number " + i);
        }
        assertEquals(IoChannel.STANDBY, IoChannel.byId(-1));
        assertEquals(IoChannel.STANDBY, IoChannel.byId(IoChannel.values().length), "a number from a newer version");
    }

    @Test
    void onlyInputsReshape() {
        for (IoChannel c : IoChannel.values()) {
            assertFalse(c.reshapes() && !c.input(), c.name());
        }
        assertTrue(IoChannel.GATE_TOP.reshapes(), "a side opens at once, not at the next scan");
        assertFalse(IoChannel.STANDBY.reshapes(), "standby is read on every tick anyway");
    }

    @Test
    void aFaintPerkStillReadsOne() {
        assertEquals(0, FieldIo.atLeastOne(0));
        assertEquals(1, FieldIo.atLeastOne(0.001));
        assertEquals(8, FieldIo.atLeastOne(0.5));
        assertEquals(15, FieldIo.atLeastOne(1));
        assertEquals(0, FieldIo.atLeastOne(Double.NaN));
    }

    @Test
    void theEnergyWarningDoesNotFlutter() {
        assertFalse(FieldIo.low(false, 0.25));
        assertTrue(FieldIo.low(false, 0.19));
        assertTrue(FieldIo.low(true, 0.25), "still low until it has recovered a little");
        assertFalse(FieldIo.low(true, 0.3));
    }

    @Test
    void theFallComesCloser() {
        assertEquals(0, FieldIo.falling(-1));
        assertEquals(0, FieldIo.falling(Double.POSITIVE_INFINITY));
        assertEquals(1, FieldIo.falling(1800));
        assertEquals(8, FieldIo.falling(20));
        assertEquals(15, FieldIo.falling(10));
        assertEquals(15, FieldIo.falling(0));
        int last = 1;
        for (double s = 600; s >= 0; s -= 0.5) {
            int now = FieldIo.falling(s);
            assertTrue(now >= last, "at " + s);
            last = now;
        }
    }
}
