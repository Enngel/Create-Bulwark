package com.en001.bulwark.client.block;

import com.en001.bulwark.content.link.FieldLinkBlock;
import com.en001.bulwark.content.link.FieldLinkBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public final class FieldLinkRenderer extends SmartBlockEntityRenderer<FieldLinkBlockEntity> {
    public FieldLinkRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(FieldLinkBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() != null) {
            light = BlockLook.lightToward(be.getLevel(), be.getBlockPos(), be.getBlockState().getValue(FieldLinkBlock.FACING));
        }
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
    }
}
