package com.en001.bulwark.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CoreStatusPayloadTest {
    @Test
    void streamCodecRoundTripsFieldsAcrossTheWholePayload() {
        CoreStatusPayload expected = new CoreStatusPayload(
                new BlockPos(12, 34, -56), (byte) 2, 123.5f, 900.25f, 17.5f, 24.5f, -3.5f, 88.25f,
                (byte) 4, 0.65f, (byte) 9, (short) 11, (short) 13, "create_bulwark:kinetic_barrier", 0x123456,
                0.75f, 1.25f, 1.5f, "create_bulwark:layered_shell", (byte) 3, new float[]{0.1f, 0.2f, 0.3f},
                0.8f, 987654321L, 1.75f, (byte) 5, (byte) 7, (byte) 19, new byte[]{1, 2, 3, 4, 5, 6},
                2.25f, 33.5f, 29.5f, 0.875f, (byte) 6, (byte) 10, 12345, "a,b,c,d,e,f", 456.5f, 789.5f,
                new FieldReport((short) 4, (short) 24, FieldReport.TYPE_BY_CARD, true,
                        List.of(new FieldReport.Ignored((byte) 2, FieldReport.OVER_LIMIT, new BlockPos(1, 2, 3))),
                        FieldReport.COLLAPSE_PULSE, 12.5f, 33.5f, 3, 1000, 1.25f, 1.1f, 0.8f, 0.9f, 1.5f),
                17.5f, 50.0f);
        ByteBuf raw = Unpooled.buffer();
        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(raw, RegistryAccess.EMPTY);
            CoreStatusPayload.STREAM_CODEC.encode(buffer, expected);
            CoreStatusPayload actual = CoreStatusPayload.STREAM_CODEC.decode(buffer);

            assertEquals(expected.pos(), actual.pos());
            assertEquals(expected.state(), actual.state());
            assertEquals(expected.integrity(), actual.integrity());
            assertEquals(expected.fcNetPerSecond(), actual.fcNetPerSecond());
            assertEquals(expected.style(), actual.style());
            assertEquals(expected.styleColor(), actual.styleColor());
            assertEquals(expected.shapeType(), actual.shapeType());
            assertEquals(expected.shapeInUse(), actual.shapeInUse());
            assertArrayEquals(expected.shapeParams(), actual.shapeParams());
            assertEquals(expected.shapeVersion(), actual.shapeVersion());
            assertArrayEquals(expected.sectorFill(), actual.sectorFill());
            assertEquals(expected.power(), actual.power());
            assertEquals(expected.energyFunded(), actual.energyFunded());
            assertEquals(expected.passExtras(), actual.passExtras());
            assertEquals(expected.sectorStyles(), actual.sectorStyles());
            assertEquals(expected.feStored(), actual.feStored());
            assertEquals(expected.feCapacity(), actual.feCapacity());
            assertEquals(expected.report(), actual.report());
            assertEquals(expected.baseSize(), actual.baseSize());
            assertEquals(expected.maxBaseSize(), actual.maxBaseSize());
        } finally {
            raw.release();
        }
    }

    @Test
    void withoutACardTheGeneratorsOwnShapeIsNamed() {
        assertEquals("create_bulwark:dome", com.en001.bulwark.shape.ShapeServer.typeInUse("", false));
        assertEquals("create_bulwark:hull_skin", com.en001.bulwark.shape.ShapeServer.typeInUse("", true));
        assertEquals("create_bulwark:bubble", com.en001.bulwark.shape.ShapeServer.typeInUse("create_bulwark:bubble", true));
    }
}
