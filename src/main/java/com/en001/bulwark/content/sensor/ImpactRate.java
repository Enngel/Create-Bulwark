package com.en001.bulwark.content.sensor;

final class ImpactRate {
    private static final int STEPS = 6, STEP_TICKS = 200;
    private final int[] count = new int[STEPS];
    private long step = Long.MIN_VALUE;
    private long broke = Long.MIN_VALUE;

    boolean counts(boolean breaksOrFalls, long now) {
        boolean again = breaksOrFalls && broke == now;
        if (breaksOrFalls) {
            broke = now;
        }
        return !again;
    }

    void add(long now) {
        roll(now);
        count[(int) Math.floorMod(step, (long) STEPS)]++;
    }

    int perMinute(long now) {
        roll(now);
        int sum = 0;
        for (int c : count) {
            sum += c;
        }
        return sum;
    }

    private void roll(long now) {
        long next = Math.floorDiv(now, STEP_TICKS);
        if (step == Long.MIN_VALUE || next < step || next - step >= STEPS) {
            java.util.Arrays.fill(count, 0);
        } else {
            for (long s = step + 1; s <= next; s++) {
                count[(int) Math.floorMod(s, (long) STEPS)] = 0;
            }
        }
        step = next;
    }
}
