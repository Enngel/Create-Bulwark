package com.en001.bulwark.content.module;

final class SignalInput {
    private boolean sampled;
    private boolean powered;
    private boolean pulseMode;
    private boolean latched;

    boolean powered() {
        return powered;
    }

    boolean pulseMode() {
        return pulseMode;
    }

    boolean latched() {
        return latched;
    }

    boolean standby() {
        return pulseMode ? latched : powered;
    }

    boolean observe(boolean high, boolean trigger) {
        boolean edge = trigger && sampled && pulseMode && high && !powered;
        sampled = true;
        powered = high;
        if (edge) {
            toggle();
        }
        return edge;
    }

    void changeMode(boolean high, boolean wasEnabled) {
        observe(high, false);
        pulseMode = !pulseMode;
        latched = pulseMode && (!wasEnabled || powered);
    }

    void toggle() {
        latched = !latched;
    }

    void load(boolean powered, boolean pulseMode, boolean latched) {
        sampled = false;
        this.powered = powered;
        this.pulseMode = pulseMode;
        this.latched = pulseMode && latched;
    }
}
