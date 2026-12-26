package com.en001.bulwark.core;

public final class ModuleDisplay {
    public static final int MAX_BARS = 5;
    public static final String[] LAMP = {"off", "standby", "active", "strained", "critical", "lockout"};
    public static final int OFF = 0, STANDBY = 1, ACTIVE = 2, STRAINED = 3, CRITICAL = 4, LOCKOUT = 5;

    private ModuleDisplay() {
    }

    public static int lamp(CoreState state, boolean linked) {
        if (!linked || state == null) {
            return OFF;
        }
        return switch (state) {
            case OFFLINE -> OFF;
            case STANDBY -> STANDBY;
            case ONLINE -> ACTIVE;
            case STRAINED -> STRAINED;
            case CRITICAL, COLD_START -> CRITICAL;
            case LOCKOUT -> LOCKOUT;
        };
    }

    public static int dynamoLamp(boolean linked, boolean turning, boolean isolated, boolean tooSlow, boolean overstressed, int damage) {
        if (!linked) {
            return OFF;
        }
        if (overstressed) {
            return CRITICAL;
        }
        if (!turning || isolated) {
            return STANDBY;
        }
        return tooSlow || damage > 0 ? STRAINED : ACTIVE;
    }

    public static int portLamp(boolean linked, long fePerSecond, long ratePerTick) {
        if (!linked) {
            return OFF;
        }
        if (fePerSecond <= 0 || ratePerTick <= 0) {
            return STANDBY;
        }
        return fePerSecond >= ratePerTick * 20 * 0.98 ? STRAINED : ACTIVE;
    }

    public static int portTerminals(long fePerSecond, long ratePerTick) {
        if (fePerSecond <= 0 || ratePerTick <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.min(3, Math.ceil(3.0 * fePerSecond / (ratePerTick * 20.0) - 0.05)));
    }

    public static int overchargeLamp(CoreState state, boolean linked, boolean overcharged, int damage) {
        int field = lamp(state, linked);
        if (field == OFF || field == STANDBY || field == LOCKOUT) {
            return field;
        }
        return !overcharged ? STANDBY : damage > 0 ? STRAINED : ACTIVE;
    }

    public static int collectorLamp(boolean linked, boolean struck, double freePulse, double boltPulse) {
        if (!linked) {
            return OFF;
        }
        return struck ? ACTIVE : freePulse < boltPulse ? STRAINED : STANDBY;
    }

    public static int bars(double fraction, boolean hasPool) {
        if (!hasPool || !(fraction > 0)) {
            return 0;
        }
        int b = (int) Math.ceil(Math.min(1.0, fraction) * MAX_BARS - 1.0e-9);
        return Math.max(1, Math.min(MAX_BARS, b));
    }

    public static int heat(HeatBand band) {
        return band == null ? 0 : band.ordinal();
    }

    public static int heat(double temperature, double warm, double hot, double overheat, double meltdown) {
        return heat(HeatBand.of(temperature, warm, hot, overheat, meltdown));
    }
}
