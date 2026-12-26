package com.en001.bulwark.client.block;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.client.visual.FieldRenderer;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlock;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShieldTypeDef;
import com.en001.bulwark.shape.ShieldTypes;
import com.en001.bulwark.util.WorldPos;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import java.util.WeakHashMap;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class GeneratorRenderer implements BlockEntityRenderer<BulwarkGeneratorBlockEntity> {
    static final float SPIN_ONLINE = 4.0f;
    private static final CoreState[] STATES = CoreState.values();
    private final WeakHashMap<BulwarkGeneratorBlockEntity, GeneratorMotion> motions = new WeakHashMap<>();

    static final int MACHINE_RANGE = 64;

    public GeneratorRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    enum Look {
        OFF, STANDBY, LOCKOUT, STARTING, ONLINE, STRAINED, CRITICAL, UNCONFIRMED
    }

    static Look look(CoreStatusPayload p, boolean lit, GeneratorClass cls, double age) {
        if (!ClientCoreCache.matchesGenerator(p, cls) || age > GeneratorMotion.STALE_TICKS
                || p.state() < 0 || p.state() >= STATES.length) return lit ? Look.UNCONFIRMED : Look.OFF;
        CoreState state = STATES[p.state()];
        if (state.projecting() && !lit) return Look.OFF;
        if (state.projecting() && p.hasType(CoreStatusPayload.TYPE_FIZZLE)) return Look.CRITICAL;
        return switch (state) {
            case OFFLINE -> Look.OFF;
            case STANDBY -> Look.STANDBY;
            case LOCKOUT -> Look.LOCKOUT;
            case COLD_START -> Look.STARTING;
            case ONLINE -> Look.ONLINE;
            case STRAINED -> Look.STRAINED;
            case CRITICAL -> Look.CRITICAL;
        };
    }

    static float integrity(float value, float maximum) {
        return maximum > 0 && Float.isFinite(maximum) && Float.isFinite(value)
                ? Math.clamp(value / maximum, 0f, 1f) : 0f;
    }

    static float progress(GeneratorClass cls, double spool, int remaining, double age) {
        int total = Math.max(1, (int) Math.round(cls.coldStartTicks() * spool));
        double left = remaining - Math.clamp(age, 0.0, 10.0);
        return (float) Math.clamp(1.0 - left / total, 0.0, 1.0);
    }

    static float spinRate(Look look, float fill) {
        return switch (look) {
            case OFF, STANDBY, UNCONFIRMED -> 0f;
            case LOCKOUT -> 0.45f;
            case STARTING -> 0.55f + 2.45f * fill;
            case ONLINE, STRAINED -> SPIN_ONLINE * (0.45f + 0.55f * fill);
            case CRITICAL -> 1.05f + 2.8f * Math.min(fill, 0.25f);
        };
    }

    static int lamp(Look look, float fill, double time, boolean steady) {
        return switch (look) {
            case OFF -> 0;
            case STANDBY -> 65;
            case UNCONFIRMED -> 95;
            case LOCKOUT -> steady ? 120 : 120 + (int) (39 * Math.sin(time * Math.PI / 26.0));
            case STARTING -> 110 + Math.round(120 * fill);
            case ONLINE -> 255;
            case STRAINED -> 206;
            case CRITICAL -> steady ? 165 : 165 + (int) (28 * Math.sin(time * Math.PI / 13.0));
        };
    }

    static int tint(Look look, boolean colorblind) {
        return switch (look) {
            case LOCKOUT, CRITICAL -> colorblind ? 0xFF5C14 : 0xFF2C10;
            case STRAINED -> colorblind ? 0xFF6666 : 0xFF5614;
            case STARTING, STANDBY -> 0x99D8FF;
            case ONLINE -> colorblind ? 0x82BCFF : 0xFFFFFF;
            default -> 0xFFFFFF;
        };
    }

    @Override
    public void render(BulwarkGeneratorBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
        if (be.getLevel() == null) {
            return;
        }
        BlockState state = be.getBlockState();
        if (!(state.getBlock() instanceof BulwarkGeneratorBlock block)) {
            return;
        }
        boolean lit = state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
        FieldRenderer.render(be, partialTicks, ms, buffer, lit);
        GeneratorClass cls = block.generatorClass();
        GeneratorParts parts = GeneratorParts.of(cls);
        if (parts == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Vec3 camera = WorldPos.toPlot(be, mc.gameRenderer.getMainCamera().getPosition());
        if (!be.getBlockPos().closerToCenterThan(camera, MACHINE_RANGE)) {
            return;
        }
        GeneratorMotion motion = motions.computeIfAbsent(be, ignored -> new GeneratorMotion());
        boolean paused = mc.isPaused();
        double now = (double) be.getLevel().getGameTime() + partialTicks;
        if (paused && be.visualTime >= 0) now = be.visualTime;
        CoreStatusPayload p = ClientCoreCache.get(be.getBlockPos());
        double age = motion.age(ModuleReactions.of(be.getBlockPos()).lastStatusMs, now, System.currentTimeMillis());
        Look look = look(p, lit, cls, age);
        float fill = p == null ? 0f : integrity(p.integrity(), p.maxIntegrity());
        if (look == Look.STARTING) {
            ShieldTypeDef type = ShieldTypes.get(p.shapeInUse());
            fill = progress(cls, type == null ? 1.0 : type.spool(), p.timer(), age);
        }
        double distance = BulwarkClientConfig.i(BulwarkClientConfig.BLOCK_ANIMATION_DISTANCE, 40);
        boolean moving = !BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false)
                && be.getBlockPos().closerToCenterThan(camera, distance);
        boolean steady = !moving || BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_FLASHING, false);
        int intensity = lamp(look, fill, now, steady);
        be.visualAngle = motion.turn(be.visualAngle, be.visualTime, now, spinRate(look, fill),
                cls.coldStartTicks() * 0.1, moving && look != Look.UNCONFIRMED, paused);
        be.visualTime = now;

        Direction facing = state.hasProperty(BulwarkGeneratorBlock.FACING) ? state.getValue(BulwarkGeneratorBlock.FACING) : Direction.NORTH;
        float yaw = -facing.toYRot() + 180f;
        boolean projecting = look == Look.ONLINE || look == Look.STRAINED || look == Look.CRITICAL || look == Look.STARTING;
        VertexConsumer cutout = buffer.getBuffer(RenderType.cutout());
        if (parts.core() != null) {
            CachedBuffers.partial(parts.core(), state)
                    .center().rotateYDegrees(yaw + be.visualAngle).uncenter()
                    .light(projecting ? LightTexture.FULL_BRIGHT : light)
                    .renderInto(ms, cutout);
        }
        if (parts.ring() != null) {
            CachedBuffers.partial(parts.ring(), state)
                    .center().rotateYDegrees(yaw - be.visualAngle * 0.5f).uncenter()
                    .light(light)
                    .renderInto(ms, cutout);
        }
        if (parts.lit() != null && intensity != 0) {
            int rgb = tint(look, BulwarkClientConfig.b(BulwarkClientConfig.COLORBLIND, false));
            CachedBuffers.partial(parts.lit(), state)
                    .center().rotateYDegrees(yaw).uncenter()
                    .color(BlockLook.r(rgb) * intensity / 255, BlockLook.g(rgb) * intensity / 255,
                            BlockLook.b(rgb) * intensity / 255, 255)
                    .light(LightTexture.FULL_BRIGHT)
                    .disableDiffuse()
                    .renderInto(ms, cutout);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(BulwarkGeneratorBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return Math.max(MACHINE_RANGE, (int) Math.ceil(BulwarkClientConfig.d(BulwarkClientConfig.DISTANT_RANGE, 384)) + 64);
    }

    @Override
    public boolean shouldRender(BulwarkGeneratorBlockEntity be, Vec3 camera) {
        return be.getBlockPos().closerToCenterThan(camera, MACHINE_RANGE) || FieldRenderer.withinRange(be, camera);
    }

    @Override
    public AABB getRenderBoundingBox(BulwarkGeneratorBlockEntity be) {
        return ClientCoreCache.governs(be.getBlockPos()) ? AABB.INFINITE : new AABB(be.getBlockPos()).inflate(2);
    }

    record GeneratorParts(PartialModel core, PartialModel ring, PartialModel lit) {
        private static final java.util.EnumMap<GeneratorClass, GeneratorParts> PARTS = new java.util.EnumMap<>(GeneratorClass.class);

        static GeneratorParts of(GeneratorClass cls) {
            return PARTS.get(cls);
        }

        static void put(GeneratorClass cls, PartialModel core, PartialModel ring, PartialModel lit) {
            PARTS.put(cls, new GeneratorParts(core, ring, lit));
        }
    }
}
