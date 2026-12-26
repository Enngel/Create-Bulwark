package com.en001.bulwark.content.module;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MachineMotionShutterTest {
    @Test
    void shuttersCloseWithoutAField() {
        for (int band = 0; band < 5; band++) {
            assertEquals(MachineMotion.SHUTTER_CLOSED, MachineMotion.shutterAngle(false, band));
        }
    }

    @Test
    void shuttersOpenFurtherWithTheHeatBandAndClamp() {
        float prev = MachineMotion.SHUTTER_CLOSED;
        for (int band = 0; band < 5; band++) {
            float a = MachineMotion.shutterAngle(true, band);
            assertTrue(a > prev, "band " + band);
            prev = a;
        }
        assertTrue(prev <= 67.5f, "beyond this the shutter edge leaves the block");
        assertEquals(MachineMotion.shutterAngle(true, 0), MachineMotion.shutterAngle(true, -3));
        assertEquals(MachineMotion.shutterAngle(true, 4), MachineMotion.shutterAngle(true, 9));
    }

    @Test
    void openShutterStaysInsideTheBlockAndClearOfTheCoil() {
        double a = Math.toRadians(MachineMotion.shutterAngle(true, 4));
        double reach = Math.sin(a) * 1.0 + Math.cos(a) * 0.4;
        assertTrue(MachineMotion.SHUTTER_HINGE - reach >= 0, "outer edge inside the block face");
        assertTrue(MachineMotion.SHUTTER_HINGE + reach <= 3, "inner edge clear of the coil");
    }

    @Test
    void shuttersEaseWithTheFlywheelInertia() {
        float offset = 0f;
        float target = MachineMotion.shutterAngle(true, 3) - MachineMotion.SHUTTER_CLOSED;
        for (int t = 0; t < 400; t++) {
            offset = MachineMotion.spin(offset, target, 1f);
        }
        assertEquals(target, offset, 0.01f);
    }

    @Test
    void coilGlowsOnlyWhileTheFieldRunsHotter() {
        assertEquals(0f, MachineMotion.coilGlow(false, 4));
        assertEquals(0f, MachineMotion.coilGlow(true, 0));
        float prev = 0f;
        for (int band = 1; band < 5; band++) {
            float g = MachineMotion.coilGlow(true, band);
            assertTrue(g > prev && g <= 1f, "band " + band);
            prev = g;
        }
    }

    @Test
    void needleSpansTheScaleAndMatchesBetweenModulators() {
        assertEquals(0f, MachineMotion.needleFraction(-1, -1));
        assertEquals(1f, MachineMotion.needleFraction(15, 15), 1e-6);
        assertEquals(MachineMotion.needleFraction(3, 7), MachineMotion.needleFraction(3, 7));
        assertTrue(MachineMotion.needleFraction(4, 0) > MachineMotion.needleFraction(3, 15));
    }
}
