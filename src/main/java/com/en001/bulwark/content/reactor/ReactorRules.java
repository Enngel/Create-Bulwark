package com.en001.bulwark.content.reactor;

public final class ReactorRules {
    public static final int MAX_STAGES = 3;
    public static final int BUFFER_TICKS = 200;

    public static final double AMBIENT = 20.0, IGNITION = 250.0, DROPOUT = 200.0, HOT = 850.0, TRIP = 1000.0, RESTART = 350.0;
    public static final double FLUSH_BELOW = 150.0;
    public static final double FINS_FROM = 400.0, FINS_FULL = 600.0, VALVE_FROM = 500.0, VALVE_FULL = 700.0;
    public static final double HOT_CUT = 0.4;
    public static final double FOULED_OUTPUT = 0.5, FOULED_COOLING = 0.3;
    public static final double HU_PER_MB = 0.5;
    public static final double MB_PER_RPM = 0.25;
    public static final double FLUSH_MB = 8.0, FLUSH_PER_SECOND = 0.02;
    public static final double VENT_PER_SECOND = 25.0;
    public static final int LOCKOUT_TRIPS = 3;
    public static final int HEALTHY_TICKS = 12_000;
    public static final int TRIP_TICKS = 200;
    public static final int STANDBY_AFTER = 100;
    public static final double STANDBY_UNTIL = 0.4, BUFFER_TARGET = 0.7;
    public static final double BURNER_WARM = 4.0, BURNER_SEETHING = 8.0;

    private static final double[] POWER = {0, 1.0, 2.5, 5.0}, HEAT = {0, 1.0, 2.0, 3.2}, SHELL = {0, 3.0, 4.0, 5.0},
            MASS = {0, 60.0, 100.0, 140.0};

    static double outputScale = 1.0, fuelScale = 1.0, heatScale = 1.0;

    private ReactorRules() {
    }

    static void tune(double output, double fuel, double heat) {
        outputScale = output;
        fuelScale = fuel;
        heatScale = heat;
    }

    private static double at(double[] table, int stages) {
        return table[Math.max(1, Math.min(MAX_STAGES, stages))];
    }

    public static double stagePower(int stages) {
        return at(POWER, stages);
    }

    public static double stageHeat(int stages) {
        return at(HEAT, stages);
    }

    public static double shellCooling(int stages) {
        return at(SHELL, stages);
    }

    public static double mass(int stages) {
        return at(MASS, stages);
    }

    public static double clamp(double v, double lo, double hi) {
        return v >= lo ? Math.min(v, hi) : lo;
    }

    public static double ramp(double v, double from, double to) {
        return clamp((v - from) / (to - from), 0.0, 1.0);
    }

    public static double valve(double temperature) {
        return ramp(temperature, VALVE_FROM, VALVE_FULL);
    }

    public static double dryCooling(int stages, double fins, double temperature, double fouling) {
        double x = (temperature - AMBIENT) / 800.0;
        return (shellCooling(stages) + Math.max(0.0, fins) * ramp(temperature, FINS_FROM, FINS_FULL)) * x
                * (1.0 - FOULED_COOLING * clamp(fouling, 0.0, 1.0));
    }

    public static double levelCap(double temperature, double fouling) {
        return (1.0 - HOT_CUT * ramp(temperature, HOT, TRIP)) * (1.0 - FOULED_OUTPUT * clamp(fouling, 0.0, 1.0));
    }

    public static long[] split(long available, long[] requests, int[] priorities) {
        long[] out = new long[requests.length];
        long left = Math.max(0L, available);
        for (int p = 0; p <= 9 && left > 0; p++) {
            long wanted = 0;
            for (int i = 0; i < requests.length; i++) {
                wanted += priorities[i] == p ? Math.max(0L, requests[i]) : 0;
            }
            for (int i = 0; i < requests.length && left > 0; i++) {
                if (priorities[i] == p && requests[i] > 0) {
                    long fair = wanted <= left ? requests[i] : (long) ((double) left * requests[i] / wanted);
                    wanted -= requests[i];
                    out[i] = Math.min(Math.min(requests[i], left), Math.max(fair, left - wanted));
                    left -= out[i];
                }
            }
        }
        return out;
    }

    public static int comparator(double share) {
        return share > 0 ? (int) Math.max(1, Math.min(15, Math.floor(share * 15.0 + 1.0e-6))) : 0;
    }
}
