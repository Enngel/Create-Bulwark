package com.en001.bulwark.client.visual;

final class FieldDepth {
    interface Sink {
        void point(float x, float y, float z, int corner);
    }

    private static final int[] QUAD = {0, 1, 2, 3}, QUAD_REVERSED = {0, 3, 2, 1};

    private FieldDepth() {
    }

    static void emit(FieldRenderer.FieldMesh m, FieldState st, boolean bothSides, boolean join, double eyeX, double eyeY,
                     double eyeZ, Sink out) {
        MeshTopology topo = m.topology;
        float[] p = new float[9];
        for (int t = 0; t < m.count; t++) {
            if (join && topo.pairedWithNext(t)) {
                boolean first = !st.culled(t) && !st.hidden(t), second = !st.culled(t + 1) && !st.hidden(t + 1);
                if (first && second) {
                    boolean front = bothSides || facing(m, st, p, t, eyeX, eyeY, eyeZ);
                    if (bothSides || front == facing(m, st, p, t + 1, eyeX, eyeY, eyeZ)) {
                        int q = t * 4;
                        if (front) {
                            quad(m, st, topo.quad, q, QUAD, out);
                        }
                        if (bothSides || !front) {
                            quad(m, st, topo.quad, q, QUAD_REVERSED, out);
                        }
                        t++;
                        continue;
                    }
                }
                if (first) {
                    single(m, st, p, t, bothSides, eyeX, eyeY, eyeZ, out);
                }
                if (second) {
                    single(m, st, p, t + 1, bothSides, eyeX, eyeY, eyeZ, out);
                }
                t++;
            } else if (!st.culled(t) && !st.hidden(t)) {
                single(m, st, p, t, bothSides, eyeX, eyeY, eyeZ, out);
            }
        }
    }

    private static void quad(FieldRenderer.FieldMesh m, FieldState st, int[] corners, int from, int[] order, Sink out) {
        for (int k : order) {
            point(m, st, corners[from + k], out);
        }
    }

    private static void single(FieldRenderer.FieldMesh m, FieldState st, float[] p, int t, boolean bothSides, double eyeX,
                               double eyeY, double eyeZ, Sink out) {
        boolean front = bothSides || facing(m, st, p, t, eyeX, eyeY, eyeZ);
        if (front) {
            for (int k : TriangleQuads.FRONT) {
                point(m, st, t * 3 + k, out);
            }
        }
        if (bothSides || !front) {
            for (int k : TriangleQuads.BACK) {
                point(m, st, t * 3 + k, out);
            }
        }
    }

    private static void point(FieldRenderer.FieldMesh m, FieldState st, int v, Sink out) {
        int r = m.topology.rep[v];
        double move = st.surfD[r];
        out.point((float) (st.surfX[r] + m.vnx[v] * move), (float) (st.surfY[r] + m.vny[v] * move),
                (float) (st.surfZ[r] + m.vnz[v] * move), v);
    }

    private static boolean facing(FieldRenderer.FieldMesh m, FieldState st, float[] p, int t, double eyeX, double eyeY,
                                  double eyeZ) {
        for (int k = 0; k < 3; k++) {
            int v = t * 3 + k, r = m.topology.rep[v];
            double move = st.surfD[r];
            p[k * 3] = (float) (st.surfX[r] + m.vnx[v] * move);
            p[k * 3 + 1] = (float) (st.surfY[r] + m.vny[v] * move);
            p[k * 3 + 2] = (float) (st.surfZ[r] + m.vnz[v] * move);
        }
        double ax = p[3] - p[0], ay = p[4] - p[1], az = p[5] - p[2];
        double bx = p[6] - p[0], by = p[7] - p[1], bz = p[8] - p[2];
        return (eyeX - p[0]) * (ay * bz - az * by) + (eyeY - p[1]) * (az * bx - ax * bz) + (eyeZ - p[2]) * (ax * by - ay * bx) >= 0;
    }
}
