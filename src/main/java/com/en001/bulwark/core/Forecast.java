package com.en001.bulwark.core;

public final class Forecast {
    static final int WINDOW = 20, MIN_SECONDS = 5, MIN_HITS = 3, QUIET = 10;
    static final int HEAT_STEP = 10;
    public static final double LONGEST = 1800;
    public static final double UNKNOWN = -1;

    private final double[] change = new double[WINDOW];
    private int seconds, quiet = QUIET + 1;
    private double last = Double.NaN;
    private final double[] heat = new double[2 * HEAT_STEP + 1];
    private int heats;

    public void push(double integrity, double max, double temperature) {
        if (!Double.isFinite(integrity) || !Double.isFinite(temperature)) {
            return;
        }
        double lost = last - integrity;
        if (Double.isNaN(last) || -lost > 0.2 * max) {
            seconds = 0;
            quiet = QUIET + 1;
        } else {
            quiet = lost > 1.0e-6 ? 0 : quiet + 1;
            if (quiet > QUIET) {
                seconds = 0;
            } else {
                change[seconds++ % WINDOW] = lost;
            }
        }
        last = integrity;
        System.arraycopy(heat, 1, heat, 0, heat.length - 1);
        heat[heat.length - 1] = temperature;
        heats = Math.min(heat.length, heats + 1);
    }

    public double fall() {
        int n = Math.min(seconds, WINDOW), hits = 0;
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += change[i];
            hits += change[i] > 1.0e-6 ? 1 : 0;
        }
        return n < MIN_SECONDS || hits < MIN_HITS || !(sum > 0) ? UNKNOWN : inSight(last / (sum / n));
    }

    public double overheat(double limit) {
        double t2 = heat[2 * HEAT_STEP];
        if (heats > 0 && t2 >= limit) {
            return 0;
        }
        if (heats < heat.length) {
            return UNKNOWN;
        }
        double before = heat[HEAT_STEP] - heat[0], now = t2 - heat[HEAT_STEP];
        if (now < 0.1) {
            return UNKNOWN;
        }
        double ratio = now / before;
        if (!(before > 0) || ratio >= 0.999) {
            return inSight((limit - t2) / now * HEAT_STEP);
        }
        double rest = now * ratio / (1 - ratio);
        return rest <= limit - t2 ? UNKNOWN : inSight(Math.log(1 - (limit - t2) / rest) / Math.log(ratio) * HEAT_STEP);
    }

    public void clear() {
        seconds = heats = 0;
        quiet = QUIET + 1;
        last = Double.NaN;
    }

    private static double inSight(double s) {
        return s <= LONGEST ? Math.max(0, s) : UNKNOWN;
    }
}
