package com.en001.bulwark.client.block;

import com.en001.bulwark.content.module.MachineMotion;
import com.en001.bulwark.content.module.ThreatRelayBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;

final class RelayDishRenderer extends SafeBlockEntityRenderer<ThreatRelayBlockEntity> {
    @Override
    protected void renderSafe(ThreatRelayBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        ThreatRelayBlockEntity relay = be;
        if (be.getLevel() == null) {
            return;
        }
        float now = be.getLevel().getGameTime() + partialTicks;
        float dt = be.visualTime < 0 ? 0 : Math.max(0, Math.min(20, now - be.visualTime));
        be.visualTime = now;
        if (relay.tracking()) {
            be.visualAngle = MachineMotion.slew(be.visualAngle, relay.bearing(), MachineMotion.DISH_SLEW * dt);
        }
        CachedBuffers.partial(BlockVisualsClient.RELAY_DISH, be.getBlockState())
                .center().rotateYDegrees(be.visualAngle).uncenter()
                .light(BlockLook.lightAbove(be.getLevel(), be.getBlockPos()))
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }

    @Override
    public AABB getRenderBoundingBox(ThreatRelayBlockEntity be) {
        return new AABB(be.getBlockPos()).expandTowards(0, 0.4, 0);
    }
}
