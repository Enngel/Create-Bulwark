package com.en001.bulwark.client.visual;

public record MeshData(long version, int count,
                       float[] px, float[] py, float[] pz,
                       float[] nx, float[] ny, float[] nz,
                       float[] vnx, float[] vny, float[] vnz,
                       float[] tu, float[] tv) {
}
