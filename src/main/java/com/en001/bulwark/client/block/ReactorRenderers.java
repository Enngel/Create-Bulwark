package com.en001.bulwark.client.block;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.reactor.FuelGrade;
import com.en001.bulwark.content.reactor.ReactorCirculatorBlockEntity;
import com.en001.bulwark.content.reactor.ReactorConsoleBlockEntity;
import com.en001.bulwark.content.reactor.ReactorCouplingBlockEntity;
import com.en001.bulwark.content.reactor.ReactorInjectorBlockEntity;
import com.en001.bulwark.content.reactor.ReactorMountBlock;
import com.en001.bulwark.content.reactor.ReactorView;
import com.en001.bulwark.registry.ReactorRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class ReactorRenderers {
    private static final PartialModel PINS = partial("reactor_fuel_pins"), GLOW = partial("reactor_core_glow"),
            ABSORBERS = partial("reactor_absorbers"), WINDOW = partial("reactor_window_light"), YOKE = partial("reactor_rod_yoke"), VENT = partial("reactor_vent"),
            NEEDLE = partial("reactor_needle"), HANDLE = partial("reactor_scram_handle"), LAMP = partial("reactor_lamp"),
            RAM = partial("reactor_injector_ram"), IMPELLER = partial("reactor_impeller"), COUPLING_GLOW = partial("reactor_coupling_glow");
    private static final float TRAVEL = 7f / 16f;
    private static final float VENT_Y = 13.5f / 16f, VENT_Z = 1f / 16f, HANDLE_Y = 6f / 16f, HANDLE_Z = -1f / 16f;
    private static final float DIAL_X = 12, DIAL_HEAT_Y = 11.4f, DIAL_LOAD_Y = 4.2f, DIAL_Z = -10.3f, DIAL_SWEEP = 110;
    private static final int COOLANT = 0x7FD8F0;

    private ReactorRenderers() {
    }

    private static PartialModel partial(String name) {
        return PartialModel.of(ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "block/" + name));
    }

    static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ReactorRegistry.CONSOLE_BE.get(), Console::new);
        e.registerBlockEntityRenderer(ReactorRegistry.INJECTOR_BE.get(), Injector::new);
        e.registerBlockEntityRenderer(ReactorRegistry.CIRCULATOR_BE.get(), Circulator::new);
        e.registerBlockEntityRenderer(ReactorRegistry.COUPLING_BE.get(), Coupling::new);
    }

    private static SuperByteBuffer place(SuperByteBuffer b, Direction front) {
        return b.center().rotateYDegrees(180f - front.toYRot()).uncenter();
    }

    static int mix(int from, int to, float t) {
        float k = Mth.clamp(t, 0, 1);
        return (int) Mth.lerp(k, BlockLook.r(from), BlockLook.r(to)) << 16 | (int) Mth.lerp(k, BlockLook.g(from), BlockLook.g(to)) << 8
                | (int) Mth.lerp(k, BlockLook.b(from), BlockLook.b(to));
    }

    static int heatColour(float heat) {
        return heat < 0.23f ? mix(0x2A2420, 0x5A1A0E, heat / 0.23f) : heat < 0.6f ? mix(0x5A1A0E, 0xE0561C, (heat - 0.23f) / 0.37f)
                : mix(0xE0561C, 0xFFF0C8, (heat - 0.6f) / 0.4f);
    }

    private static int glow(int light, float own) {
        return LightTexture.pack(Math.max(LightTexture.block(light), Math.round(15 * Mth.clamp(own, 0, 1))), LightTexture.sky(light));
    }

    private static final class Console extends SafeBlockEntityRenderer<ReactorConsoleBlockEntity> {
        Console(BlockEntityRendererProvider.Context context) {
        }

        @Override
        protected void renderSafe(ReactorConsoleBlockEntity be, float partial, PoseStack ms, MultiBufferSource buffer, int own, int overlay) {
            BlockState state = be.getBlockState();
            Direction front = state.getValue(ReactorMountBlock.FACING);
            ReactorView v = be.view();
            var solid = buffer.getBuffer(RenderType.cutout());
            int light = BlockLook.lightToward(be.getLevel(), be.getBlockPos(), front);
            needle(state, front, DIAL_HEAT_Y, v.heat(partial)).light(light).renderInto(ms, solid);
            needle(state, front, DIAL_LOAD_Y, v.load(partial)).light(light).renderInto(ms, solid);
            place(CachedBuffers.partial(HANDLE, state), front).translate(0, HANDLE_Y, HANDLE_Z).rotateXDegrees(-180f * v.handle(partial))
                    .translate(0, -HANDLE_Y, -HANDLE_Z).light(light).renderInto(ms, solid);
            int lamp = !be.formed() ? 0x3A3F45 : v.lamp();
            place(CachedBuffers.partial(LAMP, state), front).color(lamp).light(be.formed() ? LightTexture.FULL_BRIGHT : light)
                    .disableDiffuse().renderInto(ms, solid);
            if (be.formed()) {
                column(be, v, partial, ms, buffer, front);
            }
        }

        private static SuperByteBuffer needle(BlockState state, Direction front, float y, float share) {
            return place(CachedBuffers.partial(NEEDLE, state), front).translate((DIAL_X - 8) / 16f, (y - 8) / 16f, DIAL_Z / 16f)
                    .center().rotateZDegrees(DIAL_SWEEP * (2 * Mth.clamp(share, 0, 1) - 1)).uncenter();
        }

        private static void column(ReactorConsoleBlockEntity be, ReactorView v, float partial, PoseStack ms, MultiBufferSource buffer, Direction front) {
            BlockState state = be.getBlockState();
            BlockPos axis = be.axis(), top = axis.above(be.stages());
            int light = BlockLook.lightAbove(be.getLevel(), top);
            float rods = v.rods(partial), heat = v.heat(partial);
            var solid = buffer.getBuffer(RenderType.cutout());
            ms.pushPose();
            ms.translate(-front.getStepX(), 0, -front.getStepZ());
            FuelGrade grade = v.grade();
            int lining = grade == null ? heatColour(heat) : mix(heatColour(heat), grade.glow, 0.65f * rods);
            for (int i = 0; i < be.stages(); i++) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    if (i > 0 || side != front) {
                        CachedBuffers.partial(WINDOW, state).center().rotateYDegrees(180 - side.toYRot()).uncenter().color(lining)
                                .light(glow(light, Math.max(heat * 1.6f, 0.9f * rods))).disableDiffuse().renderInto(ms, solid);
                    }
                }
                if (grade != null && v.chargeShare() > 0) {
                    CachedBuffers.partial(PINS, state).color(mix(mix(0x4A4642, grade.glow, 0.25f), grade.glow, 0.3f + 0.7f * rods))
                            .light(glow(light, 0.35f + 0.65f * rods)).disableDiffuse().renderInto(ms, solid);
                }
                CachedBuffers.partial(GLOW, state).color(heatColour(heat)).light(glow(light, heat * 1.6f)).disableDiffuse().renderInto(ms, solid);
                CachedBuffers.partial(ABSORBERS, state).translate(0, TRAVEL * rods, 0).light(glow(light, 0.3f + 0.5f * rods)).renderInto(ms, solid);
                ms.translate(0, 1, 0);
            }
            CachedBuffers.partial(YOKE, state).translate(0, TRAVEL * rods, 0).light(light).renderInto(ms, solid);
            float open = 65f * v.vents(partial);
            for (int side = 0; side < 4; side++) {
                CachedBuffers.partial(VENT, state).center().rotateYDegrees(90f * side).uncenter().translate(0, VENT_Y, VENT_Z).rotateXDegrees(open)
                        .translate(0, -VENT_Y, -VENT_Z).light(light).renderInto(ms, solid);
            }
            ms.popPose();
        }

        @Override
        public boolean shouldRenderOffScreen(ReactorConsoleBlockEntity be) {
            return true;
        }

        @Override
        public int getViewDistance() {
            return 96;
        }
    }

    private static final class Injector extends SafeBlockEntityRenderer<ReactorInjectorBlockEntity> {
        private static final float[][] PLACES = {{8, 14.7f, 9.4f, 15}, {7.3f, 15.2f, 10.4f, 70}, {8.6f, 15.7f, 9.5f, 130}};

        Injector(BlockEntityRendererProvider.Context context) {
        }

        @Override
        protected void renderSafe(ReactorInjectorBlockEntity be, float partial, PoseStack ms, MultiBufferSource buffer, int own, int overlay) {
            BlockState state = be.getBlockState();
            Direction front = state.getValue(ReactorMountBlock.FACING);
            int light = BlockLook.sideLight(be.getLevel(), be.getBlockPos(), own);
            place(CachedBuffers.partial(RAM, state), front).translate(0, 0, be.ram(partial) * 3.5f / 16f).light(light)
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
            ItemStack fuel = be.fuelStack();
            int shown = fuel.isEmpty() ? 0 : fuel.getCount() >= 40 ? 3 : fuel.getCount() >= 12 ? 2 : 1;
            for (int i = 0; i < shown; i++) {
                ms.pushPose();
                ms.translate(0.5, 0.5, 0.5);
                ms.mulPose(Axis.YP.rotationDegrees(180f - front.toYRot()));
                ms.translate(PLACES[i][0] / 16f - 0.5f, PLACES[i][1] / 16f - 0.5f, PLACES[i][2] / 16f - 0.5f);
                ms.mulPose(Axis.YP.rotationDegrees(PLACES[i][3]));
                ms.mulPose(Axis.XP.rotationDegrees(90));
                ms.scale(0.36f, 0.36f, 0.36f);
                Minecraft.getInstance().getItemRenderer().renderStatic(fuel, ItemDisplayContext.FIXED,
                        BlockLook.lightAbove(be.getLevel(), be.getBlockPos()), OverlayTexture.NO_OVERLAY, ms, buffer, be.getLevel(), 0);
                ms.popPose();
            }
        }
    }

    private static final class Circulator extends ShaftRenderer<ReactorCirculatorBlockEntity> {
        Circulator(BlockEntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        protected void renderSafe(ReactorCirculatorBlockEntity be, float partial, PoseStack ms, MultiBufferSource buffer, int own, int overlay) {
            super.renderSafe(be, partial, ms, buffer, own, overlay);
            BlockState state = be.getBlockState();
            Direction front = state.getValue(ReactorMountBlock.FACING);
            Direction.Axis axis = KineticBlockEntityRenderer.getRotationAxisOf(be);
            float turn = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), axis);
            SuperByteBuffer wheel = CachedBuffers.partial(IMPELLER, state)
                    .rotateCentered(turn, Direction.get(Direction.AxisDirection.POSITIVE, axis));
            place(wheel, front).light(BlockLook.sideLight(be.getLevel(), be.getBlockPos(), own)).renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        }
    }

    private static final class Coupling extends SafeBlockEntityRenderer<ReactorCouplingBlockEntity> {
        Coupling(BlockEntityRendererProvider.Context context) {
        }

        @Override
        protected void renderSafe(ReactorCouplingBlockEntity be, float partial, PoseStack ms, MultiBufferSource buffer, int own, int overlay) {
            float glow = be.glow(partial);
            BlockState state = be.getBlockState();
            place(CachedBuffers.partial(COUPLING_GLOW, state), state.getValue(ReactorMountBlock.FACING)).color(mix(0x24464F, COOLANT, glow))
                    .light(glow(BlockLook.sideLight(be.getLevel(), be.getBlockPos(), own), glow)).disableDiffuse()
                    .renderInto(ms, buffer.getBuffer(RenderType.cutout()));
        }
    }
}
