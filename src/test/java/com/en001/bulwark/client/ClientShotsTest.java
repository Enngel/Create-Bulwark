package com.en001.bulwark.client;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ClientShotsTest {
    private record TrackedEntity(int id) {
    }

    @Test
    void trackingRemovalAndReuseOfAnEntityIdDoNotHoldTheNextProjectile() {
        ClientShots.Holds<TrackedEntity> held = new ClientShots.Holds<>(() -> 0);
        TrackedEntity caught = new TrackedEntity(17);
        TrackedEntity next = new TrackedEntity(17);
        Vec3 contact = new Vec3(3, 64, 4);
        held.put(caught, contact);
        assertEquals(contact, held.position(caught));
        assertNull(held.position(next));
        held.remove(caught);
        assertNull(held.position(caught));
    }

    @Test
    void holdsThroughAStallAndReleasesAfterExpiryOrLogout() {
        AtomicLong clock = new AtomicLong();
        ClientShots.Holds<TrackedEntity> held = new ClientShots.Holds<>(clock::get);
        TrackedEntity first = new TrackedEntity(1);
        TrackedEntity second = new TrackedEntity(2);
        Vec3 contact = new Vec3(3, 64, 4);
        held.put(first, contact);
        clock.set(ClientShots.HOLD_NANOS - 1);
        assertEquals(contact, held.position(first));
        held.put(second, contact);
        clock.incrementAndGet();
        assertNull(held.position(first));
        assertEquals(contact, held.position(second));
        held.clear();
        assertNull(held.position(second));
    }
}
