package com.en001.bulwark.core;

public final class EnergyAlertGate {
    public enum Alert { NONE, BROWNOUT, LOW }

    public static final int SETTLE_TICKS = 60;
    private long since = -1;
    private boolean announcedBrownout;
    private double lastStore = Double.NaN;

    public Alert step(long now, boolean governing, boolean low, double store) {
        boolean filling = !Double.isNaN(lastStore) && store > lastStore + 1.0e-6;
        lastStore = store;
        if (!governing) {
            announcedBrownout = false;
        }
        if (!(governing && !announcedBrownout) && !low || filling) {
            since = -1;
            return Alert.NONE;
        }
        if (since < 0 || now < since) {
            since = now;
        }
        if (now - since < SETTLE_TICKS) {
            return Alert.NONE;
        }
        since = -1;
        if (governing && !announcedBrownout) {
            announcedBrownout = true;
            return Alert.BROWNOUT;
        }
        return Alert.LOW;
    }

    public void reset() {
        since = -1;
        announcedBrownout = false;
        lastStore = Double.NaN;
    }
}
