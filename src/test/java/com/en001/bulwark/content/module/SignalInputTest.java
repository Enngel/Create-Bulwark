package com.en001.bulwark.content.module;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignalInputTest {
    @Test
    void legacyInputFollowsTheLevelWithoutPulsing() {
        SignalInput signal = new SignalInput();
        signal.load(true, false, false);
        assertTrue(signal.standby());
        assertFalse(signal.observe(false, true));
        assertFalse(signal.standby());
        assertFalse(signal.observe(true, true));
        assertTrue(signal.standby());
    }

    @Test
    void eachRisingEdgeInPulseModeTogglesOnce() {
        SignalInput signal = new SignalInput();
        signal.changeMode(false, true);
        assertTrue(signal.observe(true, true));
        assertTrue(signal.standby());
        assertFalse(signal.observe(true, true));
        assertFalse(signal.observe(false, true));
        assertTrue(signal.standby());
        assertTrue(signal.observe(true, true));
        assertFalse(signal.standby());
    }

    @Test
    void enteringPulseModeWithoutAGeneratorSignalStartsOffUntilTheFirstPress() {
        SignalInput signal = new SignalInput();
        signal.changeMode(false, false);
        assertTrue(signal.standby());
        assertTrue(signal.observe(true, true));
        assertFalse(signal.standby());
        assertFalse(signal.observe(false, true));
        assertFalse(signal.standby());
    }

    @Test
    void loadingOrChangingModeWhileHighDoesNotReplayThePulse() {
        SignalInput signal = new SignalInput();
        signal.load(false, true, true);
        assertFalse(signal.observe(true, true));
        assertTrue(signal.standby());
        assertFalse(signal.observe(false, true));
        assertTrue(signal.observe(true, true));
        assertFalse(signal.standby());

        signal.changeMode(true, true);
        assertTrue(signal.standby());
        signal.changeMode(true, true);
        assertFalse(signal.observe(true, true));
        assertTrue(signal.standby());
    }
}
