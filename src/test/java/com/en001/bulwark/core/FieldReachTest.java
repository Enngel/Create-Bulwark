package com.en001.bulwark.core;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FieldReachTest {
    @Test
    void duplicateRequestsCannotBroadcastOrStarveTheOtherPlayer() {
        StatusDelivery.Requests first = new StatusDelivery.Requests();
        StatusDelivery.Requests second = new StatusDelivery.Requests();
        BlockPos table = new BlockPos(4, 17, -2);
        assertTrue(first.admit(16, table));
        assertFalse(first.admit(16, new BlockPos(4, 17, -2)));
        assertTrue(first.admit(16, table.above()));
        assertTrue(first.admit(16, table.north()));
        assertTrue(first.admit(16, table.south()));
        assertFalse(first.admit(16, table.below()));
        assertTrue(second.admit(16, table));
        assertTrue(first.admit(17, table));
    }

    @Test
    void compareProjectedWorldCoordinatesAndIncludeTheBoundary() {
        Vec3 player = new Vec3(200.5, 65.5, -433.5);
        assertTrue(FieldAccessService.within(player, player.add(0, -8, 0), 8));
        assertTrue(FieldAccessService.within(player, player.add(3, 4, 5), 8));
        assertFalse(FieldAccessService.within(player, player.add(8, 0, 0.01), 8));
        assertFalse(FieldAccessService.within(player, player.add(1_000_000, 0, 0), 64));
        assertFalse(FieldAccessService.within(player, player, -8));
        assertFalse(FieldAccessService.within(player, player.add(0, Double.NaN, 0), 8));
    }
}
