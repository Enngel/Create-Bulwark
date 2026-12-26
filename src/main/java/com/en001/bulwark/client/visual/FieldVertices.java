package com.en001.bulwark.client.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import org.joml.Vector3f;

final class FieldVertices {
    private FieldVertices() {
    }

    static void write(VertexConsumer vc, PoseStack.Pose pose, Vector3f position, Vector3f normal, float x, float y, float z,
                      int r, int g, int b, int a, float u, float v, float nx, float ny, float nz) {
        pose.pose().transformPosition(x, y, z, position);
        pose.transformNormal(nx, ny, nz, normal);
        vc.addVertex(position.x, position.y, position.z, FastColor.ARGB32.color(a & 255, r & 255, g & 255, b & 255), u, v,
                OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, normal.x, normal.y, normal.z);
    }
}
