package com.en001.bulwark.client.block;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.content.module.BulwarkModuleBlock;
import com.en001.bulwark.content.module.BulwarkModuleBlockEntity;
import com.en001.bulwark.content.module.FlywheelCapacitorBlock;
import com.en001.bulwark.content.module.IntegrityMatrixBlock;
import com.en001.bulwark.content.module.MachineMotion;
import com.en001.bulwark.content.module.ModuleFx;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

final class ModuleRenderer extends SafeBlockEntityRenderer<BulwarkModuleBlockEntity> {
    private static final ModuleFx.MatrixOverlay OVERLAY = new ModuleFx.MatrixOverlay(5);
    private static final float EPS = 0.02f / 16f;

    @Override
    protected void renderSafe(BulwarkModuleBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        BlockState state = be.getBlockState();
        if (be.getLevel() == null) {
            return;
        }
        if (state.getBlock() instanceof FlywheelCapacitorBlock) {
            ring(be, state, partialTicks, ms, buffer, light);
        } else if (state.getBlock() instanceof IntegrityMatrixBlock && state.hasProperty(IntegrityMatrixBlock.BARS)) {
            matrix(be, state, partialTicks, ms, buffer);
        } else if (state.getBlock() instanceof BulwarkModuleBlock m && m.type() == ModuleType.RADIATOR_FINS) {
            shutters(be, state, partialTicks, ms, buffer, light);
        } else if (state.getBlock() instanceof BulwarkModuleBlock m && m.type() == ModuleType.OVERCHARGE_COIL) {
            MachineLights.overcharge(be, state, ms, buffer, light);
        } else if (state.getBlock() instanceof BulwarkModuleBlock m && m.type() == ModuleType.LIGHTNING_COLLECTOR) {
            MachineLights.collector(be, state, partialTicks, ms, buffer, light);
        }
    }

    private static void shutters(BulwarkModuleBlockEntity be, BlockState state, float partialTicks, PoseStack ms,
                                 MultiBufferSource buffer, int ownLight) {
        float now = be.getLevel().getGameTime() + partialTicks;
        float dt = be.visualTime < 0 ? 0 : Math.max(0, Math.min(20, now - be.visualTime));
        if (be.visualTime < 0) {
            be.visualAngle = MachineMotion.SHUTTER_CLOSED;
        }
        be.visualTime = now;
        BlockPos core = be.bulwark$field();
        CoreStatusPayload p = core == null ? null : ClientCoreCache.get(core);
        float reactor = p == null ? (float) com.en001.bulwark.content.reactor.ReactorLookup.finsOpen(be.getLevel(), be.getBlockPos()) : 0;
        float target = reactor > 0 ? net.minecraft.util.Mth.lerp(reactor, MachineMotion.SHUTTER_CLOSED, MachineMotion.shutterAngle(true, 4))
                : MachineMotion.shutterAngle(p != null && CoreState.byId(p.state()).projecting(), p == null ? 0 : p.band());
        if (BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false) || !near(be.getBlockPos())) {
            be.visualAngle = target;
        } else {
            be.visualAngle = MachineMotion.spin(be.visualAngle - MachineMotion.SHUTTER_CLOSED,
                    target - MachineMotion.SHUTTER_CLOSED, dt) + MachineMotion.SHUTTER_CLOSED;
        }
        int light = BlockLook.sideLight(be.getLevel(), be.getBlockPos(), ownLight);
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        float hinge = MachineMotion.SHUTTER_HINGE / 16;
        for (int side = 0; side < 2; side++) {
            for (float row : MachineMotion.SHUTTER_ROWS) {
                CachedBuffers.partial(BlockVisualsClient.RADIATOR_LOUVRE, state)
                        .center().rotateYDegrees(180f * side).uncenter()
                        .translate(hinge, row / 16, 0.5f)
                        .rotateZDegrees(-be.visualAngle)
                        .translate(-hinge, 0, -0.5f)
                        .light(light)
                        .renderInto(ms, vc);
            }
        }
        float glow = reactor > 0 ? reactor : MachineMotion.coilGlow(p != null && CoreState.byId(p.state()).projecting(), p == null ? 0 : p.band());
        if (glow > 0.01f) {
            int c = (int) (255 * glow);
            CachedBuffers.partial(BlockVisualsClient.RADIATOR_COIL_HOT, state)
                    .color(c, c, c, 255)
                    .light(LightTexture.FULL_BRIGHT)
                    .disableDiffuse()
                    .renderInto(ms, buffer.getBuffer(RenderType.solid()));
        }
    }

    private static void ring(BulwarkModuleBlockEntity be, BlockState state, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                             int light) {
        float now = be.getLevel().getGameTime() + partialTicks;
        float dt = be.visualTime < 0 ? 0 : Math.max(0, Math.min(20, now - be.visualTime));
        be.visualTime = now;
        float dir = state.hasProperty(FlywheelCapacitorBlock.REVERSED) && state.getValue(FlywheelCapacitorBlock.REVERSED) ? -1f : 1f;
        float target = dir * state.getValue(FlywheelCapacitorBlock.CHARGE) * MachineMotion.RING_SPEED_PER_LEVEL;
        if (BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false) || !near(be.getBlockPos())) {
            target = 0f;
        }
        be.visualSpeed = MachineMotion.spin(be.visualSpeed, target, dt);
        be.visualAngle = (be.visualAngle + be.visualSpeed * dt) % 360f;

        CachedBuffers.partial(BlockVisualsClient.FLYWHEEL_RING, state)
                .center().rotateYDegrees(be.visualAngle).uncenter()
                .light(BlockLook.sideLight(be.getLevel(), be.getBlockPos(), light))
                .renderInto(ms, buffer.getBuffer(RenderType.solid()));
    }

    private static void matrix(BulwarkModuleBlockEntity be, BlockState state, float partialTicks, PoseStack ms, MultiBufferSource buffer) {
        BlockPos core = be.bulwark$field();
        if (core == null || !near(be.getBlockPos())) {
            return;
        }
        CoreStatusPayload p = ClientCoreCache.get(core);
        ModuleReactions.Core r = ModuleReactions.of(core);
        float now = be.getLevel().getGameTime() + partialTicks;
        boolean fizzle = p != null && p.hasType(CoreStatusPayload.TYPE_FIZZLE);
        boolean spent = p != null && p.hasType(CoreStatusPayload.TYPE_LAYERED) && p.hasType(CoreStatusPayload.TYPE_OUTER_SPENT);
        ModuleFx.matrix(state.getValue(IntegrityMatrixBlock.BARS), r.hitAt, r.collapseAt, r.onlineAt,
                r.charging(p, System.currentTimeMillis()), fizzle, spent, now,
                BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false),
                BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_FLASHING, false), OVERLAY);
        if (!OVERLAY.any()) {
            return;
        }
        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        PoseStack.Pose pose = ms.last();
        MatrixShape shape = MatrixShape.current();
        for (int i = 0; i < OVERLAY.slot.length; i++) {
            float a = OVERLAY.slot[i];
            if (a > 0.01f) {
                float y0 = shape.barY(i) / 16f, y1 = y0 + shape.barHeight / 16f;
                ring(vc, pose, shape.barMin / 16f, y0, shape.barMax / 16f, y1, OVERLAY.rgb[i], a);
            }
        }
        if (OVERLAY.crystal > 0.01f) {
            ms.pushPose();
            ms.translate(0.5f, 0f, 0.5f);
            ms.mulPose(Axis.YP.rotationDegrees(45f));
            ms.translate(-0.5f, 0f, -0.5f);
            box(vc, ms.last(), 6 / 16f, 14 / 16f, 10 / 16f, 16 / 16f, OVERLAY.crystalRgb, OVERLAY.crystal);
            ms.popPose();
        }
    }

    static boolean near(BlockPos pos) {
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double d = BulwarkClientConfig.i(BulwarkClientConfig.BLOCK_ANIMATION_DISTANCE, 40);
        return cam.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= d * d;
    }

    private static void ring(VertexConsumer vc, PoseStack.Pose pose, float m, float y0, float mx, float y1, int rgb, float a) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255, al = (int) (Math.min(1f, a) * 255);
        float lo = m - EPS, hi = mx + EPS;
        quad(vc, pose, mx, y0, lo, m, y0, lo, m, y1, lo, mx, y1, lo, r, g, b, al);
        quad(vc, pose, m, y0, hi, mx, y0, hi, mx, y1, hi, m, y1, hi, r, g, b, al);
        quad(vc, pose, lo, y0, m, lo, y0, mx, lo, y1, mx, lo, y1, m, r, g, b, al);
        quad(vc, pose, hi, y0, mx, hi, y0, m, hi, y1, m, hi, y1, mx, r, g, b, al);
    }

    private static void box(VertexConsumer vc, PoseStack.Pose pose, float m, float y0, float mx, float y1, int rgb, float a) {
        ring(vc, pose, m, y0, mx, y1, rgb, a);
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255, al = (int) (Math.min(1f, a) * 255);
        float lo = m - EPS, hi = mx + EPS, top = y1 + EPS;
        quad(vc, pose, lo, top, lo, lo, top, hi, hi, top, hi, hi, top, lo, r, g, b, al);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3, int r, int g, int b, int a) {
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a);
    }
}
