package com.en001.bulwark.core.io;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ThreatDistanceTest {
    @Test
    void closerIsStronger() {
        assertEquals(15, FieldIo.threatDistance(0, 128));
        assertEquals(8, FieldIo.threatDistance(64, 128));
        assertEquals(1, FieldIo.threatDistance(128, 128), "at the edge of the range it still reads 1");
        assertEquals(1, FieldIo.threatDistance(500, 128));
        int last = 16;
        for (double d = 0; d <= 140; d += 0.5) {
            int v = FieldIo.threatDistance(d, 128);
            assertTrue(v <= last && v >= 1 && v <= 15, "d=" + d + " v=" + v);
            last = v;
        }
    }

    @Test
    void noHostileIsZero() {
        assertEquals(0, FieldIo.threatDistance(-1, 128));
        assertEquals(0, FieldIo.threatDistance(Double.NaN, 128));
        assertEquals(0, FieldIo.threatDistance(10, 0));
    }

    @Test
    void itIsAnAnalogOutput() {
        assertTrue(IoChannel.THREAT_DISTANCE.analog());
        assertFalse(IoChannel.THREAT_DISTANCE.input());
        assertFalse(FieldIo.sectorOutput(IoChannel.THREAT_DISTANCE));
        assertEquals(0, FieldIo.output(IoChannel.THREAT_DISTANCE, null));
        assertEquals("create_bulwark.link.channel.threat_distance", IoChannel.THREAT_DISTANCE.key());
    }
}
