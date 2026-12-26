package com.en001.bulwark.client.visual;

import com.en001.bulwark.visual.VisualDefs;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.en001.bulwark.network.FieldEventPayload.*;
import static org.junit.jupiter.api.Assertions.*;

class ImpactTracesTest {
    private static final double NOW = 123456789.5;
    private static final Vec3 RIGHT = new Vec3(1, 0, 0);
    private final FieldState field = new FieldState();
    private final ImpactTraces traces = field.impacts;
    private FieldSettings settings = FieldSettings.DEFAULTS;

    private static class Capture implements FieldRenderer.Output {
        int batches;
        int maxAlpha;
        final List<Vec3> points = new ArrayList<>();

        @Override
        public float begin(VisualDefs.LayerDef layer, boolean additive) {
            assertTrue(additive);
            batches++;
            return 1;
        }

        @Override
        public void vertex(float x, float y, float z, int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
            assertTrue(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z));
            assertTrue(r >= 0 && g >= 0 && b >= 0 && a >= 0 && Math.max(Math.max(r, g), Math.max(a, b)) <= 255);
            points.add(new Vec3(x, y, z));
            maxAlpha = Math.max(a, maxAlpha);
        }

        double extent(Vec3 axis) {
            return points.stream().mapToDouble(axis::dot).max().orElseThrow();
        }
    }

    ImpactTracesTest() {
        field.cam.set(0, 0, 8);
    }

    private Capture draw(double age, boolean still) {
        Capture result = new Capture();
        traces.draw(field, result, NOW + age, 1, settings, still);
        assertEquals(0, result.points.size() % 4);
        return result;
    }

    private void add(byte kind, Vec3 point, Vec3 dir) {
        traces.add(kind, point, dir, NOW, 4, 0xFFEEDD, settings);
    }

    @Test
    void noIdleBatchAndNoInvalidOrExpiredGeometry() {
        add(HIT, Vec3.ZERO, Vec3.ZERO);
        add(DEFLECT, new Vec3(Double.NaN, 0, 0), RIGHT);
        add(LEAK, Vec3.ZERO, new Vec3(0, Double.POSITIVE_INFINITY, 0));
        add(ONLINE, Vec3.ZERO, RIGHT);
        assertTrue(traces.empty());
        assertEquals(0, draw(0, false).batches);
        add(REFLECT, Vec3.ZERO, RIGHT);
        assertEquals(0, draw(-0.2, false).batches);
        assertEquals(0, draw(10, false).batches);
        assertTrue(traces.empty());
    }

    @Test
    void outcomeWinsInEitherPacketOrderAtOneContact() {
        add(HIT, Vec3.ZERO, RIGHT);
        add(DEFLECT, Vec3.ZERO, RIGHT.reverse());
        Capture bounce = draw(2, false);
        assertEquals(16, bounce.points.size());
        assertTrue(bounce.extent(RIGHT) <= 0);
        traces.clear();
        add(DEFLECT, Vec3.ZERO, RIGHT.reverse());
        add(HIT, Vec3.ZERO, RIGHT);
        assertEquals(bounce.points, draw(2, false).points);
    }

    @Test
    void anObliqueReturnMovesAlongTheAppliedDirectionAndFades() {
        Vec3 aim = new Vec3(-0.8, 0.6, 0);
        add(REFLECT, Vec3.ZERO, aim);
        Capture early = draw(1, false), late = draw(7, false);
        assertTrue(early.extent(aim) > 0.8);
        assertTrue(late.extent(aim) > early.extent(aim));
        assertTrue(late.extent(aim) <= 4.001);
        assertEquals(0, late.extent(aim.reverse()), 1e-6);
        assertTrue(late.maxAlpha < early.maxAlpha);
        assertEquals(draw(1, true).points, draw(7, true).points);
    }

    @Test
    void theFourOutcomesAreDistinctEvenWithoutParticles() {
        settings = new FieldSettings(true, 1, 1, 48, 128, true, 12, 0, false, 1, 1);
        for (byte kind : new byte[]{HIT, DEFLECT, REFLECT, LEAK}) {
            traces.clear();
            add(kind, Vec3.ZERO, RIGHT);
            Capture frame = draw(1, false);
            int vertices = switch (kind) {
                case HIT -> 48;
                case DEFLECT -> 16;
                case REFLECT -> 56;
                default -> 32;
            };
            assertEquals(vertices, frame.points.size());
            assertTrue(frame.maxAlpha <= 108);
            assertEquals(frame.points, draw(7, false).points);
        }
    }

    @Test
    void salvoUsesOneBatchAndKeepsTheNewestContactsWithinBudget() {
        for (int cap : new int[]{0, 1, 3, 12}) {
            settings = new FieldSettings(false, 1, 1, 48, 128, false, cap, 0, false, 1, 1);
            traces.clear();
            for (int i = 0; i < 100; i++) {
                add(REFLECT, new Vec3(i - 99, 0, 0), RIGHT);
            }
            Capture frame = draw(2, false);
            assertEquals(cap == 0 ? 0 : 1, frame.batches);
            assertEquals(Math.min(cap, ImpactTraces.LIMIT) * 56, frame.points.size());
            if (cap > 0) {
                assertEquals(Math.min(cap, ImpactTraces.LIMIT) - 1, frame.extent(RIGHT.reverse()), 1e-6);
            }
        }
    }

    @Test
    void returnDoesNotCrossTheViewersNearPlane() {
        field.cam.set(1.7f, 0.1f, 0);
        add(REFLECT, Vec3.ZERO, RIGHT);
        Capture result = draw(6, false);
        assertTrue(result.extent(RIGHT) > 0);
        assertTrue(result.extent(RIGHT) < 1.0);
    }

    @Test
    void noOpenSectorNoCabinAndNoCameraOrDistantOverlay() {
        add(LEAK, Vec3.ZERO, new Vec3(0, 0, 1));
        assertTrue(draw(2, false).maxAlpha > 0);
        field.sectorsActive = true;
        field.secMask = 63;
        assertEquals(0, draw(2, false).batches);
        field.sectorsActive = false;
        field.mesh.flatHull = true;
        assertEquals(0, draw(2, false).batches);
        field.mesh.flatHull = false;
        field.cam.set(0, 0, 150);
        assertEquals(0, draw(2, false).batches);
        field.cam.zero();
        assertEquals(0, draw(2, false).batches);
    }
}
