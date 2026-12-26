package com.en001.bulwark.client.sound;

final class FieldMood {
    static final int RISE_LASTS = 60;
    static final int FALL_LASTS = 100;
    static final int ALARM_LASTS = 400;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private float before = Float.NaN;
    private boolean critical;
    private long rose = NEVER, fell = NEVER, since = NEVER;

    void step(float integrity, float maximum, boolean isCritical, long now) {
        float least = Math.max(1.0e-3f, maximum * 0.0005f);
        if (!Float.isNaN(before)) {
            if (integrity > before + least) {
                rose = now;
            } else if (integrity < before - least) {
                fell = now;
            }
        }
        if (Float.isNaN(before) || Math.abs(integrity - before) > least) {
            before = integrity;
        }
        if (isCritical && !critical) {
            since = now;
        }
        critical = isCritical;
    }

    boolean climbing(long now) {
        return now - rose <= RISE_LASTS && now - fell > FALL_LASTS;
    }

    boolean alarming(long now) {
        return !climbing(now) && now - Math.max(fell, since) <= ALARM_LASTS;
    }
}
