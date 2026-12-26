package com.en001.bulwark.client.visual;

final class TriangleQuads {
    static final int[] FRONT = {0, 1, 2, 2};
    static final int[] BACK = {0, 2, 1, 1};

    private TriangleQuads() {
    }

    static int verticesPerTriangle(boolean bothSides) {
        return bothSides ? 8 : 4;
    }

    static int[] stream(int triangles, boolean bothSides) {
        int[] out = new int[triangles * verticesPerTriangle(bothSides)];
        int o = 0;
        for (int t = 0; t < triangles; t++) {
            for (int k : FRONT) {
                out[o++] = t * 3 + k;
            }
            if (bothSides) {
                for (int k : BACK) {
                    out[o++] = t * 3 + k;
                }
            }
        }
        return out;
    }

    static int[][] assemble(int[] stream) {
        int quads = stream.length / 4;
        int[][] tris = new int[quads * 2][];
        for (int q = 0; q < quads; q++) {
            int b = q * 4;
            tris[q * 2] = new int[]{stream[b], stream[b + 1], stream[b + 2]};
            tris[q * 2 + 1] = new int[]{stream[b + 2], stream[b + 3], stream[b]};
        }
        return tris;
    }
}
