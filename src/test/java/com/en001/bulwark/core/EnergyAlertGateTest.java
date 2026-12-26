package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import static com.en001.bulwark.core.EnergyAlertGate.Alert.BROWNOUT;
import static com.en001.bulwark.core.EnergyAlertGate.Alert.LOW;
import static com.en001.bulwark.core.EnergyAlertGate.Alert.NONE;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EnergyAlertGateTest {
    @Test
    void aFieldThatIsFillingRaisesNoAlarm() {
        EnergyAlertGate g = new EnergyAlertGate();
        for (int t = 0; t <= 400; t += 10) {
            assertEquals(NONE, g.step(t, true, true, 100 + t), "tick " + t);
        }
    }

    @Test
    void aLastingShortageIsAnnouncedOnceThenAsLow() {
        EnergyAlertGate g = new EnergyAlertGate();
        for (int t = 0; t < 60; t += 10) {
            assertEquals(NONE, g.step(t, true, false, 50));
        }
        assertEquals(BROWNOUT, g.step(60, true, false, 50));
        for (int t = 70; t < 400; t += 10) {
            assertEquals(NONE, g.step(t, true, false, 50), "the same brownout is not repeated");
        }
        for (int t = 400; t < 460; t += 10) {
            assertEquals(NONE, g.step(t, true, true, 40));
        }
        assertEquals(LOW, g.step(460, true, true, 30));
    }

    @Test
    void aShortDipOrARestartStartsTheCountAgain() {
        EnergyAlertGate g = new EnergyAlertGate();
        g.step(0, false, true, 50);
        g.step(50, false, false, 50);
        assertEquals(NONE, g.step(60, false, true, 50));
        assertEquals(NONE, g.step(110, false, true, 50));
        assertEquals(LOW, g.step(120, false, true, 50));
        g.step(130, false, true, 50);
        g.reset();
        assertEquals(NONE, g.step(190, false, true, 50));
    }
}
