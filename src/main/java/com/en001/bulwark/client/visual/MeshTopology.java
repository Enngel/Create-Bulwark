package com.en001.bulwark.client.visual;

import java.util.Arrays;

final class MeshTopology {
    int[] rep = new int[0];
    int[] unique = new int[0];
    int uniqueCount;
    int[] quad = new int[0];
    private int corners;

    int corners() {
        return corners;
    }

    boolean pairedWithNext(int t) {
        return quad[t * 4] >= 0;
    }

    void compute(int triangles, float[]... attributes) {
        corners = triangles * 3;
        if (rep.length < corners) {
            rep = new int[corners];
            unique = new int[corners];
            quad = new int[triangles * 4];
        }
        findRepresentatives(attributes);
        findQuads(triangles);
    }

    private void findRepresentatives(float[][] attributes) {
        int size = Integer.highestOneBit(Math.max(8, corners * 2)) * 2;
        int[] table = new int[size];
        Arrays.fill(table, -1);
        uniqueCount = 0;
        for (int v = 0; v < corners; v++) {
            int h = 1;
            for (float[] a : attributes) {
                h = 31 * h + Float.floatToRawIntBits(a[v]);
            }
            h ^= h >>> 15;
            h *= 0x2C1B3C6D;
            h ^= h >>> 12;
            int slot = h & (size - 1);
            while (true) {
                int other = table[slot];
                if (other < 0) {
                    table[slot] = v;
                    rep[v] = v;
                    unique[uniqueCount++] = v;
                    break;
                }
                if (same(attributes, v, other)) {
                    rep[v] = other;
                    break;
                }
                slot = (slot + 1) & (size - 1);
            }
        }
    }

    private static boolean same(float[][] attributes, int a, int b) {
        for (float[] x : attributes) {
            if (Float.floatToRawIntBits(x[a]) != Float.floatToRawIntBits(x[b])) {
                return false;
            }
        }
        return true;
    }

    private void findQuads(int triangles) {
        Arrays.fill(quad, 0, triangles * 4, -1);
        for (int t = 0; t + 1 < triangles; t++) {
            if (join(t)) {
                t++;
            }
        }
    }

    private boolean join(int t) {
        int a = t * 3, b = a + 3;
        for (int k = 0; k < 3; k++) {
            int s = rep[a + k], m = rep[a + (k + 1) % 3], e = rep[a + (k + 2) % 3];
            if (s == m || m == e || e == s) {
                return false;
            }
            for (int j = 0; j < 3; j++) {
                if (rep[b + j] == s && rep[b + (j + 1) % 3] == e) {
                    int d = rep[b + (j + 2) % 3];
                    if (d == s || d == e || d == m) {
                        continue;
                    }
                    int q = t * 4;
                    quad[q] = s;
                    quad[q + 1] = m;
                    quad[q + 2] = e;
                    quad[q + 3] = d;
                    return true;
                }
            }
        }
        return false;
    }
}
