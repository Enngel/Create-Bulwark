package com.en001.bulwark.client.block;

import com.en001.bulwark.shape.ShapeMesh;
import com.en001.bulwark.shape.ShapeMesher;
import com.en001.bulwark.shape.ShapeSpec;

public final class HologramFit {
    public static final int MAX_TRIANGLES = 600;
    public static final double CX = 0.5, CY = 1.25, CZ = 0.5;
    public static final double RADIUS = 0.25;

    public final int triangles;
    public final float[] x, y, z;
    public final float[] shade;
    public final float minY, maxY;

    private HologramFit(int triangles, float[] x, float[] y, float[] z, float[] shade, float minY, float maxY) {
        this.triangles = triangles;
        this.x = x;
        this.y = y;
        this.z = z;
        this.shade = shade;
        this.minY = minY;
        this.maxY = maxY;
    }

    public static double scale(double[] b) {
        double half = Math.max(b[3] - b[0], Math.max(b[4] - b[1], b[5] - b[2])) / 2.0;
        return half > 1.0e-6 ? RADIUS / half : 1.0;
    }

    public static HologramFit of(ShapeSpec spec) {
        double[] b = spec.bounds();
        double s = scale(b);
        double half = RADIUS / s;
        ShapeMesh m = ShapeMesher.mesh(spec, MAX_TRIANGLES, Math.max(0.05, half / 10.0));
        double mx = (b[0] + b[3]) / 2, my = (b[1] + b[4]) / 2, mz = (b[2] + b[5]) / 2;
        int v = m.count() * 3;
        float[] x = new float[v], y = new float[v], z = new float[v];
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (int i = 0; i < v; i++) {
            x[i] = (float) (CX + (m.px()[i] - mx) * s);
            y[i] = (float) (CY + (m.py()[i] - my) * s);
            z[i] = (float) (CZ + (m.pz()[i] - mz) * s);
            lo = Math.min(lo, y[i]);
            hi = Math.max(hi, y[i]);
        }
        float[] shade = new float[m.count()];
        for (int t = 0; t < m.count(); t++) {
            double l = 0.6 + 0.25 * m.ny()[t] + 0.15 * (-m.nx()[t] * 0.7 - m.nz()[t] * 0.7);
            shade[t] = (float) Math.max(0.35, Math.min(1.0, l));
        }
        return new HologramFit(m.count(), x, y, z, shade, v > 0 ? lo : (float) CY, v > 0 ? hi : (float) CY);
    }
}
