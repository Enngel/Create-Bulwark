package com.en001.bulwark.client.visual;

import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldPresencePayload;
import com.en001.bulwark.network.FieldReport;
import com.en001.bulwark.shape.ShapeSpec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DistantFieldsTest {
    private static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final BlockPos POS = new BlockPos(-512, 64, 1024);

    @AfterEach
    void reset() {
        DistantFields.clear();
        ShapeClient.clear();
    }

    private static FieldPresencePayload presence(CoreState state, ShapeSpec shape, boolean map) {
        CoreStatusPayload status = new CoreStatusPayload(POS, (byte) state.ordinal(), 25f, 100f, 0f, 0f, 0f, 0f,
                (byte) 0, 0f, (byte) CoreStatusPayload.FLAG_POOL, (short) 0, (short) 10,
                "", -1, 1f, 1f, 1f, "dome", (byte) shape.kind().ordinal(), shape.toArray(), 1f, 0L, 1f, (byte) 0, (byte) 0,
                (byte) 0, new byte[0], 1f, 0f, 0f, 1f, (byte) 0, (byte) 0, 0, "", 0f, 0f,
                FieldReport.EMPTY, 8f, 16f, (byte) GeneratorClass.LARGE.ordinal());
        return new FieldPresencePayload(DIM, POS, status.fromAfar(), map, false);
    }

    @Test
    void departureErasesPermissionAndReentryUsesTheNewGrantAndBounds() {
        ShapeSpec old = ShapeSpec.dome(0.5, 0.5, 0.5, 64);
        ShapeSpec resized = ShapeSpec.dome(0.5, 0.5, 0.5, 120);
        DistantFields.accept(presence(CoreState.ONLINE, old, true), 1);
        var known = DistantFields.known().iterator().next();
        assertTrue(known.onMap());
        int changes = DistantFields.changes();
        DistantFields.accept(presence(CoreState.ONLINE, resized, false), 11);
        assertNotEquals(changes, DistantFields.changes());
        assertFalse(known.onMap());
        assertEquals(resized, known.shape());
        DistantFields.accept(presence(CoreState.ONLINE, resized, true), 21);
        assertTrue(known.onMap());
        DistantFields.accept(new FieldPresencePayload(DIM, POS, null, false, false), 31);
        assertTrue(DistantFields.known().isEmpty());
        DistantFields.accept(presence(CoreState.ONLINE, old, false), 41);
        var reentered = DistantFields.known().iterator().next();
        assertFalse(reentered.onMap());
        assertEquals(old, reentered.shape());
        DistantFields.expire(10000);
        assertTrue(reentered.up(), "an unchanged active field has no time limit");
        DistantFields.accept(new FieldPresencePayload(DIM, POS, null, false, true), 10001);
        assertTrue(DistantFields.known().isEmpty());
    }

    @Test
    void aLateAnnouncementKeepsTheLoadedAnimationAfterTheLastLocalDraw() {
        FieldState local = DistantFields.adoptState(POS, GeneratorClass.LARGE);
        var online = presence(CoreState.ONLINE, ShapeSpec.dome(0.5, 0.5, 0.5, 64), true);
        DistantFields.accept(online, 1);
        DistantFields.beginPass();
        DistantFields.drawnByGenerator(POS, GeneratorClass.LARGE, local);
        assertSame(local, DistantFields.adoptState(POS, GeneratorClass.LARGE));
        DistantFields.drawnByGenerator(POS, GeneratorClass.SMALL, new FieldState());
        assertSame(local, DistantFields.adoptState(POS, GeneratorClass.LARGE));
    }

    @Test
    void unloadingLocalGeometryPreservesAnimationUntilTheDistantSubscriptionEnds() {
        var online = presence(CoreState.ONLINE, ShapeSpec.dome(0.5, 0.5, 0.5, 64), true);
        DistantFields.accept(online, 1);
        FieldState shared = DistantFields.adoptState(POS, GeneratorClass.LARGE);
        shared.mesh.update(POS, online.status());
        assertTrue(shared.mesh.count > 0);
        assertNotNull(ShapeClient.spec(POS));
        ShapeClient.forget(POS);
        assertNull(ShapeClient.spec(POS));
        assertSame(shared, DistantFields.adoptState(POS, GeneratorClass.LARGE));
        assertNotSame(shared, DistantFields.adoptState(POS, GeneratorClass.SMALL));
        shared.mesh.update(POS, online.status());
        assertNotNull(ShapeClient.spec(POS));
        DistantFields.accept(new FieldPresencePayload(DIM, POS, null, false, false), 2);
        assertNull(ShapeClient.spec(POS));
        DistantFields.accept(online, 3);
        assertNotSame(shared, DistantFields.adoptState(POS, GeneratorClass.LARGE));
    }

    @Test
    void expirationAndRespawnDiscardOnlyTheirDistantGeometry() {
        ShapeSpec dome = ShapeSpec.dome(0.5, 0.5, 0.5, 64);
        var online = presence(CoreState.ONLINE, dome, true);
        BlockPos local = POS.offset(16, 0, 0);
        MeshData localMesh = ShapeClient.mesh(local, online.status());
        DistantFields.accept(online, 1);
        DistantFields.adoptState(POS, GeneratorClass.LARGE).mesh.update(POS, online.status());
        DistantFields.accept(presence(CoreState.OFFLINE, dome, false), 20);
        DistantFields.expire(79);
        assertNotNull(ShapeClient.spec(POS), "preserve a final animation for sixty ticks");
        DistantFields.expire(80);
        assertNull(ShapeClient.spec(POS));
        assertTrue(DistantFields.known().isEmpty());
        DistantFields.accept(online, 81);
        DistantFields.adoptState(POS, GeneratorClass.LARGE).mesh.update(POS, online.status());
        DistantFields.clear();
        assertNull(ShapeClient.spec(POS));
        assertSame(localMesh, ShapeClient.mesh(local, online.status()));
    }

    @Test
    void aLateShutdownCannotAnnounceADownFieldOrRestoreItsMapPermission() {
        ShapeSpec dome = ShapeSpec.dome(0.5, 0.5, 0.5, 64);
        DistantFields.accept(presence(CoreState.LOCKOUT, dome, true), 5);
        assertTrue(DistantFields.known().isEmpty());
        DistantFields.accept(presence(CoreState.ONLINE, dome, true), 10);
        DistantFields.accept(presence(CoreState.OFFLINE, dome, false), 20);
        assertTrue(DistantFields.known().isEmpty(), "an unseen field has no animation to finish");
    }
}
