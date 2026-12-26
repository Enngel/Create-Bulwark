package com.en001.bulwark.client.block;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.content.bus.FieldBusBlock;
import com.en001.bulwark.content.dynamo.FieldDynamoBlockEntity;
import com.en001.bulwark.content.energy.FieldEnergyPortBlockEntity;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.BulwarkModuleBlockEntity;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.ModuleDisplay;
import com.en001.bulwark.network.CoreStatusPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = Bulwark.MOD_ID, value = Dist.CLIENT)
public final class MachineLights {
    private static final PartialModel[] LENS = new PartialModel[ModuleDisplay.LAMP.length];
    private static final PartialModel OVERCHARGE = BlockVisualsClient.partial("overcharge_coil_charge"),
            OVERCHARGE_TIP = BlockVisualsClient.partial("overcharge_coil_tip"),
            DYNAMO_GLASS = BlockVisualsClient.partial("field_dynamo_glass_lit"),
            PORT_CAP = BlockVisualsClient.partial("field_energy_port_cap_lit"),
            ARC = BlockVisualsClient.partial("lightning_collector_arc");
    private static final float OFF_FACE = 0.02f;
    private static final float ARC_TICKS = 60, CLIMB_TICKS = 15;
    private static final float HORN_FOOT = 5, ARC_LOW = 6.5f, ARC_HIGH = 12, HORN_SLOPE = 2 * 0.4142f, ARC_WIDTH = 8, ARC_Y = 9;

    static {
        for (int i = 0; i < LENS.length; i++) {
            LENS[i] = BlockVisualsClient.partial("status_lamp_" + ModuleDisplay.LAMP[i]);
        }
    }

    private MachineLights() {
    }

    static void init() {
    }

    private static CoreStatusPayload field(BlockEntity be, BulwarkModule module) {
        BlockPos core = module.bulwark$field();
        CoreStatusPayload p = core == null ? null : ClientCoreCache.get(core);
        if (p == null || !p.bulwark()) {
            return null;
        }
        for (Direction d : Direction.values()) {
            if (FieldBusBlock.connectsTo(be.getLevel().getBlockState(be.getBlockPos().relative(d)))) {
                return p;
            }
        }
        return null;
    }

    private static void lens(PoseStack ms, MultiBufferSource buffer, BlockState state, int lamp, float top, int light) {
        float grow = 1 + OFF_FACE / 8;
        SuperByteBuffer b = CachedBuffers.partial(LENS[lamp], state)
                .translate(0.5f, (top - 16 + OFF_FACE) / 16, 0.5f).scale(grow, 1, grow).translate(-0.5f, 0, -0.5f)
                .light(light);
        (lamp == ModuleDisplay.OFF ? b : b.disableDiffuse()).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }

    private static void glow(SuperByteBuffer b, PoseStack ms, MultiBufferSource buffer) {
        b.light(LightTexture.FULL_BRIGHT).disableDiffuse().renderInto(ms, buffer.getBuffer(RenderType.cutout()));
    }

    static void overcharge(BulwarkModuleBlockEntity be, BlockState state, PoseStack ms, MultiBufferSource buffer, int light) {
        CoreStatusPayload p = field(be, be);
        float over = p == null || p.maxIntegrity() <= 0 ? 0 : p.integrity() / p.maxIntegrity() - 1;
        boolean up = p != null && CoreState.byId(p.state()).projecting() && over > 0.001f;
        lens(ms, buffer, state, ModuleDisplay.overchargeLamp(p == null ? null : CoreState.byId(p.state()), p != null, up, be.bulwark$damage()),
                2, BlockLook.sideLight(be.getLevel(), be.getBlockPos(), light));
        if (up) {
            float most = Math.max(0.001f, (float) BulwarkConfig.get(BulwarkConfig.OVERCHARGE_MAX));
            float foot = 3.06f / 16;
            glow(CachedBuffers.partial(OVERCHARGE, state).translate(0, foot, 0).scale(1, Math.min(1, over / most), 1).translate(0, -foot, 0), ms, buffer);
            glow(CachedBuffers.partial(OVERCHARGE_TIP, state), ms, buffer);
        }
    }

    static void collector(BulwarkModuleBlockEntity be, BlockState state, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light) {
        CoreStatusPayload p = field(be, be);
        float age = be.visualTime < 0 ? ARC_TICKS : be.getLevel().getGameTime() + partialTicks - be.visualTime;
        boolean struck = age >= 0 && age < ARC_TICKS;
        lens(ms, buffer, state, ModuleDisplay.collectorLamp(p != null, struck, p == null ? 0 : p.fcCapacity() - p.fc(),
                BulwarkConfig.get(BulwarkConfig.LIGHTNING_FC)), 3, BlockLook.sideLight(be.getLevel(), be.getBlockPos(), light));
        if (struck && p != null) {
            boolean calm = BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_MOTION, false)
                    || BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_FLASHING, false);
            float climb = calm ? 0.5f : age % CLIMB_TICKS / CLIMB_TICKS;
            float y = ARC_LOW + (ARC_HIGH - ARC_LOW) * climb;
            float width = (y - HORN_FOOT) * HORN_SLOPE / ARC_WIDTH;
            for (int side = 0; side < 2; side++) {
                glow(CachedBuffers.partial(ARC, state).translate(side * -13.5f / 16, (y - ARC_Y) / 16, 0.5f).scale(1, 1, width)
                        .translate(0, 0, -0.5f), ms, buffer);
            }
        }
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        Level level = event.getLevel();
        if (!level.isClientSide || !(event.getEntity() instanceof LightningBolt bolt)) {
            return;
        }
        BlockPos struck = BlockPos.containing(bolt.getX(), bolt.getY() - 0.5, bolt.getZ());
        BlockPos rod = level.getBlockState(struck).getBlock() instanceof LightningRodBlock ? struck
                : level.getBlockState(struck.below()).getBlock() instanceof LightningRodBlock ? struck.below() : null;
        if (rod == null) {
            return;
        }
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(rod.relative(d)) instanceof BulwarkModuleBlockEntity be && be.bulwark$type() == ModuleType.LIGHTNING_COLLECTOR) {
                be.visualTime = level.getGameTime();
            }
        }
    }

    static final class Port extends SafeBlockEntityRenderer<FieldEnergyPortBlockEntity> {
        private static final int[] ORDER = {1, 0, -1};

        Port(BlockEntityRendererProvider.Context context) {
        }

        @Override
        protected void renderSafe(FieldEnergyPortBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
            if (be.getLevel() == null) {
                return;
            }
            BlockState state = be.getBlockState();
            boolean linked = field(be, be) != null;
            lens(ms, buffer, state, ModuleDisplay.portLamp(linked, be.fePerSecond(), be.ratePerTick()), 12,
                    BlockLook.sideLight(be.getLevel(), be.getBlockPos(), light));
            int lit = linked ? ModuleDisplay.portTerminals(be.fePerSecond(), be.ratePerTick()) : 0;
            for (int i = 0; i < lit; i++) {
                glow(CachedBuffers.partial(PORT_CAP, state).translate(ORDER[i] * 4.4f / 16, 0, 0), ms, buffer);
            }
        }
    }

    public static final class Dynamo extends ShaftRenderer<FieldDynamoBlockEntity> {
        public Dynamo(BlockEntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void renderSafe(FieldDynamoBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer, int light, int overlay) {
            super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
            if (be.getLevel() == null) {
                return;
            }
            BlockState state = be.getBlockState();
            int lamp = ModuleDisplay.dynamoLamp(field(be, be) != null, be.getSpeed() != 0, be.isolated(), be.underspeed(), be.overstressed(),
                    be.bulwark$damage());
            ms.pushPose();
            Direction.Axis axis = state.getValue(BlockStateProperties.AXIS);
            if (axis != Direction.Axis.Y) {
                ms.translate(0.5f, 0.5f, 0.5f);
                if (axis == Direction.Axis.X) {
                    ms.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90));
                }
                ms.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-90));
                ms.translate(-0.5f, -0.5f, -0.5f);
            }
            lens(ms, buffer, state, lamp, 16, BlockLook.sideLight(be.getLevel(), be.getBlockPos(), light));
            if (be.fcPerTick() > 0 && lamp != ModuleDisplay.OFF) {
                glow(CachedBuffers.partial(DYNAMO_GLASS, state), ms, buffer);
            }
            ms.popPose();
        }
    }
}
