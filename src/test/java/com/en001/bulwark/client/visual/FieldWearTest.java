package com.en001.bulwark.client.visual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldWearTest {
    @Test
    void aSoundFieldIsUntouchedAndAWeakOneGrowsWorse() {
        assertEquals(0, FieldWear.amount(1));
        assertEquals(0, FieldWear.amount(FieldWear.STARTS_AT));
        assertEquals(0, FieldWear.amount(Double.NaN), "a field without a pool has nothing to wear");
        assertEquals(1, FieldWear.amount(0), 1e-9);
        assertTrue(FieldWear.amount(0.1) > FieldWear.amount(0.3));
    }

    @Test
    void patchesCoverMoreAsIntegrityFallsButNeverTheWholeShell() {
        double early = covered(FieldWear.amount(0.35)), late = covered(FieldWear.amount(0.02));
        assertTrue(early < 0.12, "early " + early);
        assertTrue(late > 0.25 && late < 0.65, "late " + late);
    }

    @Test
    void patchesStayForTwoTicksUnlessTheShellChanges() {
        FieldState kept = new FieldState();
        kept.mesh.load(mesh(1));
        kept.prepareWear(0.2, 100, false);
        float[] first = kept.ember.clone();
        kept.prepareWear(0.2, 100 + FieldState.WEAR_EVERY * 0.9, false);
        assertArrayEquals(first, kept.ember);
        kept.mesh.load(mesh(40));
        kept.prepareWear(0.2, 101, false);
        assertSame(kept, 40, 0.2, 101);
        kept.prepareWear(0.05, 101.5, false);
        assertSame(kept, 40, 0.05, 101.5);
        kept.prepareWear(0.05, 104, false);
        assertSame(kept, 40, 0.05, 104);
    }

    private static void assertSame(FieldState st, int triangles, double integrity, double now) {
        FieldState fresh = new FieldState();
        fresh.mesh.load(mesh(triangles));
        fresh.prepareWear(integrity, now, false);
        assertArrayEquals(fresh.thin, st.thin);
        assertArrayEquals(fresh.ember, st.ember);
    }

    private static MeshData mesh(int triangles) {
        int n = triangles * 3;
        float[] x = new float[n], y = new float[n], front = new float[triangles];
        for (int i = 0; i < n; i++) {
            x[i] = i / 3 * 0.7f + (i % 3 == 1 ? 1 : 0);
            y[i] = i % 3 == 2 ? 1 : 0;
            front[i / 3] = 1;
        }
        return FieldRenderer.FieldMesh.rawMesh(1, triangles, x, y, new float[n], new float[triangles], new float[triangles], front);
    }

    private static double covered(double wear) {
        int thin = 0, n = 0;
        for (double x = -6; x < 6; x += 0.21) {
            for (double y = -6; y < 6; y += 0.23) {
                double v = FieldWear.noise(x, y, x * 0.37 + y * 0.71);
                assertTrue(v >= 0 && v <= 1);
                thin += FieldWear.thinning(v, wear) > 0.5 ? 1 : 0;
                n++;
            }
        }
        return thin / (double) n;
    }
}
