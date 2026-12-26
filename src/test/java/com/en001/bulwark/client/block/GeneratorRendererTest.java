package com.en001.bulwark.client.block;

import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.client.block.GeneratorRenderer.Look;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldReport;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeneratorRendererTest {
    private static CoreStatusPayload status(GeneratorClass cls, CoreState state, int flags) {
        return new CoreStatusPayload(BlockPos.ZERO, (byte) state.ordinal(), 25f, 100f, 0f, 0f, 0f, 0f,
                (byte) 0, 0f, (byte) CoreStatusPayload.FLAG_POOL, (short) 0, (short) 10,
                "", -1, 1f, 1f, 1f, "", (byte) 0, new float[0], 1f, 0L, 1f, (byte) 0, (byte) flags,
                (byte) 0, new byte[0], 1f, 0f, 0f, 1f, (byte) 0, (byte) 0, 0, "", 0f, 0f,
                FieldReport.EMPTY, 8f, 16f, (byte) cls.ordinal());
    }

    @Test
    void allSixClassGeneratorsShowRealLockoutWithLitClearedAndNoModules() {
        for (GeneratorClass cls : GeneratorClass.values()) {
            assertEquals(Look.LOCKOUT, GeneratorRenderer.look(status(cls, CoreState.LOCKOUT, 0), false, cls, 0));
            assertEquals(Look.LOCKOUT, GeneratorRenderer.look(status(cls, CoreState.LOCKOUT, 0), true, cls, 0));
            assertEquals(Look.STANDBY, GeneratorRenderer.look(status(cls, CoreState.STANDBY, 0), false, cls, 0));
            assertEquals(Look.OFF, GeneratorRenderer.look(status(cls, CoreState.OFFLINE, 0), true, cls, 0));
            assertEquals(Look.OFF, GeneratorRenderer.look(status(cls, CoreState.ONLINE, 0), false, cls, 0));
            assertEquals(Look.STARTING, GeneratorRenderer.look(status(cls, CoreState.COLD_START, 0), true, cls, 0));
            assertEquals(Look.ONLINE, GeneratorRenderer.look(status(cls, CoreState.ONLINE, 0), true, cls, 0));
            assertEquals(Look.STRAINED, GeneratorRenderer.look(status(cls, CoreState.STRAINED, 0), true, cls, 0));
            assertEquals(Look.CRITICAL, GeneratorRenderer.look(status(cls, CoreState.CRITICAL, 0), true, cls, 0));
            assertEquals(Look.CRITICAL, GeneratorRenderer.look(
                    status(cls, CoreState.ONLINE, CoreStatusPayload.TYPE_FIZZLE), true, cls, 0));
        }
    }

    @Test
    void positionReuseRequiresTheRightClassForLoadedAndDistantFields() {
        for (GeneratorClass before : GeneratorClass.values()) {
            var old = status(before, CoreState.ONLINE, 0);
            for (GeneratorClass after : GeneratorClass.values()) {
                assertEquals(before == after, ClientCoreCache.matchesGenerator(old, after));
                assertEquals(before == after, ClientCoreCache.matchesGenerator(old.fromAfar(), after));
            }
        }
    }

    @Test
    void oldOrMismatchedStatusNeverDrivesTheRotor() {
        GeneratorClass cls = GeneratorClass.HULL;
        var online = status(cls, CoreState.ONLINE, 0);
        assertEquals(Look.OFF, GeneratorRenderer.look(null, false, cls, 0));
        assertEquals(Look.UNCONFIRMED, GeneratorRenderer.look(null, true, cls, 0));
        assertEquals(Look.UNCONFIRMED, GeneratorRenderer.look(online, true, GeneratorClass.BIG, 0));
        GeneratorMotion m = new GeneratorMotion();
        assertEquals(0.0, m.age(1, 100, 1));
        assertEquals(Look.ONLINE, GeneratorRenderer.look(online, true, cls, m.age(1, 220, 6001)));
        assertEquals(Look.UNCONFIRMED, GeneratorRenderer.look(online, true, cls, m.age(1, 230, 6501)));
        assertEquals(Look.ONLINE, GeneratorRenderer.look(online, true, cls, m.age(6551, 231, 6551)));
        assertEquals(0.0, m.age(6551, 5, 6551));
        assertEquals(0f, GeneratorRenderer.spinRate(Look.UNCONFIRMED, 1));
    }

    @Test
    void firstFrameAfterCullingDoesNotRefreshAnOldPacketAndPauseFreezesAnObservedOne() {
        GeneratorMotion m = new GeneratorMotion();
        assertTrue(m.age(3000, 200, 12500) > GeneratorMotion.STALE_TICKS);
        assertEquals(4.5, m.age(12500, 205, 12725));
        assertEquals(4.5, m.age(12500, 205, 90725));
        assertEquals(5.5, m.age(12500, 206, 90775));
    }

    @Test
    void warningHueSurvivesMultiplicationByTheCyanLensPaint() {
        for (boolean colorblind : new boolean[]{true, false}) {
            int tint = GeneratorRenderer.tint(Look.CRITICAL, colorblind);
            int red = 0x50 * BlockLook.r(tint) / 255;
            int green = 0xD8 * BlockLook.g(tint) / 255;
            int blue = 0xE8 * BlockLook.b(tint) / 255;
            assertTrue(red >= green && green > blue);
            assertEquals(colorblind, green > red * .8);
        }
    }

    @Test
    void steadyLightingKeepsTheStateWithoutBlinking() {
        for (Look look : Look.values()) {
            int steady = GeneratorRenderer.lamp(look, .5f, 0, true);
            int prev = GeneratorRenderer.lamp(look, .5f, 0, false);
            for (long tick = 0; tick < 104; tick++) {
                assertEquals(steady, GeneratorRenderer.lamp(look, .5f, tick, true));
                int lit = GeneratorRenderer.lamp(look, .5f, tick, false);
                assertEquals(look != Look.OFF, lit > 0);
                assertTrue(lit <= 255 && Math.abs(prev - lit) <= 8);
                prev = lit;
            }
        }
        assertTrue(GeneratorRenderer.lamp(Look.CRITICAL, .1f, 0, true) < GeneratorRenderer.lamp(Look.STRAINED, .3f, 0, true));
        assertTrue(GeneratorRenderer.lamp(Look.STRAINED, .3f, 0, true) < GeneratorRenderer.lamp(Look.ONLINE, .7f, 0, true));
        assertNotEquals(GeneratorRenderer.tint(Look.ONLINE, true), GeneratorRenderer.tint(Look.CRITICAL, true));
        assertNotEquals(GeneratorRenderer.tint(Look.CRITICAL, false), GeneratorRenderer.tint(Look.CRITICAL, true));
    }

    @Test
    void fractionalTicksSurviveLongWorldTimesAndCounterRotation() {
        double tick = 100_000_000L;
        GeneratorMotion m = new GeneratorMotion();
        for (int i = 0; i < 100; i++) m.turn(0, i, i + 1, 4, 4, true, false);
        assertEquals(360f, m.turn(359, tick, tick + .25, 4, 4, true, false));
        assertEquals(.5f, m.turn(719.5f, tick, tick + .25, 4, 4, true, false), .0001f);
        assertEquals(12f, m.turn(12, -1, tick, 4, 4, true, false));
        assertEquals(12f, m.turn(12, tick, 0, 4, 4, true, false));
        assertEquals(12f, m.turn(12, 0, tick, 4, 4, true, false));
    }

    @Test
    void inertiaIsFrameRateIndependentAndNeverCatchesUpAfterACullOrPause() {
        for (GeneratorClass cls : GeneratorClass.values()) {
            double tau = cls.coldStartTicks() * .1;
            GeneratorMotion m = new GeneratorMotion();
            float first = m.turn(0, 0, 1, 4, tau, true, false);
            float second = m.turn(first, 1, 2, 4, tau, true, false);
            assertTrue(first > 0 && second - first > first);
            assertEquals(second, new GeneratorMotion().turn(0, 0, 2, 4, tau, true, false), .00001f);
            assertEquals(second, m.turn(second, 2, 2, 4, tau, true, false));
            assertEquals(second, m.turn(second, 2, 3, 4, tau, true, true));
            float coast = m.turn(second, 3, 4, 0, tau, true, false);
            assertTrue(coast > second);
            assertTrue(m.turn(coast, 4, 5, 0, tau, true, false) - coast < coast - second);
            assertEquals(coast, m.turn(coast, 5, 6, 4, tau, false, false));
            assertEquals(coast, m.turn(coast, 6, 7, 0, tau, true, false));
        }
    }

    @Test
    void coldStartAccountsForServerTypeAndOnlyInterpolatesOneSyncWindow() {
        for (GeneratorClass cls : GeneratorClass.values()) {
            for (double spool : new double[]{.5, 1, 1.5}) {
                int ticks = (int) (spool * cls.coldStartTicks());
                assertEquals(0f, GeneratorRenderer.progress(cls, spool, ticks, 0));
                assertEquals(.5f, GeneratorRenderer.progress(cls, spool, ticks / 2, 0));
                assertEquals(1f, GeneratorRenderer.progress(cls, spool, 0, 0));
                assertEquals(GeneratorRenderer.progress(cls, spool, ticks, 10),
                        GeneratorRenderer.progress(cls, spool, ticks, 75));
            }
        }
    }

    @Test
    void generatorMotionFollowsTheField() {
        assertEquals(0f, GeneratorRenderer.integrity(Float.NaN, 5));
        assertEquals(0f, GeneratorRenderer.integrity(5, 0));
        assertEquals(1f, GeneratorRenderer.integrity(200, 150));
        assertEquals(0f, GeneratorRenderer.spinRate(Look.OFF, 1));
        assertTrue(GeneratorRenderer.spinRate(Look.STARTING, .2f) < GeneratorRenderer.spinRate(Look.STARTING, .8f));
        assertTrue(GeneratorRenderer.spinRate(Look.ONLINE, .2f) < GeneratorRenderer.spinRate(Look.ONLINE, 1));
        assertTrue(GeneratorRenderer.spinRate(Look.LOCKOUT, 1) < GeneratorRenderer.spinRate(Look.CRITICAL, 0));
        assertTrue(GeneratorRenderer.spinRate(Look.CRITICAL, .2f) < GeneratorRenderer.spinRate(Look.STRAINED, .25f));
    }

    @Test
    void everyClassHasAnItemCasingAndAllMovingParts() throws IOException {
        for (GeneratorClass cls : GeneratorClass.values()) {
            String id = cls.blockId();
            checkModel("item/" + id);
            checkModel("block/" + id);
            checkModel("block/" + id + "_core");
            checkModel("block/" + id + "_lit");
            if (cls.footprint().half() > 0) {
                checkModel("block/" + id + "_ring");
            }
        }
        checkModel("block/gigantic_shield_generator_wing");
    }

    private static void checkModel(String name) throws IOException {
        Path path = Path.of("src/main/resources/assets/create_bulwark/models", name + ".json");
        var model = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        var elements = model.getAsJsonArray("elements");
        assertFalse(elements.isEmpty(), name);
        for (var entry : elements) {
            var cube = entry.getAsJsonObject();
            assertFalse(cube.getAsJsonObject("faces").isEmpty(), name);
            for (int i = 0; i < 3; i++) {
                double lo = cube.getAsJsonArray("from").get(i).getAsDouble();
                double hi = cube.getAsJsonArray("to").get(i).getAsDouble();
                assertTrue(lo >= -16 && hi <= 32 && lo < hi, name);
            }
        }
    }
}
