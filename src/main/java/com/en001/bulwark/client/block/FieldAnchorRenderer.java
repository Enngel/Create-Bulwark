package com.en001.bulwark.client.block;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.content.anchor.LinkState;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlock;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.util.WorldPos;
import com.mojang.blaze3d.vertex.PoseStack;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FieldAnchorRenderer implements BlockEntityRenderer<BulwarkGeneratorBlockEntity> {
    private final GeneratorRenderer field;

    public FieldAnchorRenderer(BlockEntityRendererProvider.Context ctx) {
        field = new GeneratorRenderer(ctx);
    }

    static int lamp(FieldAnchorBlockEntity.Shown s, boolean colorblind) {
        if (s.dry() || s.tooLarge()) {
            return colorblind ? 0xFF7A1E : 0xFF3A20;
        }
        return switch (s.line()) {
            case SUPPLIED -> 0x7FF0FF;
            case NONE -> s.cells() > 0 || s.openCellFe() > 0 ? 0xFFE08A : 0xC9A24A;
            default -> colorblind ? 0xFFE45A : 0xFFA02E;
        };
    }

    static float level(FieldAnchorBlockEntity.Shown s, double time, boolean steady) {
        if (steady || s.line() == LinkState.SUPPLIED && !s.dry()) {
            return s.line() == LinkState.SUPPLIED ? 1f : 0.8f;
        }
        double period = s.dry() || s.tooLarge() ? 14 : 34;
        return (float) (0.72 + 0.28 * Math.sin(time * Math.PI * 2 / period));
    }

    @Override
    public void render(BulwarkGeneratorBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        field.render(be, partialTicks, ms, buffer, light, overlay);
        if (!(be instanceof FieldAnchorBlockEntity anchor) || be.getLevel() == null) {
            return;
        }
        Vec3 camera = WorldPos.toPlot(be, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        if (!be.getBlockPos().closerToCenterThan(camera, GeneratorRenderer.MACHINE_RANGE)) {
            return;
        }
        boolean steady = BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_FLASHING, false) || BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false);
        int rgb = lamp(anchor.shown(), BulwarkClientConfig.b(BulwarkClientConfig.COLORBLIND, false));
        float k = level(anchor.shown(), be.getLevel().getGameTime() + partialTicks, steady);
        float yaw = 180f - be.getBlockState().getValue(BulwarkGeneratorBlock.FACING).toYRot();
        CachedBuffers.partial(BlockVisualsClient.ANCHOR_BEACON, be.getBlockState())
                .center().rotateYDegrees(yaw).uncenter()
                .color((int) (BlockLook.r(rgb) * k), (int) (BlockLook.g(rgb) * k), (int) (BlockLook.b(rgb) * k), 255)
                .light(LightTexture.FULL_BRIGHT).disableDiffuse()
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }

    @Override
    public boolean shouldRenderOffScreen(BulwarkGeneratorBlockEntity be) {
        return field.shouldRenderOffScreen(be);
    }

    @Override
    public int getViewDistance() {
        return field.getViewDistance();
    }

    @Override
    public boolean shouldRender(BulwarkGeneratorBlockEntity be, Vec3 camera) {
        return field.shouldRender(be, camera);
    }

    @Override
    public AABB getRenderBoundingBox(BulwarkGeneratorBlockEntity be) {
        return field.getRenderBoundingBox(be);
    }
}
