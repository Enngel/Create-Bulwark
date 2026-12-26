package com.en001.bulwark.client.block;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.architect.ArchitectTableBlockEntity;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShapeKind;
import com.en001.bulwark.shape.ShapeSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

final class HologramRenderer extends SafeBlockEntityRenderer<ArchitectTableBlockEntity> {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "textures/block/status_lamp.png");
    private static final double LIVE_RANGE_SQR = 40 * 40;
    private static final float TURN = 0.6f;
    private static final float V0 = 12.05f / 16, V1 = 15.95f / 16, U = 4.5f / 16;

    private record Entry(long key, HologramFit fit) {
    }

    private final Map<ArchitectTableBlockEntity, Entry> meshes = new WeakHashMap<>();
    private final Quaternionf turn = new Quaternionf();

    @Override
    protected void renderSafe(ArchitectTableBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        CoreStatusPayload p = BlockLook.status(be.bulwark$field());
        ShapeSpec spec = spec(p);
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (spec == null || cam.distanceToSqr(be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + HologramFit.CY,
                be.getBlockPos().getZ() + 0.5) > LIVE_RANGE_SQR) {
            CachedBuffers.partial(BlockVisualsClient.TABLE_HOLO, be.getBlockState())
                    .light(LightTexture.FULL_BRIGHT)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
            return;
        }
        long key = spec.key();
        Entry e = meshes.get(be);
        if (e == null || e.key() != key) {
            e = new Entry(key, HologramFit.of(spec));
            meshes.put(be, e);
        }
        HologramFit fit = e.fit();
        boolean glow = BlockLook.projecting(p);
        int color = BlockLook.fieldColor(p);
        int r = BlockLook.r(color), g = BlockLook.g(color), b = BlockLook.b(color);
        int alpha = glow ? 160 : 90;
        float dim = glow ? 1f : 0.6f;
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));

        float angle = (float) Math.toRadians(((be.getLevel().getGameTime() % 600) + partialTicks) * TURN);
        ms.pushPose();
        ms.translate(HologramFit.CX, 0, HologramFit.CZ);
        ms.mulPose(turn.identity().rotateY(angle));
        ms.translate(-HologramFit.CX, 0, -HologramFit.CZ);
        PoseStack.Pose pose = ms.last();
        float span = Math.max(1.0e-3f, fit.maxY - fit.minY);
        for (int t = 0; t < fit.triangles; t++) {
            float s = fit.shade[t] * dim;
            int cr = (int) (r * s), cg = (int) (g * s), cb = (int) (b * s);
            int i = t * 3;
            vertex(vc, pose, fit, i, span, cr, cg, cb, alpha);
            vertex(vc, pose, fit, i + 1, span, cr, cg, cb, alpha);
            vertex(vc, pose, fit, i + 2, span, cr, cg, cb, alpha);
            vertex(vc, pose, fit, i + 2, span, cr, cg, cb, alpha);
        }
        ms.popPose();
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, HologramFit f, int i, float span, int r, int g, int b, int a) {
        float v = V0 + (V1 - V0) * ((f.y[i] - f.minY) / span);
        vc.addVertex(pose, f.x[i], f.y[i], f.z[i]).setColor(r, g, b, a).setUv(U, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    static ShapeSpec spec(CoreStatusPayload p) {
        if (p == null || !p.bulwark()) {
            return null;
        }
        if (p.shapeKind() >= 0 && p.shapeKind() < ShapeKind.values().length) {
            ShapeKind kind = ShapeKind.values()[p.shapeKind()];
            return kind == ShapeKind.HULL ? null : ShapeSpec.fromArray(kind, p.shapeParams());
        }
        return p.has(CoreStatusPayload.FLAG_ON_SHIP) ? null : ShapeSpec.dome(0, 0, 0, 8);
    }

    @Override
    public AABB getRenderBoundingBox(ArchitectTableBlockEntity be) {
        return new AABB(be.getBlockPos()).expandTowards(0, 0.6, 0);
    }
}
