package com.en001.bulwark.client.visual;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.material.FogType;

final class FieldFog {
    private static final float MINIMUM_END = 640f;
    private final float end;

    private FieldFog(float end) {
        this.end = end;
    }

    static FieldFog pushBack(Camera camera) {
        float end = RenderSystem.getShaderFogEnd();
        FieldFog previous = new FieldFog(end);
        float terrain = Minecraft.getInstance().gameRenderer.getRenderDistance();
        if (camera.getFluidInCamera() == FogType.NONE && end >= terrain * 0.9f) {
            RenderSystem.setShaderFogEnd(Math.max(MINIMUM_END, end * 3f));
        }
        return previous;
    }

    void restore() {
        RenderSystem.setShaderFogEnd(end);
    }
}
