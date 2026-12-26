package com.en001.bulwark.content.module;

public final class ModuleFx {
    public static final float HIT_TICKS = 6f;
    public static final float COLLAPSE_TICKS = 12f;
    public static final float BOOT_STEP = 4f;
    public static final float BOOT_FADE = 10f;
    public static final float CHARGE_PERIOD = 40f;
    public static final float SPENT_PERIOD = 60f;
    public static final float FIZZLE_STEP = 8f;
    public static final float REDUCED_FLASH = 0.35f;

    public static final int WHITE = 0xE8FBFF;
    public static final int CYAN = 0x7FD8F5;
    public static final int CHARGE = 0x47B3D9;
    public static final int RED = 0xFF5A3A;
    public static final int AMBER = 0xFFB347;

    private ModuleFx() {
    }

    public static float flash(float since, float duration) {
        if (since < 0 || since >= duration) {
            return 0f;
        }
        float k = 1f - since / duration;
        return k * k;
    }

    public static float breathe(float time, float period) {
        return 0.5f - 0.5f * (float) Math.cos(2 * Math.PI * (time / period));
    }

    public static float noise(long step, int i) {
        long n = step * 0x9E3779B97F4A7C15L + i * 0xC2B2AE3D27D4EB4FL;
        n ^= n >>> 29;
        n *= 0xBF58476D1CE4E5B9L;
        n ^= n >>> 32;
        return (n & 0xFFFF) / 65535f;
    }

    public record FieldCues(int bars, float hitAt, float collapseAt, float onlineAt, boolean charging, boolean fizzle,
                            boolean outerSpent) {
    }

    public static final class MatrixOverlay {
        public final float[] slot;
        public final int[] rgb;
        public float crystal;
        public int crystalRgb = AMBER;

        public MatrixOverlay(int slots) {
            slot = new float[slots];
            rgb = new int[slots];
        }

        void offer(int i, float v, int colour) {
            if (v > slot[i]) {
                slot[i] = v;
                rgb[i] = colour;
            }
        }

        public boolean any() {
            if (crystal > 0.01f) {
                return true;
            }
            for (float v : slot) {
                if (v > 0.01f) {
                    return true;
                }
            }
            return false;
        }
    }

    public static void matrix(FieldCues c, float now, boolean reducedMotion, boolean reducedFlash, MatrixOverlay out) {
        matrix(c.bars(), c.hitAt(), c.collapseAt(), c.onlineAt(), c.charging(), c.fizzle(), c.outerSpent(), now,
                reducedMotion, reducedFlash, out);
    }

    public static void matrix(int bars, float hitAt, float collapseAt, float onlineAt, boolean charging, boolean fizzle,
                              boolean outerSpent, float now, boolean reducedMotion, boolean reducedFlash, MatrixOverlay out) {
        int n = out.slot.length;
        java.util.Arrays.fill(out.slot, 0f);
        out.crystal = 0f;
        float flashK = reducedFlash ? REDUCED_FLASH : 1f;
        int lit = Math.max(0, Math.min(n, bars));

        float hit = flash(now - hitAt, HIT_TICKS) * 0.85f * flashK;
        for (int i = 0; i < lit; i++) {
            out.offer(i, hit, WHITE);
        }
        float collapse = flash(now - collapseAt, COLLAPSE_TICKS) * 0.9f * flashK;
        for (int i = 0; i < n; i++) {
            out.offer(i, collapse, RED);
        }
        float sinceOnline = now - onlineAt;
        for (int i = 0; i < n; i++) {
            float v = reducedMotion ? flash(sinceOnline, BOOT_FADE) * 0.5f
                    : flash(sinceOnline - i * BOOT_STEP, BOOT_FADE) * 0.8f;
            out.offer(i, v * flashK, CYAN);
        }
        if (charging && lit < n && hit <= 0f && collapse <= 0f) {
            float v = reducedMotion ? 0.3f : 0.12f + 0.28f * breathe(now, CHARGE_PERIOD);
            out.offer(lit, v, CHARGE);
        }
        if (fizzle && !reducedFlash) {
            long step = (long) Math.floor(now / FIZZLE_STEP);
            for (int i = 0; i < Math.min(2, n); i++) {
                float r = noise(step, i);
                out.offer(i, r > 0.55f ? 0.2f + 0.3f * r : 0f, AMBER);
            }
        }
        if (outerSpent) {
            out.crystal = reducedMotion ? 0.4f : 0.2f + 0.4f * breathe(now, SPENT_PERIOD);
            out.crystalRgb = AMBER;
        }
    }
}
