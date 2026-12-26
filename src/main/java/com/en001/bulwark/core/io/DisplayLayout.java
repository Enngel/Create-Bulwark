package com.en001.bulwark.core.io;

import java.util.ArrayList;
import java.util.List;

public final class DisplayLayout {
    private DisplayLayout() {
    }

    public static List<int[]> rows(int items, int maxRows) {
        List<int[]> out = new ArrayList<>();
        if (items <= 0) {
            return out;
        }
        int rows = Math.max(1, Math.min(items, maxRows));
        int base = items / rows, extra = items % rows, next = 0;
        for (int r = 0; r < rows; r++) {
            int n = base + (r < extra ? 1 : 0);
            int[] row = new int[n];
            for (int i = 0; i < n; i++) {
                row[i] = next++;
            }
            out.add(row);
        }
        return out;
    }

    public static int percent(double fill) {
        if (!Double.isFinite(fill)) {
            return 0;
        }
        return (int) Math.max(0, Math.min(100, Math.round(fill * 100.0)));
    }

    public static String speed(double v) {
        String s = String.format(java.util.Locale.ROOT, "%.2f", v);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }
}
