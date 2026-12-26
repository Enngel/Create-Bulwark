package com.en001.bulwark.client.block;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.content.service.MeterRules;
import com.en001.bulwark.content.service.ServiceMeterBlock;
import com.en001.bulwark.content.service.ServiceMeterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class ServiceMeterRenderer extends SafeBlockEntityRenderer<ServiceMeterBlockEntity> {
    private static final int IDLE = 0x3A3F45, WAITING = 0xFFBF33, RUNNING = 0x66E07A, ENDING = 0xFF5933;
    static final float HAND_X = 10, HAND_Y = 8, FLAG_Y = 11.5f, FLAG_Z = 5;

    ServiceMeterRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(ServiceMeterBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction front = state.getValue(ServiceMeterBlock.FACING);
        boolean still = BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false);
        float pace = still ? 1f : Math.min(1f, 0.25f * Minecraft.getInstance().getTimer().getRealtimeDeltaTicks());
        be.hand += (MeterRules.hand(be.left(), be.full()) - be.hand) * pace;
        be.flag += ((be.runs() ? 1f : 0f) - be.flag) * pace;
        place(CachedBuffers.partial(BlockVisualsClient.METER_HAND, state), front)
                .translate(HAND_X / 16f, HAND_Y / 16f, 0).rotateZDegrees(240f * be.hand - 120f).translate(-HAND_X / 16f, -HAND_Y / 16f, 0)
                .light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        place(CachedBuffers.partial(BlockVisualsClient.METER_FLAG, state), front)
                .translate(0, FLAG_Y / 16f, FLAG_Z / 16f).rotateXDegrees(-90f * be.flag).translate(0, -FLAG_Y / 16f, -FLAG_Z / 16f)
                .light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        int lamp = be.left() <= 0 ? IDLE : !be.runs() ? WAITING : be.left() <= MeterRules.WARNING ? ENDING : RUNNING;
        place(CachedBuffers.partial(BlockVisualsClient.METER_LAMP, state), front)
                .color(lamp).light(be.left() <= 0 ? light : LightTexture.FULL_BRIGHT).disableDiffuse()
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }

    private static SuperByteBuffer place(SuperByteBuffer b, Direction front) {
        return b.center().rotateYDegrees(180f - front.toYRot()).uncenter();
    }
}
