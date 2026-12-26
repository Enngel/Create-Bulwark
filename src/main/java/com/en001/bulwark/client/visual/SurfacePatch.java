package com.en001.bulwark.client.visual;

import com.en001.bulwark.shape.ShapeSpec;

final class SurfacePatch {
    private final int rings, segments;
    final float[] x, y, z, nx, ny, nz;

    SurfacePatch(int rings, int segments) {
        this.rings = rings;
        this.segments = segments;
        int points = rings * segments + 1;
        x = new float[points];
        y = new float[points];
        z = new float[points];
        nx = new float[points];
        ny = new float[points];
        nz = new float[points];
    }

    int triangles() {
        return segments * (2 * rings - 1);
    }

    private double share(int ring) {
        return ring / (double) rings;
    }

    interface Sink {
        void vertex(int point, double share, double u, double v);
    }

    boolean place(ShapeSpec shape, double px, double py, double pz, double radius) {
        double[] c = shape.closest(px, py, pz);
        if (c == null) {
            return false;
        }
        double ax = Math.abs(c[4]) < 0.9 ? 0 : 1, ay = Math.abs(c[4]) < 0.9 ? 1 : 0;
        double tx = ay * c[5], ty = -ax * c[5], tz = ax * c[4] - ay * c[3];
        double l = Math.sqrt(tx * tx + ty * ty + tz * tz);
        tx /= l;
        ty /= l;
        tz /= l;
        double bx = c[4] * tz - c[5] * ty, by = c[5] * tx - c[3] * tz, bz = c[3] * ty - c[4] * tx;
        set(0, c);
        for (int ring = 1; ring <= rings; ring++) {
            double r = radius * share(ring);
            for (int s = 0; s < segments; s++) {
                double a = 2 * Math.PI * (s + (ring & 1) * 0.5) / segments;
                double u = Math.cos(a) * r, v = Math.sin(a) * r;
                set(index(ring, s), shape.closest(c[0] + tx * u + bx * v, c[1] + ty * u + by * v, c[2] + tz * u + bz * v));
            }
        }
        return true;
    }

    private void set(int i, double[] p) {
        x[i] = (float) p[0];
        y[i] = (float) p[1];
        z[i] = (float) p[2];
        nx[i] = (float) p[3];
        ny[i] = (float) p[4];
        nz[i] = (float) p[5];
    }

    private int index(int ring, int segment) {
        return ring == 0 ? 0 : 1 + (ring - 1) * segments + segment % segments;
    }

    void emit(double camX, double camY, double camZ, Sink sink) {
        for (int ring = 0; ring < rings; ring++) {
            for (int s = 0; s < segments; s++) {
                int a = index(ring, s), b = index(ring + 1, s), c = index(ring + 1, s + 1);
                if (ring == 0) {
                    triangle(a, ring, b, ring + 1, c, ring + 1, camX, camY, camZ, sink);
                    continue;
                }
                int d = index(ring, s + 1);
                if ((ring & 1) == 0) {
                    triangle(a, ring, b, ring + 1, d, ring, camX, camY, camZ, sink);
                    triangle(b, ring + 1, c, ring + 1, d, ring, camX, camY, camZ, sink);
                } else {
                    triangle(a, ring, b, ring + 1, c, ring + 1, camX, camY, camZ, sink);
                    triangle(a, ring, c, ring + 1, d, ring, camX, camY, camZ, sink);
                }
            }
        }
    }

    private void triangle(int a, int ra, int b, int rb, int c, int rc, double camX, double camY, double camZ, Sink sink) {
        double ux = x[b] - x[a], uy = y[b] - y[a], uz = z[b] - z[a];
        double vx = x[c] - x[a], vy = y[c] - y[a], vz = z[c] - z[a];
        double fx = uy * vz - uz * vy, fy = uz * vx - ux * vz, fz = ux * vy - uy * vx;
        boolean front = (camX - x[a]) * fx + (camY - y[a]) * fy + (camZ - z[a]) * fz >= 0;
        int axis = Math.abs(fx) >= Math.abs(fy) && Math.abs(fx) >= Math.abs(fz) ? 0 : Math.abs(fy) >= Math.abs(fz) ? 1 : 2;
        corner(a, ra, axis, sink);
        corner(front ? b : c, front ? rb : rc, axis, sink);
        corner(front ? c : b, front ? rc : rb, axis, sink);
        corner(front ? c : b, front ? rc : rb, axis, sink);
    }

    private void corner(int p, int ring, int axis, Sink sink) {
        sink.vertex(p, share(ring), axis == 0 ? z[p] : x[p], axis == 1 ? z[p] : y[p]);
    }
}
