package com.en001.bulwark.content.service;

public final class MeterRules {
    public static final int MINUTE = 1200;
    public static final int HOUR = 60 * MINUTE;
    public static final int MINUTES = 60, HOURS = 24;
    public static final int DEFAULT_PRICE = 30;
    public static final int WARNING = MINUTE;

    private MeterRules() {
    }

    public static long bought(int price) {
        int p = Math.max(1, Math.min(MINUTES + HOURS, price));
        return p <= MINUTES ? (long) p * MINUTE : (long) (p - MINUTES) * HOUR;
    }

    public static boolean fits(long left, long bought, long most) {
        return left <= 0 || bought <= most - left;
    }

    public static boolean counts(long left, boolean linked, boolean protecting) {
        return left > 0 && (!linked || protecting);
    }

    public static int comparator(long left, long full) {
        return left <= 0 ? 0 : 1 + (int) Math.floor(14.0 * Math.min(1.0, (double) left / Math.max(left, full)));
    }

    public static float hand(long left, long full) {
        return left <= 0 ? 0 : (float) Math.min(1.0, (double) left / Math.max(1, Math.max(left, full)));
    }

    public static String clock(long ticks) {
        long s = (Math.max(0, ticks) + 19) / 20;
        String tail = String.format(java.util.Locale.ROOT, "%02d", s % 60);
        return s < 3600 ? s / 60 + ":" + tail : s / 3600 + ":" + String.format(java.util.Locale.ROOT, "%02d", s / 60 % 60) + ":" + tail;
    }
}
