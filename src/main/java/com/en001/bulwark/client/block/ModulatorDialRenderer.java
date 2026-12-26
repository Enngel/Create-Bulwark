package com.en001.bulwark.client.block;

import com.en001.bulwark.content.module.FrequencyModulatorBlockEntity;
import com.en001.bulwark.content.module.MachineMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

final class ModulatorDialRenderer extends SafeBlockEntityRenderer<FrequencyModulatorBlockEntity> {
    private static final float AX = 4.5f / 16, BX = 11.5f / 16, CZ = 0.5f;

    @Override
    protected void renderSafe(FrequencyModulatorBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        float now = be.getLevel().getGameTime() + partialTicks;
        float dt = be.visualTime < 0 ? 1000 : Math.max(0, Math.min(20, now - be.visualTime));
        be.visualTime = now;
        be.visualAngle = MachineMotion.slew(be.visualAngle, MachineMotion.dialAngle(be.dialDetent(true)), MachineMotion.DIAL_SLEW * dt);
        be.visualAngle2 = MachineMotion.slew(be.visualAngle2, MachineMotion.dialAngle(be.dialDetent(false)), MachineMotion.DIAL_SLEW * dt);

        int lit = BlockLook.lightAbove(be.getLevel(), be.getBlockPos());
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        CachedBuffers.partial(BlockVisualsClient.MODULATOR_DIAL, be.getBlockState())
                .translate(AX, 0, CZ).rotateYDegrees(be.visualAngle).translate(-AX, 0, -CZ)
                .light(lit)
                .renderInto(ms, vc);
        CachedBuffers.partial(BlockVisualsClient.MODULATOR_DIAL, be.getBlockState())
                .translate(BX, 0, CZ).rotateYDegrees(be.visualAngle2).translate(-AX, 0, -CZ)
                .light(lit)
                .renderInto(ms, vc);
        boolean up = BlockLook.projecting(BlockLook.status(be.bulwark$field()));
        float target = MachineMotion.needleFraction(be.dialDetent(true), be.dialDetent(false));
        be.visualSpeed += (target - be.visualSpeed) * Math.min(1f, dt * 0.15f);
        CachedBuffers.partial(BlockVisualsClient.MODULATOR_NEEDLE, be.getBlockState())
                .translate(be.visualSpeed * MachineMotion.NEEDLE_TRAVEL / 16, 0, 0)
                .light(up ? LightTexture.FULL_BRIGHT : lit)
                .renderInto(ms, vc);
        if (up) {
            CachedBuffers.partial(BlockVisualsClient.MODULATOR_SCREEN, be.getBlockState())
                    .light(LightTexture.FULL_BRIGHT)
                    .disableDiffuse()
                    .renderInto(ms, buffer.getBuffer(RenderType.solid()));
        }
    }
}
