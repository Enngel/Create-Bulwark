package com.en001.bulwark.client.block;

import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WardPlateLeadTest {
    @Test
    void everyQuarterTurnPointsAtItsBus() {
        for (Direction front : Direction.values()) {
            Quaternionf turn = new Quaternionf();
            if (front.getAxis().isHorizontal()) {
                turn.rotateY((float) Math.toRadians(180f - front.toYRot()));
            } else {
                turn.rotateX((float) Math.toRadians(front == Direction.UP ? 90f : -90f));
            }
            assertEquals(front, toward(new Quaternionf(turn), Direction.NORTH), "front " + front);
            for (int quarter = 0; quarter < 4; quarter++) {
                Quaternionf q = new Quaternionf(turn).rotateZ((float) Math.toRadians(-90f * quarter));
                assertEquals(toward(q, Direction.WEST), WardPlateRenderer.side(front, quarter), front + " quarter " + quarter);
            }
        }
    }

    private static Direction toward(Quaternionf q, Direction model) {
        Vector3f v = q.transform(new Vector3f(model.getStepX(), model.getStepY(), model.getStepZ()));
        return Direction.getNearest(v.x, v.y, v.z);
    }
}
