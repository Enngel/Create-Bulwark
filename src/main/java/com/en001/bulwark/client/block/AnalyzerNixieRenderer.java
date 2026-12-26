package com.en001.bulwark.client.block;

import com.en001.bulwark.content.analyzer.FieldAnalyzerBlock;
import com.en001.bulwark.content.analyzer.FieldAnalyzerBlockEntity;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;

import java.util.Locale;

final class AnalyzerNixieRenderer extends SafeBlockEntityRenderer<FieldAnalyzerBlockEntity> {
    private static final int NIXIE = 0xFFFF8A2A, NIXIE_DIM = 0xFFB85A1A, ALERT = 0xFFFF3B2F;
    private final Quaternionf turn = new Quaternionf();

    @Override
    protected void renderSafe(FieldAnalyzerBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light,
                              int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        Direction facing = be.getBlockState().hasProperty(FieldAnalyzerBlock.FACING)
                ? be.getBlockState().getValue(FieldAnalyzerBlock.FACING) : Direction.NORTH;
        CoreStatusPayload p = BlockLook.status(be.bulwark$field());
        String big, small;
        int color = NIXIE;
        if (p == null) {
            big = "----";
            small = "NO FIELD";
            color = NIXIE_DIM;
        } else {
            CoreState st = CoreState.byId(p.state());
            int pct = p.maxIntegrity() > 0 ? Math.round(p.integrity() / p.maxIntegrity() * 100f) : 0;
            big = pct + "%";
            small = st.name().replace('_', ' ');
            if ((p.typeFlags() & CoreStatusPayload.TYPE_FIZZLE) != 0) {
                small = "FIZZLE";
            }
            if (st == CoreState.LOCKOUT || st == CoreState.CRITICAL || pct < 25) {
                color = ALERT;
            }
        }
        Font font = Minecraft.getInstance().font;
        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(LensGlyphRenderer.facingRotation(facing, turn));
        ms.mulPose(Axis.YP.rotationDegrees(180));
        ms.translate(0, 0.08, 0.5 + 0.004);
        float s = 1f / 36f;
        ms.scale(s, -s, s);
        font.drawInBatch(big, -font.width(big) / 2f, -font.lineHeight / 2f, color, false, ms.last().pose(), buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        ms.popPose();

        ms.pushPose();
        ms.translate(0.5, 0.5, 0.5);
        ms.mulPose(LensGlyphRenderer.facingRotation(facing, turn));
        ms.mulPose(Axis.YP.rotationDegrees(180));
        ms.translate(0, -0.22, 0.5 + 0.004);
        float t = 1f / 90f;
        ms.scale(t, -t, t);
        String line = small.toUpperCase(Locale.ROOT);
        font.drawInBatch(line, -font.width(line) / 2f, -font.lineHeight / 2f, color, false, ms.last().pose(), buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        ms.popPose();
    }
}
