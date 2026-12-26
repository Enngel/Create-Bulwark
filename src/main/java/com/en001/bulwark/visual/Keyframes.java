package com.en001.bulwark.visual;

import java.util.List;

public final class Keyframes {
    private final float[] ticks;
    private final float[] values;
    private final String[] easings;

    public Keyframes(float[] ticks, float[] values, String[] easings) {
        this.ticks = ticks;
        this.values = values;
        this.easings = easings;
    }

    public static Keyframes of(List<float[]> tv, List<String> easings) {
        int n = tv.size();
        float[] t = new float[n];
        float[] v = new float[n];
        String[] e = new String[n];
        for (int i = 0; i < n; i++) {
            t[i] = tv.get(i)[0];
            v[i] = tv.get(i)[1];
            e[i] = easings.get(i);
        }
        return new Keyframes(t, v, e);
    }

    public float duration() {
        return ticks.length == 0 ? 0 : ticks[ticks.length - 1];
    }

    public double sample(double tick) {
        int n = ticks.length;
        if (n == 0) {
            return 0;
        }
        if (tick <= ticks[0]) {
            return values[0];
        }
        if (tick >= ticks[n - 1]) {
            return values[n - 1];
        }
        for (int i = 1; i < n; i++) {
            if (tick <= ticks[i]) {
                double span = ticks[i] - ticks[i - 1];
                double t = span <= 0 ? 1 : (tick - ticks[i - 1]) / span;
                double e = Easing.apply(easings[i], t);
                return values[i - 1] + (values[i] - values[i - 1]) * e;
            }
        }
        return values[n - 1];
    }
}
