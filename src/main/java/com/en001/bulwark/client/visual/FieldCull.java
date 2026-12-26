package com.en001.bulwark.client.visual;

import org.joml.Matrix4f;

final class FieldCull {
    static final double REACH = 2.5;
    static final double SLACK = 1.08;

    private final double[] x = new double[4], y = new double[4], w = new double[4];
    private double marginX, marginY, marginW;

    void set(Matrix4f m) {
        x[0] = m.m00();
        x[1] = m.m10();
        x[2] = m.m20();
        x[3] = m.m30();
        y[0] = m.m01();
        y[1] = m.m11();
        y[2] = m.m21();
        y[3] = m.m31();
        w[0] = m.m03();
        w[1] = m.m13();
        w[2] = m.m23();
        w[3] = m.m33();
        double gw = length(w);
        marginX = (length(x) + SLACK * gw) * REACH;
        marginY = (length(y) + SLACK * gw) * REACH;
        marginW = gw * REACH;
    }

    private static double length(double[] row) {
        return Math.sqrt(row[0] * row[0] + row[1] * row[1] + row[2] * row[2]);
    }

    int outcode(double px, double py, double pz) {
        double cx = x[0] * px + x[1] * py + x[2] * pz + x[3];
        double cy = y[0] * px + y[1] * py + y[2] * pz + y[3];
        double cw = w[0] * px + w[1] * py + w[2] * pz + w[3];
        double side = SLACK * cw;
        int code = 0;
        if (cx - side > marginX) {
            code |= 1;
        }
        if (-cx - side > marginX) {
            code |= 2;
        }
        if (cy - side > marginY) {
            code |= 4;
        }
        if (-cy - side > marginY) {
            code |= 8;
        }
        if (cw < -marginW) {
            code |= 16;
        }
        return code;
    }
}
