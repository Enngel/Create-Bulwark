package com.en001.bulwark.shape;

import com.en001.bulwark.core.FieldConfig;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ShieldOffsetTest {
    private static final double[] SOUTH = {0, 0, 1};

    @Test
    void aMovedShapeKeepsItsAreaAndRebuildsItsMesh() {
        ShapeSpec dome = ShapeFit.ground(ShapeKind.DOME, 8, SOUTH, Math.toRadians(60), 0.6);
        ShapeSpec moved = dome.translated(3, -2, 10);
        assertEquals(dome.area(), moved.area(), 1e-9, "the offset changes neither the area nor the FE upkeep");
        assertNotEquals(dome.key(), moved.key(), "the mesh key changes, so render and collision rebuild");
        double[] b0 = dome.bounds(), b1 = moved.bounds();
        assertEquals(b0[0] + 3, b1[0], 1e-9);
        assertEquals(b0[1] - 2, b1[1], 1e-9);
        assertEquals(b0[5] + 10, b1[5], 1e-9);
        assertSame(dome, dome.translated(0, 0, 0));
        ShapeSpec hull = ShapeSpec.hull();
        assertSame(hull, hull.translated(5, 5, 5), "the base mod's hull is never moved");
    }

    @Test
    void theCentreTheSectorsUseMovesWithIt() {
        ShapeSpec s = ShapeFit.ground(ShapeKind.SPHERE, 6, SOUTH, Math.toRadians(60), 0.6).translated(0, 0, 10);
        double[] b = s.bounds();
        assertEquals(10.5, (b[2] + b[5]) / 2, 1e-9, "fieldCentre() reads these bounds: the sectors follow the shield");
    }

    @Test
    void clampedToTenBlocksAndNanSafe() {
        assertEquals(10, ShieldOffset.clamp(25));
        assertEquals(-10, ShieldOffset.clamp(-11.4));
        assertEquals(3, ShieldOffset.clamp(2.6));
        assertEquals(0, ShieldOffset.clamp(Double.NaN));
    }

    @Test
    void vehiclesAndTheHullNeverTakeIt() {
        int[] saved = {4, 0, -4};
        assertArrayEquals(saved, ShieldOffset.effective(saved, false, ShapeKind.DOME));
        assertArrayEquals(ShieldOffset.ZERO, ShieldOffset.effective(saved, true, ShapeKind.SPHERE), "on a ship: kept but 0 in effect");
        assertArrayEquals(ShieldOffset.ZERO, ShieldOffset.effective(saved, false, ShapeKind.HULL));
        assertEquals("vehicle", ShieldOffset.lockReason(true, ShapeKind.DOME));
        assertEquals("hull", ShieldOffset.lockReason(false, ShapeKind.HULL));
        assertNull(ShieldOffset.lockReason(false, ShapeKind.DOME));
    }

    @Test
    void savedWithTheFieldAndAbsentMeansZero() {
        FieldConfig c = new FieldConfig();
        c.setOffset(2, 30, -7);
        CompoundTag t = new CompoundTag();
        c.save(t);
        assertArrayEquals(new int[]{2, 10, -7}, FieldConfig.load(t).offset());
        CompoundTag none = new CompoundTag();
        new FieldConfig().save(none);
        assertArrayEquals(new int[]{0, 0, 0}, FieldConfig.load(none).offset());
        assertEquals(false, c.setOffset(2, 10, -7), "no change");
    }
}
