package com.en001.bulwark.client.block;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.content.energy.EmergencyRackBlock;
import com.en001.bulwark.content.energy.EmergencyRackBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;

final class EmergencyRackRenderer extends SmartBlockEntityRenderer<EmergencyRackBlockEntity> {
    static final float STEP = 4f, COLUMN_FOOT = 6f;
    private static final int READY = 0x7DE3FF, FILLING = 0xFFB347;
    private static final float KICK_TICKS = 12f;

    EmergencyRackRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(EmergencyRackBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        BlockState state = be.getBlockState();
        float turn = 180f - state.getValue(EmergencyRackBlock.FACING).toYRot();
        long now = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        boolean calm = BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false);
        boolean noFlash = BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_FLASHING, false);
        for (int i = 0; i < EmergencyRackBlockEntity.SLOTS; i++) {
            if (!be.has(i)) {
                be.shown[i] = 0;
                continue;
            }
            float fill = be.fill(i);
            be.shown[i] += (fill - be.shown[i]) * (fill < be.shown[i] ? 0.25f : 0.08f);
            float age = now - be.firedAt[i] + partialTicks;
            float kick = age >= 0 && age < KICK_TICKS ? 1f - age / KICK_TICKS : 0f;
            float lift = calm ? 0f : kick * (float) Math.abs(Math.sin(age * 0.9f)) * 1.2f;
            place(CachedBuffers.partial(BlockVisualsClient.RACK_CELL, state), turn, i, lift)
                    .light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
            float height = Math.max(be.shown[i], noFlash ? 0f : kick);
            if (height > 0.02f) {
                int rgb = kick > 0 && !noFlash ? 0xFFFFFF : fill >= 0.999f ? READY : FILLING;
                place(CachedBuffers.partial(BlockVisualsClient.RACK_CHARGE, state), turn, i, lift)
                        .translate(0, COLUMN_FOOT / 16f, 0).scale(1f, height, 1f).translate(0, -COLUMN_FOOT / 16f, 0)
                        .color(rgb).light(LightTexture.FULL_BRIGHT).disableDiffuse()
                        .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
            }
        }
    }

    private static SuperByteBuffer place(SuperByteBuffer b, float turn, int slot, float lift) {
        return b.center().rotateYDegrees(turn).uncenter().translate(slot * STEP / 16f, lift / 16f, 0);
    }
}
