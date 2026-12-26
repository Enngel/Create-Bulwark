package com.en001.bulwark.content.sensor;

import java.util.Arrays;

final class ImpactPulse {
    static final int FACES = 6;
    private final int[] shown = new int[FACES];
    private final int[] peak = new int[FACES];
    private final long[] until = new long[FACES];

    boolean hit(int face, int strength, int hold, long now) {
        boolean changed = false;
        for (int i = 0; i < FACES; i++) {
            if (face >= 0 && face != i) {
                continue;
            }
            until[i] = now + hold;
            peak[i] = Math.max(peak[i], strength);
            if (strength > shown[i]) {
                shown[i] = strength;
                changed = true;
            }
        }
        return changed;
    }

    boolean window(boolean keepPeak, long now) {
        boolean changed = false;
        for (int i = 0; i < FACES; i++) {
            int next = now >= until[i] ? 0 : keepPeak || peak[i] == 0 ? shown[i] : peak[i];
            peak[i] = 0;
            changed |= next != shown[i];
            shown[i] = next;
        }
        return changed;
    }

    int next(int window, long now) {
        long left = 0;
        for (int i = 0; i < FACES; i++) {
            if (shown[i] > 0) {
                long wait = Math.max(1, Math.min(window, until[i] - now));
                left = left == 0 ? wait : Math.min(left, wait);
            }
        }
        return (int) left;
    }

    int face(int i) {
        return shown[i];
    }

    int max() {
        return Arrays.stream(shown).max().orElse(0);
    }

    void clear() {
        Arrays.fill(shown, 0);
        Arrays.fill(peak, 0);
        Arrays.fill(until, 0);
    }

    int[] save() {
        return shown.clone();
    }

    void load(int[] faces, long now) {
        clear();
        for (int i = 0; i < Math.min(FACES, faces.length); i++) {
            shown[i] = Math.max(0, Math.min(15, faces[i]));
            until[i] = now;
        }
    }

    static int strength(double damage, double maxIntegrity) {
        return (int) Math.max(1, Math.min(15, Math.ceil(15.0 * damage / Math.max(1.0, maxIntegrity * 0.1))));
    }
}
