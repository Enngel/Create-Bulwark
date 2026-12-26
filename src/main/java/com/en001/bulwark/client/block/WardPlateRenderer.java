package com.en001.bulwark.client.block;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.content.bus.FieldBusBlock;
import com.en001.bulwark.content.energy.WardPlateBlock;
import com.en001.bulwark.content.energy.WardPlateBlockEntity;
import com.en001.bulwark.network.FieldReport;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;

final class WardPlateRenderer extends SafeBlockEntityRenderer<WardPlateBlockEntity> {
    private static final int IDLE = 0x1C2A33, CHARGING = 0xFFBF33, READY = 0x5ED9FF, LAST_STAND = 0xFF5933, BURNING = 0xFF994D;
    private static final float FOOT = 5f / 16f;

    WardPlateRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(WardPlateBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        BlockState state = be.getBlockState();
        Direction front = state.getValue(WardPlateBlock.FACING);
        FieldReport.Ward w = be.ward();
        boolean on = w != null && w.present();
        float goal = on ? w.fill() : 0;
        be.shown += BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false) ? goal - be.shown
                : (goal - be.shown) * Math.min(1f, 0.2f * Minecraft.getInstance().getTimer().getRealtimeDeltaTicks());
        SuperByteBuffer chevron = place(CachedBuffers.partial(BlockVisualsClient.WARD_GLOW, state), front, 0);
        if (on) {
            chevron.color(w.holding() ? LAST_STAND : w.fill() >= 0.5f ? READY : CHARGING).light(LightTexture.FULL_BRIGHT).disableDiffuse();
        } else {
            chevron.color(IDLE).light(light);
        }
        chevron.renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        if (be.shown > 0.01f) {
            place(CachedBuffers.partial(BlockVisualsClient.WARD_FILL, state), front, 0)
                    .translate(0, FOOT, 0).scale(1, Math.min(1, be.shown), 1).translate(0, -FOOT, 0)
                    .color(on && w.holding() ? BURNING : READY).light(LightTexture.FULL_BRIGHT).disableDiffuse()
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        }
        leads(be, state, front, ms, buffer, light);
    }

    private static void leads(WardPlateBlockEntity be, BlockState state, Direction front, PoseStack ms, MultiBufferSource buffer, int light) {
        if (be.getLevel() == null) {
            return;
        }
        VertexConsumer vc = buffer.getBuffer(RenderType.cutout());
        if (busFrom(be, front)) {
            place(CachedBuffers.partial(BlockVisualsClient.WARD_LEAD, state), front, 0).light(light).renderInto(ms, vc);
        }
        for (int quarter = 0; quarter < 4; quarter++) {
            if (busFrom(be, side(front, quarter))) {
                place(CachedBuffers.partial(BlockVisualsClient.WARD_LEAD_SIDE, state), front, -90f * quarter).light(light).renderInto(ms, vc);
            }
        }
    }

    private static boolean busFrom(WardPlateBlockEntity be, Direction dir) {
        BlockState bus = be.getLevel().getBlockState(be.getBlockPos().relative(dir));
        return bus.getBlock() instanceof FieldBusBlock && bus.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir.getOpposite()));
    }

    static Direction side(Direction front, int quarter) {
        boolean upright = front.getAxis().isHorizontal();
        Direction west = upright ? front.getCounterClockWise() : Direction.WEST;
        Direction top = upright ? Direction.UP : front == Direction.UP ? Direction.SOUTH : Direction.NORTH;
        Direction d = quarter % 2 == 0 ? west : top;
        return quarter < 2 ? d : d.getOpposite();
    }

    private static SuperByteBuffer place(SuperByteBuffer b, Direction front, float roll) {
        b.center();
        if (front.getAxis().isHorizontal()) {
            b.rotateYDegrees(180f - front.toYRot());
        } else {
            b.rotateXDegrees(front == Direction.UP ? 90f : -90f);
        }
        if (roll != 0) {
            b.rotateZDegrees(roll);
        }
        return b.uncenter();
    }
}
