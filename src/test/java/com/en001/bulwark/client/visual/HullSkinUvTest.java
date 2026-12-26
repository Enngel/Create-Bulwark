package com.en001.bulwark.client.visual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class HullSkinUvTest {
    @Test
    void axisAlignedShipHullUsesPlanarBlockSpaceUvAndKeepsRadialNormals() {
        float[] px = {1, 1, 1};
        float[] py = {2, 2, 4};
        float[] pz = {3, 5, 3};
        MeshData mesh = FieldRenderer.FieldMesh.rawMesh(1, 1, px, py, pz, new float[]{1}, new float[]{0},
                new float[]{0}, true);

        assertEquals(3, mesh.tu()[0], 1e-6);
        assertEquals(2, mesh.tv()[0], 1e-6);
        assertEquals(0, mesh.vnx()[0], 1e-6);
        assertEquals(-Math.sqrt(0.5), mesh.vny()[0], 1e-6);
        assertEquals(-Math.sqrt(0.5), mesh.vnz()[0], 1e-6);
    }

    @Test
    void nonAxisAlignedShipMeshKeepsItsExistingCylindricalMapping() {
        float[] px = {0, 1, 0};
        float[] py = {0, 0, 1};
        float[] pz = {0, 1, 1};
        float[] nx = {0};
        float[] ny = {0.70710677f};
        float[] nz = {0.70710677f};
        MeshData existing = FieldRenderer.FieldMesh.rawMesh(1, 1, px, py, pz, nx, ny, nz);
        MeshData ship = FieldRenderer.FieldMesh.rawMesh(1, 1, px, py, pz, nx, ny, nz, true);

        assertArrayEquals(existing.tu(), ship.tu(), 1e-6f);
        assertArrayEquals(existing.tv(), ship.tv(), 1e-6f);
    }
}
