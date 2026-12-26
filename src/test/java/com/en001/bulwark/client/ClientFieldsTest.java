package com.en001.bulwark.client;

import com.en001.bulwark.network.HullMeshPayload;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientFieldsTest {
    private static ClientFields.Shell triangle() {
        float[] t = {0, 0, 5, 4, 0, 5, 0, 4, 5};
        return ClientFields.fromSkin(BlockPos.ZERO, new ClientHullMeshes.Skin(1, 1, t));
    }

    @Test
    void segmentThroughTheTriangleHitsAtTheRightPlace() {
        assertEquals(0.5, ClientFields.rayTriangle(triangle(), 0, 1, 1, 0, 0, 0, 10), 1e-9);
    }

    @Test
    void segmentBesideTheTriangleMisses() {
        assertTrue(ClientFields.rayTriangle(triangle(), 0, 3.5, 3.5, 0, 0, 0, 10) < 0, "outside the triangle (u+v>1)");
        assertTrue(ClientFields.rayTriangle(triangle(), 0, 1, 1, 0, 10, 0, 0) < 0, "parallel to its plane");
    }

    @Test
    void triangleBeyondTheSegmentEndIsOutOfRange() {
        assertTrue(ClientFields.rayTriangle(triangle(), 0, 1, 1, 0, 0, 0, 2) > 1);
    }

    @Test
    void skinNormalsFollowTheWinding() {
        ClientFields.Shell s = triangle();
        assertEquals(0, s.nx()[0], 1e-6);
        assertEquals(0, s.ny()[0], 1e-6);
        assertEquals(1, s.nz()[0], 1e-6);
    }

    @Test
    void onlyARayEnteringAgainstTheOutwardNormalStops() {
        ClientFields.Shell s = triangle();
        assertEquals(0.5, ClientFields.firstEntering(s, 1, 1, 10, 0, 0, -10), 1e-9, "entering from outside");
        assertEquals(Double.MAX_VALUE, ClientFields.firstEntering(s, 1, 1, 0, 0, 0, 10), "leaving from inside passes");
    }

    @Test
    void aClosedSkinFromTheServerHasOutwardNormalsAndCorrectBounds() {
        double[] cube = UnitCube.TRIS;
        HullMeshPayload p = HullMeshPayload.of(new BlockPos(3, 4, 5), 7, cube, 12);
        ClientHullMeshes.Skin skin = new ClientHullMeshes.Skin(p.version(), p.count(), p.tris());
        ClientFields.Shell s = ClientFields.fromSkin(p.pos(), skin);
        assertEquals(12, s.count());
        for (int i = 0; i < 12; i++) {
            double cx = (s.px()[i * 3] + s.px()[i * 3 + 1] + s.px()[i * 3 + 2]) / 3 - 0.5;
            double cy = (s.py()[i * 3] + s.py()[i * 3 + 1] + s.py()[i * 3 + 2]) / 3 - 0.5;
            double cz = (s.pz()[i * 3] + s.pz()[i * 3 + 1] + s.pz()[i * 3 + 2]) / 3 - 0.5;
            assertTrue(cx * s.nx()[i] + cy * s.ny()[i] + cz * s.nz()[i] > 0, "triangle " + i + " faces out");
        }
        assertEquals(new net.minecraft.world.phys.AABB(3, 4, 5, 4, 5, 6), s.bounds());
    }

    static final class UnitCube {
        static final double[] TRIS;

        static {
            int[][] faces = {
                    {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 4, 6, 2}, {1, 3, 7, 5}};
            double[][] v = new double[8][];
            for (int i = 0; i < 8; i++) {
                v[i] = new double[]{i & 1, (i >> 1) & 1, (i >> 2) & 1};
            }
            TRIS = new double[12 * 9];
            int o = 0;
            for (int[] f : faces) {
                int[][] tris = {{f[0], f[1], f[2]}, {f[0], f[2], f[3]}};
                for (int[] t : tris) {
                    for (int k : t) {
                        TRIS[o++] = v[k][0];
                        TRIS[o++] = v[k][1];
                        TRIS[o++] = v[k][2];
                    }
                }
            }
        }
    }
}
