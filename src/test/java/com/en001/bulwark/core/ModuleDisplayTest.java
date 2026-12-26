package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleDisplayTest {
    private static int heat(double t) {
        return ModuleDisplay.heat(t, 60, 90, 120, 150);
    }

    @Test
    void coilHeatFollowsTheTemperatureBands() {
        assertEquals(0, heat(20));
        assertEquals(0, heat(59.9));
        assertEquals(1, heat(60));
        assertEquals(1, heat(89.9));
        assertEquals(2, heat(90));
        assertEquals(3, heat(120));
        assertEquals(3, heat(149.9));
        assertEquals(4, heat(150));
        assertEquals(4, heat(400));
        assertEquals(0, ModuleDisplay.heat(null));
        for (HeatBand b : HeatBand.values()) {
            assertEquals(b.ordinal(), ModuleDisplay.heat(b));
        }
    }

    @Test
    void integrityBars() {
        assertEquals(0, ModuleDisplay.bars(0.0, true));
        assertEquals(0, ModuleDisplay.bars(-0.5, true));
        assertEquals(0, ModuleDisplay.bars(Double.NaN, true));
        assertEquals(0, ModuleDisplay.bars(1.0, false), "no matrix pool, no bars");
        assertEquals(1, ModuleDisplay.bars(0.001, true), "any integrity left shows one bar");
        assertEquals(1, ModuleDisplay.bars(0.2, true));
        assertEquals(2, ModuleDisplay.bars(0.21, true));
        assertEquals(4, ModuleDisplay.bars(0.8, true));
        assertEquals(5, ModuleDisplay.bars(0.81, true));
        assertEquals(5, ModuleDisplay.bars(1.0, true));
        assertEquals(5, ModuleDisplay.bars(3.0, true));
        int last = 0;
        for (int i = 0; i <= 1000; i++) {
            int b = ModuleDisplay.bars(i / 1000.0, true);
            assertTrue(b >= last && b <= ModuleDisplay.MAX_BARS, "monotonic and bounded");
            last = b;
        }
    }

    @Test
    void lampForEveryState() {
        assertEquals(ModuleDisplay.OFF, ModuleDisplay.lamp(CoreState.ONLINE, false), "unlinked modules stay dark");
        assertEquals(ModuleDisplay.OFF, ModuleDisplay.lamp(null, true));
        assertEquals(ModuleDisplay.OFF, ModuleDisplay.lamp(CoreState.OFFLINE, true));
        assertEquals(ModuleDisplay.STANDBY, ModuleDisplay.lamp(CoreState.STANDBY, true));
        assertEquals(ModuleDisplay.ACTIVE, ModuleDisplay.lamp(CoreState.ONLINE, true));
        assertEquals(ModuleDisplay.STRAINED, ModuleDisplay.lamp(CoreState.STRAINED, true));
        assertEquals(ModuleDisplay.CRITICAL, ModuleDisplay.lamp(CoreState.CRITICAL, true));
        assertEquals(ModuleDisplay.CRITICAL, ModuleDisplay.lamp(CoreState.COLD_START, true), "cold start leaks hits");
        assertEquals(ModuleDisplay.LOCKOUT, ModuleDisplay.lamp(CoreState.LOCKOUT, true));
    }

    @Test
    void lampNamesMatchTheEnumAndTheBlockstates() throws Exception {
        String src = Files.readString(Path.of("src/main/java/com/en001/bulwark/content/module/LampStatus.java"), StandardCharsets.UTF_8);
        assertTrue(src.contains("OFF, STANDBY, ACTIVE, STRAINED, CRITICAL, LOCKOUT;"));
        assertEquals(6, ModuleDisplay.LAMP.length);
        String bs = Files.readString(Path.of("src/main/resources/assets/create_bulwark/blockstates/signal_interface.json"), StandardCharsets.UTF_8);
        for (String s : ModuleDisplay.LAMP) {
            assertTrue(bs.contains("\"status\": \"" + s + "\""), "blockstate has lamp " + s);
            assertTrue(Files.exists(Path.of("src/main/resources/assets/create_bulwark/models/block/status_lamp_" + s + ".json")));
        }
        String matrix = Files.readString(Path.of("src/main/resources/assets/create_bulwark/blockstates/integrity_matrix.json"), StandardCharsets.UTF_8);
        for (int k = 0; k <= ModuleDisplay.MAX_BARS; k++) {
            assertTrue(matrix.contains("\"bars\": \"" + k + "\""));
        }
        String coil = Files.readString(Path.of("src/main/resources/assets/create_bulwark/blockstates/regenerator_coil.json"), StandardCharsets.UTF_8);
        for (HeatBand b : HeatBand.values()) {
            assertTrue(coil.contains("\"heat\": \"" + b.ordinal() + "\""));
        }
    }

    @Test
    void dynamoLampShowsItsOwnJob() {
        assertEquals(ModuleDisplay.OFF, ModuleDisplay.dynamoLamp(false, true, false, false, true, 0));
        assertEquals(ModuleDisplay.CRITICAL, ModuleDisplay.dynamoLamp(true, true, false, false, true, 0));
        assertEquals(ModuleDisplay.STANDBY, ModuleDisplay.dynamoLamp(true, false, false, false, false, 0));
        assertEquals(ModuleDisplay.STANDBY, ModuleDisplay.dynamoLamp(true, true, true, false, false, 0));
        assertEquals(ModuleDisplay.STRAINED, ModuleDisplay.dynamoLamp(true, true, false, true, false, 0));
        assertEquals(ModuleDisplay.STRAINED, ModuleDisplay.dynamoLamp(true, true, false, false, false, 1));
        assertEquals(ModuleDisplay.ACTIVE, ModuleDisplay.dynamoLamp(true, true, false, false, false, 0));
    }

    @Test
    void portShowsFlowAgainstItsSetRate() {
        assertEquals(ModuleDisplay.OFF, ModuleDisplay.portLamp(false, 100, 1000));
        assertEquals(ModuleDisplay.STANDBY, ModuleDisplay.portLamp(true, 0, 1000));
        assertEquals(ModuleDisplay.STANDBY, ModuleDisplay.portLamp(true, 0, 0));
        assertEquals(ModuleDisplay.ACTIVE, ModuleDisplay.portLamp(true, 10000, 1000));
        assertEquals(ModuleDisplay.STRAINED, ModuleDisplay.portLamp(true, 20000, 1000));
        assertEquals(ModuleDisplay.ACTIVE, ModuleDisplay.portLamp(true, 1_900_000_000L, 100_000_000L));
        assertEquals(0, ModuleDisplay.portTerminals(0, 1000));
        assertEquals(1, ModuleDisplay.portTerminals(1, 1000));
        assertEquals(2, ModuleDisplay.portTerminals(10000, 1000));
        assertEquals(3, ModuleDisplay.portTerminals(20000, 1000));
        assertEquals(3, ModuleDisplay.portTerminals(90000, 1000));
    }

    @Test
    void coilLampsFollowTheFieldAndTheStore() {
        assertEquals(ModuleDisplay.OFF, ModuleDisplay.overchargeLamp(CoreState.ONLINE, false, true, 0));
        assertEquals(ModuleDisplay.LOCKOUT, ModuleDisplay.overchargeLamp(CoreState.LOCKOUT, true, true, 0));
        assertEquals(ModuleDisplay.STANDBY, ModuleDisplay.overchargeLamp(CoreState.CRITICAL, true, false, 0));
        assertEquals(ModuleDisplay.ACTIVE, ModuleDisplay.overchargeLamp(CoreState.ONLINE, true, true, 0));
        assertEquals(ModuleDisplay.STRAINED, ModuleDisplay.overchargeLamp(CoreState.ONLINE, true, true, 2));
        assertEquals(ModuleDisplay.OFF, ModuleDisplay.collectorLamp(false, true, 1e9, 30000));
        assertEquals(ModuleDisplay.STANDBY, ModuleDisplay.collectorLamp(true, false, 30000, 30000));
        assertEquals(ModuleDisplay.STRAINED, ModuleDisplay.collectorLamp(true, false, 29999, 30000));
        assertEquals(ModuleDisplay.ACTIVE, ModuleDisplay.collectorLamp(true, true, 0, 30000));
    }
}
