package com.en001.bulwark.client.visual;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

final class GlowType extends RenderType {
    private static final Map<ResourceLocation, RenderType> TYPES = new HashMap<>();

    private GlowType(RenderType eyes) {
        super("create_bulwark_glow", eyes.format(), eyes.mode(), eyes.bufferSize(), eyes.affectsCrumbling(), false,
                eyes::setupRenderState, eyes::clearRenderState);
    }

    static RenderType of(ResourceLocation texture) {
        return FieldStage.shadersActive() ? eyes(texture) : TYPES.computeIfAbsent(texture, t -> new GlowType(eyes(t)));
    }
}
