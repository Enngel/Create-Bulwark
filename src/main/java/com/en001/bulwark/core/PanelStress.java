package com.en001.bulwark.core;

public final class PanelStress {
    public static final int AZIMUTH = 8, ELEVATION = 4, COUNT = AZIMUTH * ELEVATION;
    private final double[] stress = new double[COUNT];
    private final boolean[] open = new boolean[COUNT];

    public static int panelOf(double dx, double dy, double dz) {
        double h = Math.sqrt(dx * dx + dz * dz);
        double az = Math.atan2(dz, dx);
        int a = (int) Math.floor((az + Math.PI) / (2 * Math.PI) * AZIMUTH);
        a = Math.max(0, Math.min(AZIMUTH - 1, a));
        double el = Math.atan2(dy, h);
        int e = (int) Math.floor((el + Math.PI / 2) / Math.PI * ELEVATION);
        e = Math.max(0, Math.min(ELEVATION - 1, e));
        return e * AZIMUTH + a;
    }

    public static int[] neighbours(int p) {
        int a = p % AZIMUTH, e = p / AZIMUTH;
        int left = e * AZIMUTH + (a + AZIMUTH - 1) % AZIMUTH, right = e * AZIMUTH + (a + 1) % AZIMUTH;
        if (e == 0) {
            return new int[]{left, right, (e + 1) * AZIMUTH + a};
        }
        if (e == ELEVATION - 1) {
            return new int[]{left, right, (e - 1) * AZIMUTH + a};
        }
        return new int[]{left, right, (e - 1) * AZIMUTH + a, (e + 1) * AZIMUTH + a};
    }

    public boolean open(int p) {
        return p >= 0 && p < COUNT && open[p];
    }

    public double stress(int p) {
        return p >= 0 && p < COUNT ? stress[p] : 0.0;
    }

    public int openCount() {
        int n = 0;
        for (boolean b : open) {
            if (b) {
                n++;
            }
        }
        return n;
    }

    public long openMask() {
        long m = 0;
        for (int i = 0; i < COUNT; i++) {
            if (open[i]) {
                m |= 1L << i;
            }
        }
        return m;
    }

    public boolean add(int p, double load, double spread) {
        if (p < 0 || p >= COUNT || !(load > 0) || !Double.isFinite(load)) {
            return false;
        }
        boolean nearBreach = false;
        for (int n : neighbours(p)) {
            nearBreach |= open[n];
        }
        stress[p] += load * (nearBreach ? 1.0 + Math.max(0.0, spread) : 1.0);
        if (!open[p] && stress[p] >= 1.0) {
            open[p] = true;
            return true;
        }
        return false;
    }

    public int tick(double perTick, double reseal) {
        int closed = 0;
        double d = Math.max(0.0, perTick);
        for (int i = 0; i < COUNT; i++) {
            if (stress[i] <= 0) {
                continue;
            }
            double rate = d;
            if (open[i]) {
                int closedNeighbours = 0;
                int[] ns = neighbours(i);
                for (int n : ns) {
                    if (!open[n]) {
                        closedNeighbours++;
                    }
                }
                rate *= 0.5 + closedNeighbours / (double) ns.length;
            }
            stress[i] = Math.max(0.0, stress[i] - rate);
            if (open[i] && stress[i] <= reseal) {
                open[i] = false;
                closed++;
            }
        }
        return closed;
    }

    public void clear() {
        java.util.Arrays.fill(stress, 0.0);
        java.util.Arrays.fill(open, false);
    }
}
