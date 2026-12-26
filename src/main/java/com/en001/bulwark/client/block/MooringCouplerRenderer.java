package com.en001.bulwark.client.block;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.content.energy.MooringCouplerBlock;
import com.en001.bulwark.content.energy.MooringCouplerBlockEntity;
import com.en001.bulwark.util.WorldPos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.blockEntity.renderer.SmartBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class MooringCouplerRenderer extends SmartBlockEntityRenderer<MooringCouplerBlockEntity> {
    private static final float SLIDE = 3f / 16f;
    private static final int PIECES = 10, IDLE = 0x5A6670, WAITING = 0xFFB347, FLOWING = 0x7DE3FF, WRONG = 0xFF5A48;
    private static final float HALF = 1.5f / 16f;

    MooringCouplerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(MooringCouplerBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        BlockState state = be.getBlockState();
        Direction front = state.getValue(MooringCouplerBlock.FACING);
        boolean calm = BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false);
        float goal = be.partner() != null ? 1f : 0f;
        be.slide = calm ? goal : be.slide + (goal - be.slide) * Math.min(1f, 0.15f * Minecraft.getInstance().getTimer().getRealtimeDeltaTicks());
        place(CachedBuffers.partial(BlockVisualsClient.MOORING_HEAD, state), front, be.slide * SLIDE)
                .light(light).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        int lamp = switch (be.status()) {
            case GIVING, TAKING, FULL, IDLE -> FLOWING;
            case MOVING, RESERVE -> WAITING;
            case FOREIGN, NO_FIELD -> WRONG;
            default -> IDLE;
        };
        place(CachedBuffers.partial(BlockVisualsClient.MOORING_GLOW, state), front, 0)
                .color(lamp).light(lamp == IDLE ? light : LightTexture.FULL_BRIGHT).disableDiffuse()
                .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        if (be.partner() != null && be.getLevel() != null
                && be.getLevel().getBlockEntity(be.partner()) instanceof MooringCouplerBlockEntity other) {
            hose(be, other, partialTicks, ms, buffer.getBuffer(RenderType.cutout()), light, calm);
        }
    }

    private static SuperByteBuffer place(SuperByteBuffer b, Direction front, float out) {
        b.center();
        if (front.getAxis().isHorizontal()) {
            b.rotateYDegrees(180f - front.toYRot());
        } else {
            b.rotateXDegrees(front == Direction.UP ? 90f : -90f);
        }
        return b.uncenter().translate(0, 0, -out);
    }

    private static void hose(MooringCouplerBlockEntity be, MooringCouplerBlockEntity other, float partialTicks, PoseStack ms,
                             VertexConsumer to, int light, boolean calm) {
        Vec3 a = be.mouth(), d = other.mouth(), gap = d.subtract(a);
        double length = gap.length();
        if (length < 0.05 || length > 64) {
            return;
        }
        double stiff = Math.min(1.5, length * 0.4), sag = Math.min(1.5, length * 0.18);
        Vec3 b = a.add(be.out().scale(stiff)).add(0, -sag, 0), c = d.add(other.out().scale(stiff)).add(0, -sag, 0);
        TextureAtlasSprite skin = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "block/machine/mooring_hose"));
        BlockPos pos = be.getBlockPos();
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        long time = be.getLevel().getGameTime();
        int theirs = LevelRenderer.getLightColor(be.getLevel(), other.getBlockPos());
        Vec3[] ring = null;
        for (int i = 0; i <= PIECES; i++) {
            float t = 0.5f * i / PIECES;
            Vec3 at = bezier(a, b, c, d, t), along = bezier(a, b, c, d, t + 0.02f).subtract(at).normalize();
            Vec3 side = along.cross(Math.abs(along.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), up = side.cross(along);
            Vec3[] next = new Vec3[4];
            for (int k = 0; k < 4; k++) {
                double s = (k == 0 || k == 3 ? -HALF : HALF), u = k < 2 ? HALF : -HALF;
                next[k] = at.add(side.scale(s)).add(up.scale(u));
            }
            if (ring != null) {
                float mid = t - 0.25f / PIECES, run = be.flow() == 0 ? 0 : be.flow() < 0 ? mid : 1 - mid;
                float wave = calm ? 0.35f : Math.max(0f, 1f - 6f * Math.abs(Mth.frac(run * 2 - (time % 4000 + partialTicks) * 0.05f) - 0.5f));
                float glow = be.flow() == 0 ? 0 : wave;
                int l = glow > 0.5f ? LightTexture.FULL_BRIGHT : mix(light, theirs, 0.5f * i / PIECES);
                for (int k = 0; k < 4; k++) {
                    face(to, ms.last(), be, origin, ring[k], ring[(k + 1) % 4], next[(k + 1) % 4], next[k], at, skin, l, glow);
                }
            }
            ring = next;
        }
    }

    private static int mix(int a, int b, float t) {
        return LightTexture.pack(Math.round(Mth.lerp(t, LightTexture.block(a), LightTexture.block(b))),
                Math.round(Mth.lerp(t, LightTexture.sky(a), LightTexture.sky(b))));
    }

    private static void face(VertexConsumer to, PoseStack.Pose pose, MooringCouplerBlockEntity be, Vec3 origin, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                             Vec3 centre, TextureAtlasSprite skin, int light, float glow) {
        Vec3 n = p1.subtract(p0).cross(p3.subtract(p0)).normalize();
        boolean flip = n.dot(p0.add(p2).scale(0.5).subtract(centre)) < 0;
        n = flip ? n.scale(-1) : n;
        float shade = (float) Math.min(1, n.x * n.x * 0.6 + n.y * n.y * (3 + n.y) / 4 + n.z * n.z * 0.8);
        float r = Mth.lerp(glow, shade, 0.49f), g = Mth.lerp(glow, shade, 0.89f), b = Mth.lerp(glow, shade, 1f);
        float v1 = (float) Math.min(1, p0.distanceTo(p3));
        Vec3[] p = flip ? new Vec3[]{p1, p0, p3, p2} : new Vec3[]{p0, p1, p2, p3};
        float[] u = flip ? new float[]{3f / 16, 0, 0, 3f / 16} : new float[]{0, 3f / 16, 3f / 16, 0}, v = {0, 0, v1, v1};
        for (int i = 0; i < 4; i++) {
            Vec3 q = WorldPos.toPlot(be, p[i]).subtract(origin);
            to.addVertex(pose, (float) q.x, (float) q.y, (float) q.z).setColor(r, g, b, 1f).setUv(skin.getU(u[i]), skin.getV(v[i]))
                    .setLight(light).setNormal(pose, 0, 1, 0);
        }
    }

    private static Vec3 bezier(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float t) {
        double s = 1 - t;
        return a.scale(s * s * s).add(b.scale(3 * s * s * t)).add(c.scale(3 * s * t * t)).add(d.scale(t * t * t));
    }

    @Override
    public boolean shouldRenderOffScreen(MooringCouplerBlockEntity be) {
        return false;
    }

    @Override
    public AABB getRenderBoundingBox(MooringCouplerBlockEntity be) {
        return be.partner() == null ? new AABB(be.getBlockPos()) : new AABB(be.getBlockPos()).inflate(6);
    }
}
