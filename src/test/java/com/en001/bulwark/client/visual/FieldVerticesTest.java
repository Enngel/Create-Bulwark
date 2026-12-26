package com.en001.bulwark.client.visual;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Vector3f;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class FieldVerticesTest {
    private static ByteBufferBuilder memory() {
        try {
            return new ByteBufferBuilder(1 << 20);
        } catch (Throwable t) {
            Assumptions.abort("LWJGL's native library is not available here: " + t);
            return null;
        }
    }

    private static byte[] bytes(BufferBuilder b) {
        try (MeshData mesh = b.buildOrThrow()) {
            ByteBuffer data = mesh.vertexBuffer();
            byte[] out = new byte[data.remaining()];
            data.get(out);
            return out;
        }
    }

    @Test
    void sameBytesAsTheChainedCallsWithAPose() {
        PoseStack stack = new PoseStack();
        stack.translate(-12.25, 3.5, -40.0);
        stack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(37));
        stack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-11));
        stack.scale(1.5f, 0.75f, 2.0f);
        PoseStack.Pose pose = stack.last();
        BufferBuilder before = new BufferBuilder(memory(), VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        BufferBuilder after = new BufferBuilder(memory(), VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        Random random = new Random(7);
        Vector3f p = new Vector3f(), n = new Vector3f();
        for (int i = 0; i < 4000; i++) {
            float x = random.nextFloat() * 60 - 30, y = random.nextFloat() * 60 - 30, z = random.nextFloat() * 60 - 30;
            int r = random.nextInt(256), g = random.nextInt(256), b = random.nextInt(256), a = random.nextInt(256);
            float u = random.nextFloat() * 40 - 20, v = random.nextFloat() * 40 - 20;
            Vector3f dir = new Vector3f(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).normalize();
            RenderCostBench.writeChained(before, pose, x, y, z, r, g, b, a, u, v, dir.x, dir.y, dir.z);
            FieldVertices.write(after, pose, p, n, x, y, z, r, g, b, a, u, v, dir.x, dir.y, dir.z);
        }
        assertArrayEquals(bytes(before), bytes(after));
    }
}
