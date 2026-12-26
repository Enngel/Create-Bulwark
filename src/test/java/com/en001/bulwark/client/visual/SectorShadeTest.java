package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.SectorModel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SectorShadeTest {
    private static final float[] FULL = {1, 1, 1, 1, 1, 1};

    private static final float[] PX = {0f, 0f, -9.6f, 10f};
    private static final float[] PY = {0f, 0f, 0f, 0f};
    private static final float[] PZ = {-10f, 10f, -10f, 0.5f};

    @Test
    void nothingToDoWhenEverySectorIsFullAndClosed() {
        float[] a = new float[4], e = new float[4];
        assertFalse(SectorShade.compute(PX, PY, PZ, 4, 0, 0, 0, 0, -1, 0, FULL, a, e));
    }

    @Test
    void anOpenSectorVanishesAndItsNeighbourGetsASeam() {
        float[] a = new float[4], e = new float[4];
        int foreOpen = 1 << SectorModel.FORE;
        assertTrue(SectorShade.compute(PX, PY, PZ, 4, 0, 0, 0, 0, -1, foreOpen, FULL, a, e));
        assertEquals(SectorShade.OPEN_ALPHA, a[0], 1e-6);
        assertEquals(1f, a[1], 1e-6);
        assertEquals(0f, e[1], 1e-6);
        assertTrue(a[2] > SectorShade.OPEN_ALPHA + 0.3f, "soft edge of the opening: " + a[2]);
        assertEquals(0f, e[3], 1e-6);
    }

    @Test
    void theHoldingSideOfABorderGlows() {
        float[] x = {-10f}, y = {0f}, z = {-9.7f};
        float[] a = new float[1], e = new float[1];
        SectorShade.compute(x, y, z, 1, 0, 0, 0, 0, -1, 1 << SectorModel.FORE, FULL, a, e);
        assertEquals(1f, a[0], 1e-6);
        assertTrue(e[0] > 0.5f, "seam on the holding side: " + e[0]);
    }

    @Test
    void aDrainedSectorDims() {
        float[] fills = {0f, 1, 1, 1, 1, 1};
        float[] a = new float[4], e = new float[4];
        SectorShade.compute(PX, PY, PZ, 4, 0, 0, 0, 0, -1, 0, fills, a, e);
        assertEquals(SectorShade.DRAINED_ALPHA, a[0], 1e-6);
        assertEquals(1f, a[1], 1e-6);
    }
}
