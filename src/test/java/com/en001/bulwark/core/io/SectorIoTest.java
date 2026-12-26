package com.en001.bulwark.core.io;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SectorIoTest {
    @Test
    void sectorOutputsMapToRedstone() {
        assertTrue(FieldIo.sectorOutput(IoChannel.SECTORS_OPEN));
        assertFalse(FieldIo.sectorOutput(IoChannel.HOSTILE));
        assertEquals(0, FieldIo.sectorOutput(IoChannel.SECTORS_OPEN, 0, 1, -1));
        assertEquals(15, FieldIo.sectorOutput(IoChannel.SECTORS_OPEN, 6, 1, -1));
        assertEquals(5, FieldIo.sectorOutput(IoChannel.SECTORS_OPEN, 2, 1, -1));
        assertEquals(15, FieldIo.sectorOutput(IoChannel.WEAKEST_SECTOR, 0, 1.0, -1));
        assertEquals(0, FieldIo.sectorOutput(IoChannel.WEAKEST_SECTOR, 0, 0.0, -1));
        assertEquals(0, FieldIo.sectorOutput(IoChannel.THREAT_SIDE, 0, 1, -1));
        assertEquals(1, FieldIo.sectorOutput(IoChannel.THREAT_SIDE, 0, 1, 0));
        assertEquals(6, FieldIo.sectorOutput(IoChannel.THREAT_SIDE, 0, 1, 5));
        assertTrue(IoChannel.THREAT_SIDE.analog() && !IoChannel.THREAT_SIDE.input() && IoChannel.LANDING.input());
    }

    @Test
    void gateInputsOpenTheirSide() {
        Map<IoChannel, Integer> on = Map.of(IoChannel.LANDING, 9, IoChannel.GATE_PORT, 1);
        int m = FieldIo.gateMask(ch -> on.getOrDefault(ch, 0));
        assertEquals((1 << 5) | (1 << 2), m);
        assertEquals(0, FieldIo.gateMask(ch -> 0));
    }
}
