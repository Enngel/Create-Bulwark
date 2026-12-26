package com.en001.bulwark.client.block;

import com.en001.bulwark.content.module.PatternProjectorBlockEntity;
import com.en001.bulwark.network.CoreStatusPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

final class ProjectorLensRenderer extends SafeBlockEntityRenderer<PatternProjectorBlockEntity> {
    @Override
    protected void renderSafe(PatternProjectorBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        PatternProjectorBlockEntity projector = be;
        if (be.getLevel() == null) {
            return;
        }
        CoreStatusPayload p = BlockLook.status(be.bulwark$field());
        int color;
        if (p != null) {
            color = BlockLook.fieldColor(p);
        } else {
            color = projector.color() >= 0 ? projector.color() : BlockLook.styleColor(projector.styleId());
        }
        boolean glow = BlockLook.projecting(p);
        CachedBuffers.partial(BlockVisualsClient.PROJECTOR_LENS, be.getBlockState())
                .color(BlockLook.r(color), BlockLook.g(color), BlockLook.b(color), 255)
                .light(glow ? LightTexture.FULL_BRIGHT : BlockLook.lightAbove(be.getLevel(), be.getBlockPos()))
                .disableDiffuse()
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
    }
}
