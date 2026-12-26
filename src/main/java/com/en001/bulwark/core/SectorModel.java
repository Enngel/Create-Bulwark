package com.en001.bulwark.core;

public final class SectorModel {
    public static final int COUNT = 6;
    public static final int FORE = 0, AFT = 1, PORT = 2, STARBOARD = 3, DORSAL = 4, VENTRAL = 5;
    public static final String[] IDS = {"fore", "aft", "port", "starboard", "dorsal", "ventral"};
    private static final int[][] NEIGHBOURS = {
            {PORT, STARBOARD, DORSAL, VENTRAL}, {PORT, STARBOARD, DORSAL, VENTRAL},
            {FORE, AFT, DORSAL, VENTRAL}, {FORE, AFT, DORSAL, VENTRAL},
            {FORE, AFT, PORT, STARBOARD}, {FORE, AFT, PORT, STARBOARD}};

    private final double[] pool = new double[COUNT];
    private final boolean[] down = new boolean[COUNT];
    private double max;
    private final double[] weight = {1.0 / COUNT, 1.0 / COUNT, 1.0 / COUNT, 1.0 / COUNT, 1.0 / COUNT, 1.0 / COUNT};
    private int boostSector = -1;
    private int boostTicks;
    public static final double BOOST = 0.5;
    public static final double MIN_WEIGHT = 0.05;

    public record Hit(int sector, boolean wasDown, boolean fell, double absorbed, double spilled, double lost) {
        public boolean leaks() {
            return wasDown || fell;
        }
    }

    public static int[] neighbours(int sector) {
        return NEIGHBOURS[sector];
    }

    public static int classify(double dx, double dy, double dz, int foreX, int foreZ) {
        if (Math.abs(foreX) + Math.abs(foreZ) != 1) {
            foreX = 0;
            foreZ = -1;
        }
        double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
        if (ay > ax && ay > az) {
            return dy > 0 ? DORSAL : VENTRAL;
        }
        int hx = ax >= az ? (dx >= 0 ? 1 : -1) : 0;
        int hz = ax >= az ? 0 : (dz >= 0 ? 1 : -1);
        if (hx == foreX && hz == foreZ) {
            return FORE;
        }
        if (hx == -foreX && hz == -foreZ) {
            return AFT;
        }
        return hx == -foreZ && hz == foreX ? STARBOARD : PORT;
    }

    public static int classifyWorld(double[] d, double[] ex, double[] ey, double[] ez, int foreX, int foreZ) {
        double lx = d[0] * ex[0] + d[1] * ex[1] + d[2] * ex[2];
        double ly = d[0] * ey[0] + d[1] * ey[1] + d[2] * ey[2];
        double lz = d[0] * ez[0] + d[1] * ez[1] + d[2] * ez[2];
        return classify(lx, ly, lz, foreX, foreZ);
    }

    public double max() {
        return max;
    }

    public double capacity() {
        return max / COUNT;
    }

    public double capacity(int s) {
        return max * weight[s] * (s == boostSector && boostTicks > 0 ? 1.0 + BOOST : 1.0);
    }

    public double weight(int s) {
        return weight[s];
    }

    public int[] weightPercents() {
        int[] p = new int[COUNT];
        for (int i = 0; i < COUNT; i++) {
            p[i] = (int) Math.round(weight[i] * 100);
        }
        return p;
    }

    public boolean setWeights(double[] w) {
        double[] next = normalized(w);
        boolean changed = false;
        for (int i = 0; i < COUNT; i++) {
            if (Math.abs(next[i] - weight[i]) > 1.0e-9) {
                changed = true;
                break;
            }
        }
        if (!changed) {
            return false;
        }
        double[] f = new double[COUNT];
        for (int i = 0; i < COUNT; i++) {
            f[i] = fill(i);
        }
        System.arraycopy(next, 0, weight, 0, COUNT);
        for (int i = 0; i < COUNT; i++) {
            pool[i] = Math.max(0, Math.min(1, f[i])) * capacity(i);
        }
        return true;
    }

    public static double[] normalized(double[] w) {
        double[] out = new double[COUNT];
        double sum = 0;
        for (int i = 0; i < COUNT; i++) {
            double v = w != null && i < w.length && Double.isFinite(w[i]) ? Math.max(0, w[i]) : 0;
            out[i] = v;
            sum += v;
        }
        if (sum <= 0) {
            java.util.Arrays.fill(out, 1.0 / COUNT);
            return out;
        }
        for (int i = 0; i < COUNT; i++) {
            out[i] /= sum;
        }
        for (int pass = 0; pass < COUNT; pass++) {
            double lift = 0, free = 0;
            for (int i = 0; i < COUNT; i++) {
                if (out[i] < MIN_WEIGHT) {
                    lift += MIN_WEIGHT - out[i];
                    out[i] = MIN_WEIGHT;
                } else if (out[i] > MIN_WEIGHT) {
                    free += out[i] - MIN_WEIGHT;
                }
            }
            if (lift <= 1.0e-12 || free <= 0) {
                break;
            }
            for (int i = 0; i < COUNT; i++) {
                if (out[i] > MIN_WEIGHT) {
                    out[i] -= lift * (out[i] - MIN_WEIGHT) / free;
                }
            }
        }
        return out;
    }

    public boolean boost(int s, int ticks) {
        if (s < 0 || s >= COUNT || down[s] || max <= 0 || ticks <= 0) {
            return false;
        }
        endBoost();
        double want = BOOST * capacity(s);
        double others = 0;
        for (int i = 0; i < COUNT; i++) {
            if (i != s && !down[i]) {
                others += pool[i];
            }
        }
        double take = Math.min(want, others * 0.5);
        if (others > 0) {
            for (int i = 0; i < COUNT; i++) {
                if (i != s && !down[i]) {
                    pool[i] -= take * pool[i] / others;
                }
            }
        }
        boostSector = s;
        boostTicks = ticks;
        pool[s] = Math.min(capacity(s), pool[s] + take);
        return true;
    }

    public boolean tickBoost() {
        if (boostTicks > 0 && --boostTicks == 0) {
            endBoost();
            return true;
        }
        return false;
    }

    public int boosted() {
        return boostTicks > 0 ? boostSector : -1;
    }

    private void endBoost() {
        if (boostSector < 0) {
            return;
        }
        int s = boostSector;
        boostSector = -1;
        boostTicks = 0;
        double c = capacity(s);
        if (pool[s] <= c) {
            return;
        }
        double extra = pool[s] - c;
        pool[s] = c;
        double room = 0;
        for (int i = 0; i < COUNT; i++) {
            if (i != s && !down[i]) {
                room += capacity(i) - pool[i];
            }
        }
        if (room <= 0) {
            return;
        }
        double k = Math.min(1, extra / room);
        for (int i = 0; i < COUNT; i++) {
            if (i != s && !down[i]) {
                pool[i] += (capacity(i) - pool[i]) * k;
            }
        }
    }

    public double pool(int s) {
        return pool[s];
    }

    public boolean down(int s) {
        return down[s];
    }

    public double fill(int s) {
        double c = capacity(s);
        return c <= 0 ? 0 : pool[s] / c;
    }

    public double total() {
        double t = 0;
        for (double p : pool) {
            t += p;
        }
        return t;
    }

    public boolean allDown() {
        for (boolean d : down) {
            if (!d) {
                return false;
            }
        }
        return true;
    }

    public int downMask() {
        int m = 0;
        for (int i = 0; i < COUNT; i++) {
            if (down[i]) {
                m |= 1 << i;
            }
        }
        return m;
    }

    public void reconcile(double integrity, double newMax) {
        newMax = Math.max(0, newMax);
        if (newMax != max) {
            double k = max > 0 ? newMax / max : 0;
            for (int i = 0; i < COUNT; i++) {
                pool[i] = max > 0 ? pool[i] * k : 0;
            }
            max = newMax;
        }
        double target = Math.max(0, Math.min(integrity, max));
        double diff = target - total();
        if (Math.abs(diff) <= 1e-6 * Math.max(1, max)) {
            return;
        }
        if (target <= 0) {
            for (int i = 0; i < COUNT; i++) {
                pool[i] = 0;
                down[i] = false;
            }
            return;
        }
        if (diff > 0) {
            double room = 0;
            for (int i = 0; i < COUNT; i++) {
                room += capacity(i) - pool[i];
            }
            for (int i = 0; i < COUNT; i++) {
                double c = capacity(i);
                pool[i] = room <= 0 ? c : pool[i] + diff * (c - pool[i]) / room;
            }
        } else {
            double have = total();
            for (int i = 0; i < COUNT; i++) {
                pool[i] = have <= 0 ? 0 : pool[i] * target / have;
            }
        }
        for (int i = 0; i < COUNT; i++) {
            pool[i] = Math.max(0, Math.min(capacity(i), pool[i]));
        }
    }

    public void reopenAll() {
        java.util.Arrays.fill(down, false);
    }

    public int standing(int side) {
        int s = Math.clamp(side, 0, COUNT - 1);
        if (!down[s]) {
            return s;
        }
        int best = s;
        for (int i = 0; i < COUNT; i++) {
            if (!down[i] && (down[best] || pool[i] > pool[best])) {
                best = i;
            }
        }
        return best;
    }

    public Hit damage(int s, double dmg, double spill) {
        if (down[s]) {
            return new Hit(s, true, false, 0, 0, 0);
        }
        if (dmg < pool[s]) {
            pool[s] -= dmg;
            return new Hit(s, false, false, dmg, 0, 0);
        }
        double absorbed = pool[s];
        double over = dmg - absorbed;
        pool[s] = 0;
        down[s] = true;
        int ups = 0;
        for (int n : NEIGHBOURS[s]) {
            if (!down[n]) {
                ups++;
            }
        }
        double spilled = ups == 0 ? 0 : over * spill;
        for (int n : NEIGHBOURS[s]) {
            if (!down[n] && ups > 0) {
                double part = spilled / ups;
                if (part >= pool[n]) {
                    pool[n] = 0;
                    down[n] = true;
                } else {
                    pool[n] -= part;
                }
            }
        }
        return new Hit(s, false, true, absorbed, spilled, over - spilled);
    }

    public void balance(double rate) {
        if (rate <= 0 || boostTicks > 0) {
            return;
        }
        rate = Math.min(1, rate);
        double sum = 0, caps = 0;
        int n = 0;
        for (int i = 0; i < COUNT; i++) {
            if (!down[i]) {
                sum += pool[i];
                caps += capacity(i);
                n++;
            }
        }
        if (n < 2 || caps <= 0) {
            return;
        }
        double meanFill = sum / caps;
        for (int i = 0; i < COUNT; i++) {
            if (!down[i]) {
                pool[i] += (meanFill * capacity(i) - pool[i]) * rate;
            }
        }
    }

    public double regen(double points, int focus, double focusShare, double reopen) {
        if (points <= 0 || max <= 0) {
            return 0;
        }
        double used = 0;
        if (focus >= 0 && focus < COUNT && focusShare > 0) {
            double give = Math.min(points * Math.min(1, focusShare), capacity(focus) - pool[focus]);
            if (give > 0) {
                pool[focus] += give;
                used += give;
            }
        }
        double rest = points - used;
        double deficit = 0;
        for (int i = 0; i < COUNT; i++) {
            deficit += capacity(i) - pool[i];
        }
        if (rest > 0 && deficit > 0) {
            double k = Math.min(1, rest / deficit);
            for (int i = 0; i < COUNT; i++) {
                double give = (capacity(i) - pool[i]) * k;
                pool[i] += give;
                used += give;
            }
        }
        for (int i = 0; i < COUNT; i++) {
            double c = capacity(i);
            pool[i] = Math.min(c, pool[i]);
            if (down[i] && pool[i] >= c * reopen) {
                down[i] = false;
            }
        }
        return used;
    }

    public double[] pools() {
        return pool.clone();
    }

    public double[] fills() {
        double[] f = new double[COUNT];
        for (int i = 0; i < COUNT; i++) {
            f[i] = fill(i);
        }
        return f;
    }

    public void loadFractions(double[] fills, int downMask, double newMax) {
        max = Math.max(0, newMax);
        for (int i = 0; i < COUNT; i++) {
            double f = fills != null && i < fills.length && Double.isFinite(fills[i]) ? fills[i] : 1.0;
            pool[i] = Math.max(0, Math.min(1, f)) * capacity(i);
            down[i] = (downMask & (1 << i)) != 0;
        }
    }

    public void load(double[] pools, int downMask, double newMax) {
        max = Math.max(0, newMax);
        for (int i = 0; i < COUNT; i++) {
            pool[i] = pools != null && i < pools.length ? Math.max(0, Math.min(capacity(i), pools[i])) : 0;
            down[i] = (downMask & (1 << i)) != 0;
        }
    }
}
