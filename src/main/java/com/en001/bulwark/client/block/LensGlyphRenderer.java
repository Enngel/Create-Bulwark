package com.en001.bulwark.client.block;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.shape.ShapeLensBlock;
import com.en001.bulwark.content.shape.ShapeLensBlockEntity;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShapeKind;
import com.en001.bulwark.shape.ShieldTypeDef;
import com.en001.bulwark.shape.ShieldTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

final class LensGlyphRenderer extends SafeBlockEntityRenderer<ShapeLensBlockEntity> {
    static final ResourceLocation GLYPHS = ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "textures/block/shape_glyphs.png");
    private static final float X0 = 5.5f / 16, X1 = 10.5f / 16, Y0 = 5.5f / 16, Y1 = 10.5f / 16, Z = 0.03f / 16;
    private final Quaternionf turn = new Quaternionf();

    @Override
    protected void renderSafe(ShapeLensBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        if (be.getLevel() == null || be.typeId().isEmpty()) {
            return;
        }
        ShieldTypeDef def = ShieldTypes.get(be.typeId());
        CoreStatusPayload p = BlockLook.status(be.bulwark$field());
        int glyph = glyph(p, def);
        if (glyph < 0) {
            return;
        }
        int color = p != null ? BlockLook.fieldColor(p) : BlockLook.styleColor(def != null ? def.style() : "");
        Direction facing = be.getBlockState().hasProperty(ShapeLensBlock.FACING) ? be.getBlockState().getValue(ShapeLensBlock.FACING)
                : Direction.NORTH;
        boolean glow = BlockLook.projecting(p);
        int lit = glow ? LightTexture.FULL_BRIGHT : BlockLook.lightToward(be.getLevel(), be.getBlockPos(), facing);
        VertexConsumer vc = buffer.getBuffer(glow ? RenderType.entityTranslucentEmissive(GLYPHS) : RenderType.entityTranslucent(GLYPHS));

        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(facingRotation(facing, turn));
        ms.translate(-0.5, -0.5, -0.5);
        PoseStack.Pose pose = ms.last();
        float u0 = (glyph % 3) * 5f / 16, v0 = (glyph / 3) * 5f / 16, u1 = u0 + 5f / 16, v1 = v0 + 5f / 16;
        int r = BlockLook.r(color), g = BlockLook.g(color), b = BlockLook.b(color), a = glow ? 255 : 200;
        vertex(vc, pose, X1, Y1, u0, v0, r, g, b, a, lit);
        vertex(vc, pose, X1, Y0, u0, v1, r, g, b, a, lit);
        vertex(vc, pose, X0, Y0, u1, v1, r, g, b, a, lit);
        vertex(vc, pose, X0, Y1, u1, v0, r, g, b, a, lit);
        ms.popPose();
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float u, float v, int r, int g, int b,
                               int a, int light) {
        vc.addVertex(pose, x, y, Z).setColor(r, g, b, a).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, 0, 0, -1);
    }

    static int glyph(CoreStatusPayload p, ShieldTypeDef def) {
        if (p != null && p.shapeKind() >= 0 && p.shapeKind() < ShapeKind.values().length) {
            return p.shapeKind();
        }
        if (p != null && p.has(CoreStatusPayload.FLAG_ON_SHIP)) {
            return ShapeKind.HULL.ordinal();
        }
        if (def == null) {
            return -1;
        }
        return def.ground() != null ? def.ground().ordinal() : def.ship() != null ? def.ship().ordinal() : -1;
    }

    static Quaternionf facingRotation(Direction facing, Quaternionf q) {
        int x = 0, y = 0;
        switch (facing) {
            case SOUTH -> y = 180;
            case EAST -> y = 90;
            case WEST -> y = 270;
            case UP -> x = 270;
            case DOWN -> x = 90;
            default -> {
            }
        }
        return q.identity().rotateYXZ((float) Math.toRadians(-y), (float) Math.toRadians(-x), 0f);
    }
}
