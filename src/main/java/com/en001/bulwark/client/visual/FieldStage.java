package com.en001.bulwark.client.visual;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.util.WorldPos;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = Bulwark.MOD_ID, value = Dist.CLIENT)
public final class FieldStage {
    record Draw(Runnable draw) {
    }

    private static final List<Draw> QUEUE = new ArrayList<>();
    private static boolean late = !"be".equalsIgnoreCase(System.getProperty("bulwark.fieldStage", "late"));
    private static long frame;
    private static long queuedFrame = -1;
    private static int misses;

    private FieldStage() {
    }

    static void clear() {
        QUEUE.clear();
        queuedFrame = -1;
        misses = 0;
    }

    public static boolean late() {
        return late;
    }

    public static final int DEPTH_NONE = 0, DEPTH_MASK = 1, DEPTH_FILM = 2;
    private static int forcedDepth = -1;
    static final int DEPTH_DEFAULT = parseDepth(System.getProperty("bulwark.fieldDepth", "mask"));

    private static int parseDepth(String s) {
        return switch (s.toLowerCase(java.util.Locale.ROOT)) {
            case "none", "off" -> DEPTH_NONE;
            case "film" -> DEPTH_FILM;
            default -> DEPTH_MASK;
        };
    }

    public static int depthMode() {
        if (forcedDepth >= 0) {
            return forcedDepth;
        }
        return shadersActive() ? DEPTH_DEFAULT : DEPTH_NONE;
    }

    private static int forcedShaders = -1;

    private static boolean approachHighlight, inVehicle;

    static boolean approachHighlight() {
        return approachHighlight;
    }

    static boolean inVehicle() {
        return inVehicle;
    }

    private static void readPlayer() {
        var player = Minecraft.getInstance().player;
        approachHighlight = player != null && !player.isSpectator()
                && BulwarkClientConfig.b(BulwarkClientConfig.APPROACH_HIGHLIGHT, true);
        inVehicle = approachHighlight && (player.isPassenger() || WorldPos.onVehicle(player));
    }

    public static boolean shadersActive() {
        return forcedShaders >= 0 ? forcedShaders == 1 : IrisCompat.shadersInUse();
    }

    public static void forceShaders(Boolean on) {
        forcedShaders = on == null ? -1 : on ? 1 : 0;
    }

    public static void setDepthMode(int mode) {
        forcedDepth = mode;
    }

    public static void setLate(boolean on) {
        late = on;
        misses = 0;
        QUEUE.clear();
    }

    static void queue(PoseStack.Pose pose, Drawer drawer) {
        boolean stale = queuedFrame >= 0 && queuedFrame != frame && !QUEUE.isEmpty();
        if (stale || QUEUE.size() >= 512) {
            QUEUE.clear();
            if (++misses >= 3 || !stale) {
                late = false;
                Bulwark.LOG.warn("[Bulwark] The late field stage is not being reached; drawing fields in the block-entity pass");
            }
        }
        add(pose, drawer);
        queuedFrame = frame;
    }

    static void add(PoseStack.Pose pose, Drawer drawer) {
        Matrix4f m = new Matrix4f(pose.pose());
        Matrix3f n = new Matrix3f(pose.normal());
        QUEUE.add(new Draw(() -> {
            PoseStack ps = new PoseStack();
            ps.last().pose().set(m);
            ps.last().normal().set(n);
            drawer.draw(ps.last(), Minecraft.getInstance().renderBuffers().bufferSource());
        }));
    }

    interface Drawer {
        void draw(PoseStack.Pose pose, MultiBufferSource buffers);
    }

    @SubscribeEvent
    static void onStage(RenderLevelStageEvent e) {
        RenderLevelStageEvent.Stage stage = e.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            frame++;
            QUEUE.clear();
            DistantFields.beginPass();
            readPlayer();
            return;
        }
        if (stage != RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            return;
        }
        DistantFields.queue(e);
        if (QUEUE.isEmpty()) {
            return;
        }
        misses = 0;
        long started = RenderStats.enabled() ? System.nanoTime() : 0L;
        List<Draw> draws = new ArrayList<>(QUEUE);
        QUEUE.clear();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (Draw d : draws) {
            try {
                d.draw().run();
            } catch (Throwable t) {
                FieldRendererGuard.fail(t);
            }
        }
        FieldFog fog = FieldFog.pushBack(e.getCamera());
        buffers.endBatch();
        fog.restore();
        if (started != 0L) {
            RenderStats.addLate(System.nanoTime() - started);
        }
    }
}
