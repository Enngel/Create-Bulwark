package com.en001.bulwark.core;

public final class FeLedger {
    public enum Concept {
        UPKEEP, RECOVERY, STARTUP,
        ANCHORS
    }

    private static final int N = Concept.values().length;

    private long tick = Long.MIN_VALUE;
    private final double[] requested = new double[N];
    private final double[] paid = new double[N];
    private final double[] reserve = new double[N];
    private final double[] lastRequested = new double[N];
    private final double[] lastPaid = new double[N];

    private void roll(long now) {
        if (now == tick) {
            return;
        }
        if (tick != Long.MIN_VALUE) {
            System.arraycopy(requested, 0, lastRequested, 0, N);
            System.arraycopy(paid, 0, lastPaid, 0, N);
            for (int i = 0; i < N; i++) {
                reserve[i] = requested[i];
            }
        }
        java.util.Arrays.fill(requested, 0);
        java.util.Arrays.fill(paid, 0);
        tick = now;
    }

    public void expect(Concept c, double amount, long now) {
        roll(now);
        reserve[c.ordinal()] = Math.max(0, finite(amount));
    }

    public double available(Concept c, double store, long now) {
        roll(now);
        double held = 0;
        for (int i = 0; i < c.ordinal(); i++) {
            held += Math.max(0, reserve[i] - paid[i]);
        }
        return Math.max(0, finite(store) - held);
    }

    public double take(Concept c, double amount, double store, long now) {
        roll(now);
        double want = Math.max(0, finite(amount));
        double got = Math.min(want, available(c, store, now));
        requested[c.ordinal()] += want;
        paid[c.ordinal()] += got;
        return got;
    }

    public double takeOverReserve(Concept c, double amount, double store, long now) {
        roll(now);
        double want = Math.max(0, finite(amount));
        double got = Math.min(want, Math.max(0, finite(store)));
        requested[c.ordinal()] += want;
        paid[c.ordinal()] += got;
        return got;
    }

    public void refund(Concept c, double amount, long now) {
        roll(now);
        double a = Math.max(0, finite(amount));
        paid[c.ordinal()] = Math.max(0, paid[c.ordinal()] - a);
        requested[c.ordinal()] = Math.max(0, requested[c.ordinal()] - a);
    }

    public double requested(Concept c) {
        return lastRequested[c.ordinal()];
    }

    public double paid(Concept c) {
        return lastPaid[c.ordinal()];
    }

    public double requestedNow(Concept c) {
        return requested[c.ordinal()];
    }

    public double paidNow(Concept c) {
        return paid[c.ordinal()];
    }

    private static double finite(double v) {
        return Double.isFinite(v) ? v : 0;
    }
}
