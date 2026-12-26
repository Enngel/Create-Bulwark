package com.en001.bulwark.core.io;

import com.en001.bulwark.core.CoreState;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldIoTest {
    private static FieldIo.Status status(CoreState state, double fraction) {
        return new FieldIo.Status(state, true, fraction, 20.0, 20.0, 150.0, 5000.0, 20000.0, false, false);
    }

    @Test
    void channelOrderIsSavedAndAppendOnly() {
        assertEquals(List.of("STANDBY", "ENABLE", "SIZE", "STYLE", "TYPE", "INTEGRITY", "ONLINE", "STRAINED", "CRITICAL",
                        "COLLAPSED", "HIT", "TEMPERATURE", "CHARGE", "HOSTILE",
                        "LANDING", "GATE_FORE", "GATE_AFT", "GATE_PORT", "GATE_STARBOARD", "GATE_TOP",
                        "SECTORS_OPEN", "WEAKEST_SECTOR", "THREAT_SIDE",
                        "THREAT_DISTANCE", "POWER",
                        "ENERGY", "STARVED", "OVERHEAT", "PERK", "BOOST_SIDE", "PROTOCOL", "CELLS", "FALLING"),
                Arrays.stream(IoChannel.values()).map(Enum::name).toList());
        java.util.Set<String> inputs = java.util.Set.of("STANDBY", "ENABLE", "SIZE", "STYLE", "TYPE",
                "LANDING", "GATE_FORE", "GATE_AFT", "GATE_PORT", "GATE_STARBOARD", "GATE_TOP", "POWER", "BOOST_SIDE", "PROTOCOL");
        for (IoChannel c : IoChannel.values()) {
            assertEquals(inputs.contains(c.name()), c.input(), c.name());
        }
        assertEquals(IoChannel.STANDBY, IoChannel.byId(-1));
        assertEquals(IoChannel.STANDBY, IoChannel.byId(99));
    }

    @Test
    void linkModeListsEveryChannelInOrder() throws IOException {
        Path src = Path.of("src/main/java/com/en001/bulwark/content/link/LinkMode.java");
        Matcher m = Pattern.compile("^\\s+(\\w+)\\(IoChannel\\.(\\w+),", Pattern.MULTILINE)
                .matcher(Files.readString(src, StandardCharsets.UTF_8));
        List<String> modes = new ArrayList<>();
        while (m.find()) {
            assertEquals(m.group(1), m.group(2), "LinkMode." + m.group(1) + " must carry the channel of the same name");
            modes.add(m.group(2));
        }
        assertEquals(Arrays.stream(IoChannel.values()).map(Enum::name).toList(), modes);
    }

    @Test
    void integrityAndStateOutputs() {
        assertEquals(15, FieldIo.output(IoChannel.INTEGRITY, status(CoreState.ONLINE, 1.0)));
        assertEquals(8, FieldIo.output(IoChannel.INTEGRITY, status(CoreState.ONLINE, 0.5)));
        assertEquals(0, FieldIo.output(IoChannel.INTEGRITY, status(CoreState.LOCKOUT, 0.0)));
        FieldIo.Status noPool = new FieldIo.Status(CoreState.ONLINE, false, 0, 20, 20, 150, 0, 0, false, false);
        assertEquals(15, FieldIo.output(IoChannel.INTEGRITY, noPool));

        assertEquals(15, FieldIo.output(IoChannel.ONLINE, status(CoreState.COLD_START, 0.05)));
        assertEquals(0, FieldIo.output(IoChannel.ONLINE, status(CoreState.STANDBY, 1.0)));
        assertEquals(15, FieldIo.output(IoChannel.STRAINED, status(CoreState.STRAINED, 0.4)));
        assertEquals(15, FieldIo.output(IoChannel.STRAINED, status(CoreState.CRITICAL, 0.1)));
        assertEquals(0, FieldIo.output(IoChannel.STRAINED, status(CoreState.ONLINE, 0.9)));
        assertEquals(15, FieldIo.output(IoChannel.CRITICAL, status(CoreState.CRITICAL, 0.1)));
        assertEquals(0, FieldIo.output(IoChannel.CRITICAL, status(CoreState.STRAINED, 0.4)));
        assertEquals(15, FieldIo.output(IoChannel.COLLAPSED, status(CoreState.LOCKOUT, 0)));
        assertEquals(0, FieldIo.output(IoChannel.COLLAPSED, status(CoreState.COLD_START, 0.05)));
    }

    @Test
    void analogAndPulseOutputs() {
        FieldIo.Status hot = new FieldIo.Status(CoreState.ONLINE, true, 1, 85.0, 20.0, 150.0, 20000, 20000, true, true);
        assertEquals(8, FieldIo.output(IoChannel.TEMPERATURE, hot));
        assertEquals(15, FieldIo.output(IoChannel.CHARGE, hot));
        assertEquals(15, FieldIo.output(IoChannel.HOSTILE, hot));
        assertEquals(15, FieldIo.output(IoChannel.HIT, hot));
        FieldIo.Status cold = new FieldIo.Status(CoreState.ONLINE, true, 1, 5.0, 20.0, 150.0, 0, 0, false, false);
        assertEquals(0, FieldIo.output(IoChannel.TEMPERATURE, cold));
        assertEquals(0, FieldIo.output(IoChannel.CHARGE, cold));
        assertEquals(0, FieldIo.output(IoChannel.HOSTILE, cold));
        assertEquals(0, FieldIo.output(IoChannel.HIT, cold));
        FieldIo.Status melt = new FieldIo.Status(CoreState.ONLINE, true, 1, 400.0, 20.0, 150.0, 0, 0, false, false);
        assertEquals(15, FieldIo.output(IoChannel.TEMPERATURE, melt));
    }

    @Test
    void inputsSendNothing() {
        for (IoChannel c : IoChannel.values()) {
            if (c.input()) {
                assertEquals(0, FieldIo.output(c, status(CoreState.ONLINE, 1.0)), c.name());
            }
        }
        assertEquals(0, FieldIo.output(IoChannel.INTEGRITY, null));
    }

    @Test
    void sizeMapsTheLensRange() {
        assertTrue(Double.isNaN(FieldIo.sizeFor(0)));
        assertTrue(Double.isNaN(FieldIo.sizeFor(-3)));
        assertEquals(0.5, FieldIo.sizeFor(1), 1e-9);
        assertEquals(3.0, FieldIo.sizeFor(15), 1e-9);
        assertEquals(3.0, FieldIo.sizeFor(40), 1e-9);
        double prev = 0;
        for (int s = 1; s <= 15; s++) {
            double v = FieldIo.sizeFor(s);
            assertTrue(v > prev, "size grows with the signal at " + s);
            assertEquals(0.0, Math.abs(v * 20.0 - Math.round(v * 20.0)), 1e-9, "0.05 steps at " + s);
            assertTrue(v >= FieldIo.SIZE_MIN && v <= FieldIo.SIZE_MAX);
            prev = v;
        }
    }

    @Test
    void presetsPickByStrength() {
        List<String> list = List.of("a", "b", "c");
        assertNull(FieldIo.preset(list, 0));
        assertEquals("a", FieldIo.preset(list, 1));
        assertEquals("c", FieldIo.preset(list, 3));
        assertEquals("c", FieldIo.preset(list, 15));
        assertNull(FieldIo.preset(List.of(), 5));
        assertNull(FieldIo.preset(null, 5));
    }

    @Test
    void standbyRules() {
        assertFalse(FieldIo.standby(-1, -1));
        assertTrue(FieldIo.standby(1, -1));
        assertFalse(FieldIo.standby(0, -1));
        assertTrue(FieldIo.standby(-1, 0));
        assertFalse(FieldIo.standby(-1, 7));
        assertTrue(FieldIo.standby(15, 15));
    }

    @Test
    void boardKeepsOneEntryPerLink() {
        IoBoard b = new IoBoard();
        long core = 100L, other = 200L;
        assertEquals(-1, b.max(core, IoChannel.SIZE));
        assertTrue(b.put(1L, core, IoChannel.SIZE, 4));
        assertFalse(b.put(1L, core, IoChannel.SIZE, 4), "same value is no change");
        assertTrue(b.put(2L, core, IoChannel.SIZE, 9));
        assertTrue(b.put(3L, core, IoChannel.ENABLE, 0));
        assertEquals(9, b.max(core, IoChannel.SIZE));
        assertEquals(0, b.max(core, IoChannel.ENABLE));
        assertEquals(-1, b.max(core, IoChannel.STYLE));
        assertEquals(3, b.count(core));

        b.put(2L, core, IoChannel.STYLE, 9);
        assertEquals(4, b.max(core, IoChannel.SIZE));
        assertEquals(9, b.max(core, IoChannel.STYLE));
        b.put(1L, other, IoChannel.SIZE, 12);
        assertEquals(-1, b.max(core, IoChannel.SIZE));
        assertEquals(12, b.max(other, IoChannel.SIZE));
        assertEquals(3, b.size());

        assertTrue(b.remove(3L));
        assertFalse(b.remove(3L));
        assertEquals(-1, b.max(core, IoChannel.ENABLE));
        b.remove(2L);
        assertEquals(0, b.count(core));
        b.put(5L, core, IoChannel.SIZE, 99);
        assertEquals(15, b.max(core, IoChannel.SIZE), "strength is clamped to 15");
        b.clear();
        assertEquals(0, b.size());
    }
}
