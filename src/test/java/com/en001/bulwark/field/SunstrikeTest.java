package com.en001.bulwark.field;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SunstrikeTest {
    @Test
    void theStrikeFallsStraightDownFromAboveTheWorld() {
        Vec3[] r = Sunstrike.skyRay(10.5, 64, -3.5, 320);
        assertEquals(10.5, r[0].x, 1e-9);
        assertEquals(-3.5, r[0].z, 1e-9);
        assertEquals(r[0].x, r[1].x, 1e-9);
        assertEquals(r[0].z, r[1].z, 1e-9);
        assertTrue(r[0].y >= 336, "starts above the build limit");
        assertEquals(63.5, r[1].y, 1e-9, "ends just under where it lands");
    }

    @Test
    void aStrikeHighUpStillStartsWellAboveIt() {
        Vec3[] r = Sunstrike.skyRay(0, 400, 0, 320);
        assertTrue(r[0].y >= 464);
    }
}
