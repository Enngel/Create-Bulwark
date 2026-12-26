package com.en001.bulwark.core;

public final class AnalyzerHistory {
    public static final int INTEGRITY = 0, PULSE = 1, FE = 2, TEMPERATURE = 3, SERIES = 4;
    public static final int LENGTH = 60;
    private final float[][] data = new float[SERIES][LENGTH];
    private int head;
    private int count;

    public void push(float integrity, float pulse, float fe, float temperature) {
        data[INTEGRITY][head] = clamp01(integrity);
        data[PULSE][head] = clamp01(pulse);
        data[FE][head] = clamp01(fe);
        data[TEMPERATURE][head] = Float.isFinite(temperature) ? temperature : 0f;
        head = (head + 1) % LENGTH;
        count = Math.min(LENGTH, count + 1);
    }

    public int size() {
        return count;
    }

    public float[] series(int s) {
        float[] out = new float[count];
        int start = (head - count + LENGTH) % LENGTH;
        for (int i = 0; i < count; i++) {
            out[i] = data[s][(start + i) % LENGTH];
        }
        return out;
    }

    public void clear() {
        head = 0;
        count = 0;
    }

    private static float clamp01(float v) {
        return Float.isFinite(v) ? Math.max(0f, Math.min(1f, v)) : 0f;
    }
}
