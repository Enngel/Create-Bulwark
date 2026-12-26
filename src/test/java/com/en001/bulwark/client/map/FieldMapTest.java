package com.en001.bulwark.client.map;

import com.en001.bulwark.shape.ShapeSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldMapTest {
    private static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final ResourceKey<Level> NETHER = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("the_nether"));
    private static final FieldMap.Style STYLE = new FieldMap.Style(false, 0x3399FF, 178, 31);
    private static final int OUTLINE = 178 << 24 | 0x3399FF, FILL = 31 << 24 | 0x3399FF;

    @AfterEach
    void reset() {
        FieldMap.set(FieldMap.Snapshot.EMPTY);
    }

    private static FieldMap.Field dome(int x, int z, double radius, int rgb, boolean dashed) {
        return FieldMap.Field.of(new BlockPos(x, 64, z), ShapeSpec.dome(0.5, 0.5, 0.5, radius), rgb, STYLE, dashed);
    }

    private static Map<Long, Integer> paintArea(FieldMap.Field[] fields, int from, int to) {
        Map<Long, Integer> out = new HashMap<>();
        int[] chunk = new int[256];
        for (int cx = from >> 4; cx <= to >> 4; cx++) {
            for (int cz = from >> 4; cz <= to >> 4; cz++) {
                FieldMap.paint(fields, cx, cz, chunk);
                for (int i = 0; i < 256; i++) {
                    if (chunk[i] != 0) {
                        out.put(FieldMap.region((cx << 4) + (i & 15), (cz << 4) + (i >> 4)), chunk[i]);
                    }
                }
            }
        }
        return out;
    }

    @Test
    void aDomeShowsAThinClosedOutlineAroundAFaintInside() {
        Map<Long, Integer> px = paintArea(new FieldMap.Field[]{dome(0, 0, 40, 0x3399FF, false)}, -48, 48);
        int outline = 0;
        for (var e : px.entrySet()) {
            double dx = FieldMap.regionX(e.getKey()), dz = FieldMap.regionZ(e.getKey());
            double d = Math.sqrt(dx * dx + dz * dz);
            assertTrue(d <= 40.01, "nothing outside the footprint: " + d);
            if (e.getValue() == OUTLINE) {
                outline++;
                assertTrue(d > 38.5, "outline only at the rim: " + d);
            } else {
                assertEquals(FILL, e.getValue().intValue());
            }
        }
        assertTrue(outline > 4 * Math.sqrt(2) * 40 * 0.9 && outline < 2 * Math.PI * 40 * 1.2, "one block thick: " + outline);
        for (int a = 0; a < 360; a += 5) {
            boolean hit = false;
            for (double r = 36; r <= 41 && !hit; r += 0.25) {
                long key = FieldMap.region((int) Math.floor(0.5 + r * Math.cos(Math.toRadians(a))), (int) Math.floor(0.5 + r * Math.sin(Math.toRadians(a))));
                hit = px.getOrDefault(key, 0) == OUTLINE;
            }
            assertTrue(hit, "outline at " + a + " degrees");
        }
    }

    @Test
    void aChunkWellInsideIsFilledWithoutWork() {
        int[] out = new int[256];
        assertTrue(FieldMap.paint(new FieldMap.Field[]{dome(0, 0, 40, 0x3399FF, false)}, 0, 0, out));
        assertTrue(Arrays.stream(out).allMatch(c -> c == FILL));
        assertFalse(FieldMap.paint(new FieldMap.Field[]{dome(0, 0, 40, 0x3399FF, false)}, 10, 10, out), "a chunk outside shows nothing");
        assertTrue(Arrays.stream(out).allMatch(c -> c == 0));
    }

    @Test
    void aFieldThatOnlyStopsShotsHasADashedOutline() {
        Map<Long, Integer> solidPx = paintArea(new FieldMap.Field[]{dome(0, 0, 60, 0x3399FF, false)}, -70, 70);
        Map<Long, Integer> dashedPx = paintArea(new FieldMap.Field[]{dome(0, 0, 60, 0x3399FF, true)}, -70, 70);
        long solid = solidPx.values().stream().filter(c -> c == OUTLINE).count();
        long dashed = dashedPx.values().stream().filter(c -> c == OUTLINE).count();
        assertTrue(dashed > solid * 0.35 && dashed < solid * 0.65, "about half the outline: " + dashed + " of " + solid);
        assertEquals(solidPx.keySet(), dashedPx.keySet(), "same footprint: the gaps show the inside colour");
    }

    @Test
    void overlappingFieldsKeepBothOutlines() {
        FieldMap.Field a = dome(0, 0, 40, 0x3399FF, false), b = dome(50, 0, 30, 0xFF8800, false);
        Map<Long, Integer> px = paintArea(new FieldMap.Field[]{a, b}, -48, 90);
        int otherOutline = 178 << 24 | 0xFF8800;
        long inside = px.entrySet().stream().filter(e -> e.getValue() == otherOutline
                && Math.hypot(FieldMap.regionX(e.getKey()), FieldMap.regionZ(e.getKey())) < 38).count();
        assertTrue(inside > 5, "the second field's outline shows inside the first: " + inside);
    }

    @Test
    void regionHashesChangeOnlyWhereThePictureChanges() {
        FieldMap.Field west = dome(-1000, 0, 40, 0x3399FF, false), border = dome(512, 100, 40, 0x3399FF, false);
        FieldMap.Snapshot before = FieldMap.Snapshot.of(OVERWORLD, List.of(west, border));
        assertTrue(before.regions().containsKey(FieldMap.region(0, 0)) && before.regions().containsKey(FieldMap.region(1, 0)),
                "a field across a region border is listed in both");
        FieldMap.Snapshot recoloured = FieldMap.Snapshot.of(OVERWORLD, List.of(west, dome(512, 100, 40, 0x00FF00, false)));
        long[] changed = FieldMap.changed(before, recoloured).regions();
        Arrays.sort(changed);
        long[] expected = {FieldMap.region(0, 0), FieldMap.region(1, 0)};
        Arrays.sort(expected);
        assertArrayEquals(expected, changed);
        assertTrue(FieldMap.changed(before, FieldMap.Snapshot.of(OVERWORLD, List.of(west, border))).isEmpty(), "same fields, nothing to redraw");

        FieldMap.set(before);
        assertNotEquals(0, FieldMap.regionHash(OVERWORLD, 1, 0));
        assertEquals(0, FieldMap.regionHash(NETHER, 1, 0), "another dimension shows nothing");
        assertEquals(0, FieldMap.regionHash(OVERWORLD, 5, 5));
        assertTrue(FieldMap.chunkHasFields(OVERWORLD, 512 >> 4, 100 >> 4));
        assertFalse(FieldMap.chunkHasFields(OVERWORLD, 0, 0));
        assertFalse(FieldMap.paintChunk(NETHER, 512 >> 4, 100 >> 4, new int[256]));
    }

    @Test
    void coloursGoToXaeroInItsByteOrder() {
        assertEquals(0x332211B2, XaeroMaps.toXaero(0xB2112233));
        assertEquals(0, XaeroMaps.toXaero(0));
        assertEquals(0, FieldMap.argb(0x123456, 0), "no opacity, no colour");
    }
}
