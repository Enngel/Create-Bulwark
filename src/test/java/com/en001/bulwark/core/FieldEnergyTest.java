package com.en001.bulwark.core;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FieldEnergyTest {
    private static CoreAssembly generator() {
        CoreAssembly field = new CoreAssembly();
        field.bindClass(GeneratorClass.SMALL);
        return field;
    }

    @Test
    void cachedBusTracksTheLiveRouteAndSharesBodyIntake() {
        AtomicLong time = new AtomicLong(100);
        AtomicReference<CoreAssembly> route = new AtomicReference<>();
        var cable = FieldEnergy.storage(time::get, route::get, null);
        assertFalse(cable.canReceive());
        assertEquals(0, cable.getMaxEnergyStored());

        CoreAssembly first = generator();
        route.set(first);
        int limit = first.maxEnergyInput();
        assertEquals(11, first.acceptFe(11, false, true, time.get()));
        assertEquals(limit - 11, cable.receiveEnergy(limit, true));
        assertEquals(11, cable.getEnergyStored());
        assertTrue(cable.canReceive());
        assertEquals(limit - 11, cable.receiveEnergy(limit, false));
        assertFalse(cable.canReceive());
        assertFalse(cable.canExtract());
        assertEquals(0, cable.extractEnergy(1, false));

        time.incrementAndGet();
        route.set(null);
        assertFalse(cable.canReceive());
        assertEquals(0, cable.getEnergyStored());
        assertEquals(0, cable.receiveEnergy(limit, false));
        CoreAssembly second = generator();
        route.set(second);
        assertEquals(17, cable.receiveEnergy(17, false));
        assertEquals(17, second.feStored());
        assertEquals(limit, first.feStored());
    }

    @Test
    void cachedPortKeepsItsOwnLimitAcrossReassignmentAndSimulation() {
        CoreAssembly first = generator();
        first.acceptFe(first.maxEnergyInput(), false, true, 1);
        AtomicReference<CoreAssembly> route = new AtomicReference<>(first);
        FieldEnergy.Rate rate = new FieldEnergy.Rate() {
            int left = 25;

            public int left(long gameTime) {
                return left;
            }

            public void took(int amount, long gameTime) {
                left -= amount;
            }
        };
        var cable = FieldEnergy.storage(() -> 1, route::get, rate);
        assertTrue(cable.canReceive());
        assertEquals(25, cable.receiveEnergy(30, true));
        assertEquals(10, cable.receiveEnergy(10, false));
        route.set(null);
        assertEquals(0, cable.receiveEnergy(10, true));
        route.set(generator());
        assertEquals(15, cable.receiveEnergy(30, false));
        assertFalse(cable.canReceive());
        assertEquals(15, cable.getEnergyStored());
        assertEquals(first.maxEnergyInput() + 10, first.feStored());
        assertFalse(first.ownsPortClaim(Long.MIN_VALUE));
        assertFalse(first.ownsPortClaim(0), "saved addresses cannot receive before a live scan");
    }
}
