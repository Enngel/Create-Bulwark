package com.en001.bulwark.test;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.visual.ClientFieldEvents;
import com.en001.bulwark.client.visual.FieldStage;
import com.en001.bulwark.client.visual.IrisCompat;
import com.en001.bulwark.client.visual.RenderStats;
import com.en001.bulwark.network.FieldEventPayload;
import com.en001.bulwark.registry.BulwarkRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class AutoTestClient {
    private static final ConcurrentLinkedQueue<Runnable> TASKS = new ConcurrentLinkedQueue<>();
    private static final List<long[]> DUE = new ArrayList<>();
    private static final List<String> DUE_NAMES = new ArrayList<>();
    private static long tick;
    private static String measureLabel;
    private static final java.util.ArrayDeque<Object[]> MEASURES = new java.util.ArrayDeque<>();
    private static long measureEnd;
    private static double fpsSum;
    private static int fpsSamples;
    private static boolean measureForcedBefore;
    private static boolean hudWas;
    private static int fovWas = -1;
    private static Boolean joinedBefore;
    private static Boolean lowGeometryBefore;

    private AutoTestClient() {
    }

    public static void onClientTick(ClientTickEvent.Post e) {
        tick++;
        Runnable r;
        while ((r = TASKS.poll()) != null) {
            try {
                r.run();
            } catch (Throwable t) {
                Bulwark.LOG.error("[Bulwark AUTOTEST] client task failed", t);
            }
        }
        Minecraft mc = Minecraft.getInstance();
        for (int i = DUE.size() - 1; i >= 0; i--) {
            if (DUE.get(i)[0] <= tick) {
                String name = DUE_NAMES.remove(i);
                DUE.remove(i);
                Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), msg -> {
                });
                Bulwark.LOG.info("[Bulwark AUTOTEST] CAPTURED {} at client tick {}", name, tick);
            }
        }
        if (measureLabel == null && !MEASURES.isEmpty()) {
            Object[] m = MEASURES.poll();
            measureForcedBefore = RenderStats.forced();
            RenderStats.force(true);
            RenderStats.reset();
            fpsSum = 0;
            fpsSamples = 0;
            measureLabel = (String) m[0];
            measureEnd = tick + (Integer) m[1];
            if (m[2] != null) {
                ((Runnable) m[2]).run();
            }
        }
        if (measureLabel != null) {
            if (tick % 20 == 0) {
                fpsSum += mc.getFps();
                fpsSamples++;
            }
            if (tick >= measureEnd) {
                double fps = fpsSamples == 0 ? 0 : fpsSum / fpsSamples;
                Bulwark.LOG.info("[Bulwark AUTOTEST] PERF {} | fps={} frameMs={} customRenderer={} | {}", measureLabel,
                        String.format(Locale.ROOT, "%.1f", fps), String.format(Locale.ROOT, "%.2f", fps > 0 ? 1000.0 / fps : 0),
                        BulwarkClientConfig.b(BulwarkClientConfig.CUSTOM_RENDERER, true), RenderStats.summary());
                RenderStats.force(measureForcedBefore);
                measureLabel = null;
            }
        }
    }

    public static void post(Runnable task) {
        TASKS.add(task);
    }

    public static void shieldRender(String option) {
        post(() -> {
            if (joinedBefore == null) {
                joinedBefore = BulwarkClientConfig.JOIN_TRIANGLES.get();
                lowGeometryBefore = BulwarkClientConfig.LOW_SHIELD_GEOMETRY.get();
            }
            switch (option) {
                case "joined" -> BulwarkClientConfig.JOIN_TRIANGLES.set(true);
                case "triangles" -> BulwarkClientConfig.JOIN_TRIANGLES.set(false);
                case "low" -> BulwarkClientConfig.LOW_SHIELD_GEOMETRY.set(true);
                case "high" -> BulwarkClientConfig.LOW_SHIELD_GEOMETRY.set(false);
                case "restore" -> restoreShieldRender();
                default -> throw new IllegalArgumentException("Unknown shield render option " + option);
            }
            Bulwark.LOG.info("[Bulwark AUTOTEST] shield render {} | joined={} lowGeometry={}", option,
                    BulwarkClientConfig.JOIN_TRIANGLES.get(), BulwarkClientConfig.LOW_SHIELD_GEOMETRY.get());
        });
    }

    private static void restoreShieldRender() {
        if (joinedBefore != null) {
            BulwarkClientConfig.JOIN_TRIANGLES.set(joinedBefore);
            BulwarkClientConfig.LOW_SHIELD_GEOMETRY.set(lowGeometryBefore);
            joinedBefore = null;
            lowGeometryBefore = null;
        }
    }

    public static void shaderPack(String pack) {
        post(() -> {
            boolean switched = IrisCompat.switchShaders(pack.equals("off") ? null : pack);
            Bulwark.LOG.info("[Bulwark AUTOTEST] shader-pack {} | switched={} inUse={}", pack, switched, FieldStage.shadersActive());
        });
    }

    public static void inspectHullSkin(BlockPos pos) {
        post(() -> {
            Minecraft mc = Minecraft.getInstance();
            var status = com.en001.bulwark.client.ClientCoreCache.get(pos);
            var shell = com.en001.bulwark.client.ClientFields.shell(pos);
            int triangles = shell == null ? 0 : shell.count();
            if (triangles > 0 && status != null && status.shapeType().equals("create_bulwark:hull_skin")) {
                com.en001.bulwark.core.FieldMetrics.inc("fixture:hull_skin_mesh");
            }
            Bulwark.LOG.info("[Bulwark AUTOTEST] client hull mesh {} | type={} triangles={}", pos,
                    status == null ? "-" : status.shapeType(), triangles);
        });
    }

    public static void packs(String csv) {
        post(() -> {
            Minecraft mc = Minecraft.getInstance();
            var repo = mc.getResourcePackRepository();
            java.util.List<String> ids = new java.util.ArrayList<>(repo.getSelectedIds());
            for (String folder : com.en001.bulwark.client.MatrixPacks.PACKS) {
                ids.remove(com.en001.bulwark.client.MatrixPacks.packId(folder));
            }
            if (!"none".equals(csv.trim())) {
                for (String folder : csv.split(",")) {
                    ids.add(com.en001.bulwark.client.MatrixPacks.packId(folder.trim()));
                }
            }
            repo.setSelected(ids);
            mc.reloadResourcePacks();
        });
    }

    public static void guiScale(int scale) {
        post(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.guiScale().set(scale);
            mc.resizeDisplay();
        });
    }

    public static void shotIn(int ticks, String name) {
        post(() -> {
            DUE.add(new long[]{tick + Math.max(0, ticks)});
            DUE_NAMES.add(name);
        });
    }

    public static void begin() {
        post(() -> {
            Minecraft mc = Minecraft.getInstance();
            hudWas = mc.options.hideGui;
            mc.options.hideGui = true;
            fovWas = mc.options.fov().get();
            mc.options.fov().set(70);
            RenderStats.force(true);
        });
    }

    public static void end() {
        post(() -> {
            restoreShieldRender();
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = hudWas;
            if (fovWas > 0) {
                mc.options.fov().set(fovWas);
            }
            RenderStats.force(false);
            setCustomRenderer(true);
        });
    }

    public static void hit(BlockPos core, Vec3 local, Vec3 normal, float damage, String name, int... frames) {
        post(() -> {
            ClientFieldEvents.on(new FieldEventPayload(core, FieldEventPayload.HIT, "create_bulwark:kinetic", damage,
                    (float) local.x, (float) local.y, (float) local.z, (float) normal.x, (float) normal.y, (float) normal.z, (byte) 0));
            for (int f : frames) {
                DUE.add(new long[]{tick + f});
                DUE_NAMES.add(name + String.format(Locale.ROOT, "_hit%02d", f));
            }
        });
    }

    public static void measure(String label, int ticks, Runnable before) {
        post(() -> MEASURES.add(new Object[]{label, ticks, before}));
    }

    public static void setCustomRenderer(boolean on) {
        try {
            BulwarkClientConfig.CUSTOM_RENDERER.set(on);
        } catch (Exception e) {
            Bulwark.LOG.warn("[Bulwark AUTOTEST] could not switch the renderer", e);
        }
    }

    public static void catalogCheck(String shotName) {
        post(() -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            mc.setScreen(new CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(),
                    mc.options.operatorItemsTab().get()));
        });
        post(() -> {
            Minecraft mc = Minecraft.getInstance();
            int total = 0, ours = 0;
            try {
                if (mc.screen instanceof CreativeModeInventoryScreen screen) {
                    var select = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
                    select.setAccessible(true);
                    select.invoke(screen, BulwarkRegistry.TAB.get());
                }
                for (ItemStack s : BulwarkRegistry.TAB.get().getDisplayItems()) {
                    total++;
                    if (Bulwark.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace())) {
                        ours++;
                    }
                }
            } catch (Throwable t) {
                Bulwark.LOG.error("[Bulwark AUTOTEST] creative tab check failed", t);
            }
            Bulwark.LOG.info("[Bulwark AUTOTEST] CATALOG creative tab items={} create_bulwark={}", total, ours);
            java.util.Set<net.minecraft.world.item.Item> shown = new java.util.HashSet<>();
            BulwarkRegistry.TAB.get().getDisplayItems().forEach(s -> shown.add(s.getItem()));
            java.util.List<String> missing = new java.util.ArrayList<>();
            for (var entry : BulwarkRegistry.REGISTRATE.getAll(net.minecraft.core.registries.Registries.ITEM)) {
                if (!shown.contains((net.minecraft.world.item.Item) entry.get())) {
                    missing.add(entry.getId().getPath());
                }
            }
            if (missing.isEmpty()) {
                Bulwark.LOG.info("[Bulwark AUTOTEST] PASS catalog: every registered item is in the creative tab");
            } else {
                Bulwark.LOG.error("[Bulwark AUTOTEST] FAIL catalog: missing from the creative tab: {}", missing);
            }
            if (ModList.get().isLoaded("jei")) {
                Bulwark.LOG.info("[Bulwark AUTOTEST] CATALOG jei {}", JeiAutoTestPlugin.filter("@bulwark"));
            }
            String jei = ModList.get().isLoaded("jei") ? JeiAutoTestPlugin.filter("@" + Bulwark.MOD_ID) : "jei not loaded";
            Bulwark.LOG.info("[Bulwark AUTOTEST] CATALOG jei {}", jei);
            DUE.add(new long[]{tick + 15});
            DUE_NAMES.add(shotName);
        });
    }

    public static void closeCatalog() {
        post(() -> {
            if (ModList.get().isLoaded("jei")) {
                JeiAutoTestPlugin.filter("");
            }
            Minecraft.getInstance().setScreen(null);
            Minecraft.getInstance().options.hideGui = true;
        });
    }
}
