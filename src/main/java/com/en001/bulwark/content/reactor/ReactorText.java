package com.en001.bulwark.content.reactor;

import java.util.Locale;

public final class ReactorText {
    private ReactorText() {
    }

    public static String fe(long v) {
        long a = Math.abs(v);
        if (a < 10_000) {
            return Long.toString(v);
        }
        String[] unit = {"k", "M", "G", "T"};
        double x = v / 1000.0;
        int i = 0;
        while (Math.abs(x) >= 999.95 && i < unit.length - 1) {
            x /= 1000.0;
            i++;
        }
        return trim(x) + unit[i];
    }

    public static String trim(double v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    public static String time(long seconds) {
        if (seconds < 120) {
            return seconds + " s";
        }
        long min = seconds / 60;
        return min < 120 ? min + " min" : min / 60 + " h " + min % 60 + " min";
    }

    public static int percent(double share) {
        return (int) Math.round(100.0 * share);
    }
}
