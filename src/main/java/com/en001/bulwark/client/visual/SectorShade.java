package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.SectorModel;

public final class SectorShade {
    public static final float OPEN_ALPHA = 0.06f;
    public static final float DRAINED_ALPHA = 0.7f;
    public static final double MARGIN = 0.12;

    private SectorShade() {
    }

    public static boolean compute(float[] px, float[] py, float[] pz, int n, double cx, double cy, double cz, int foreX, int foreZ,
                                  int downMask, float[] fills, float[] alpha, float[] edge) {
        boolean any = downMask != 0;
        for (int i = 0; i < SectorModel.COUNT && !any; i++) {
            any = fills[i] < 0.995f;
        }
        if (!any) {
            return false;
        }
        for (int v = 0; v < n; v++) {
            double dx = px[v] - cx, dy = py[v] - cy, dz = pz[v] - cz;
            double ax = Math.abs(dx), ay = Math.abs(dy), az = Math.abs(dz);
            int own = SectorModel.classify(dx, dy, dz, foreX, foreZ);
            double top, second;
            int neighbour;
            if (ay > ax && ay > az) {
                top = ay;
                second = Math.max(ax, az);
                neighbour = ax >= az ? SectorModel.classify(dx, 0, 0, foreX, foreZ) : SectorModel.classify(0, 0, dz, foreX, foreZ);
            } else if (ax >= az) {
                top = ax;
                second = Math.max(ay, az);
                neighbour = ay > az ? SectorModel.classify(0, dy, 0, foreX, foreZ) : SectorModel.classify(0, 0, dz, foreX, foreZ);
            } else {
                top = az;
                second = Math.max(ay, ax);
                neighbour = ay > ax ? SectorModel.classify(0, dy, 0, foreX, foreZ) : SectorModel.classify(dx, 0, 0, foreX, foreZ);
            }
            double margin = top < 1e-6 ? 1 : (top - second) / top;
            double nearBorder = 1 - smooth(0, MARGIN, margin);
            boolean ownOpen = (downMask & (1 << own)) != 0;
            boolean otherOpen = (downMask & (1 << neighbour)) != 0;
            float a;
            float e = 0;
            if (ownOpen) {
                a = otherOpen ? OPEN_ALPHA : (float) (OPEN_ALPHA + (1 - OPEN_ALPHA) * nearBorder * 0.6);
            } else {
                a = DRAINED_ALPHA + (1 - DRAINED_ALPHA) * Math.max(0, Math.min(1, fills[own]));
                if (otherOpen) {
                    e = (float) nearBorder;
                }
            }
            alpha[v] = a;
            edge[v] = e;
        }
        return true;
    }

    public static boolean openAt(double dx, double dy, double dz, int foreX, int foreZ, int downMask) {
        return downMask != 0 && (downMask & (1 << SectorModel.classify(dx, dy, dz, foreX, foreZ))) != 0;
    }

    static double smooth(double e0, double e1, double x) {
        double t = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }
}
