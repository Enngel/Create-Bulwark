package dev.bulwarklab;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Mod("bulwark_lab")
@EventBusSubscriber(modid = "bulwark_lab", value = Dist.CLIENT)
public final class Director {
    private static final Deque<String> script = new ArrayDeque<>();
    private static final Map<BlockPos, Integer> supplies = new ConcurrentHashMap<>();
    private static boolean loaded, creating, finished;
    private static int wait, idle;
    private static final long[] frames = new long[20000];
    private static int count, perfTicks;
    private static long prev;
    private static String perfName;
    private static int burst, burstEvery, burstLeft;
    private static String burstName;
    private static final boolean REMOTE = Boolean.getBoolean("lab.join");
    private static String awaited;

    private static void log(String s) {
        System.out.println("LAB " + s);
    }

    @SubscribeEvent
    public static void supply(ServerTickEvent.Pre e) {
        supplies.forEach((pos, rate) -> {
            var level = e.getServer().overworld();
            if (!level.hasChunkAt(pos)) return;
            var in = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, Direction.NORTH);
            if (in != null) in.receiveEnergy(rate, false);
        });
    }

    @SubscribeEvent
    public static void chat(net.neoforged.neoforge.client.event.ClientChatReceivedEvent e) {
        String said = e.getMessage().getString().replace('\n', '|');
        log("chat " + said);
        if (awaited != null && said.contains(awaited)) awaited = null;
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post e) {
        drawnFrames++;
        if (perfName == null) return;
        long now = System.nanoTime();
        if (prev != 0 && count < frames.length) frames[count++] = now - prev;
        prev = now;
    }

    private static long drawnFrames, snapFrame = -1;

    private static void snap(Minecraft mc, String name) throws Exception {
        if (drawnFrames == snapFrame) log("STALE " + name + ": no new frame since the last picture");
        snapFrame = drawnFrames;
        File out = new File(mc.gameDirectory, "screenshots/" + name + ".png");
        out.getParentFile().mkdirs();
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(out);
        }
        log("snap " + name);
    }

    private static void create(Minecraft mc) {
        creating = true;
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_SENDCOMMANDFEEDBACK).set(true, null);
        mc.createWorldOpenFlows().createFreshLevel("lab", new LevelSettings("lab", GameType.CREATIVE, false, Difficulty.NORMAL,
                        true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(192867L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions(), new TitleScreen());
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (finished) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (!loaded) {
                loaded = true;
                for (String line : Files.readAllLines(Path.of("scene.txt"))) {
                    String s = line.strip();
                    if (!s.isEmpty() && !s.startsWith("#")) script.add(s);
                }
            }
            if (++idle > 20 * 60 * 9) throw new IllegalStateException("time limit");
            if (mc.getOverlay() != null) return;
            if (REMOTE && mc.level == null && mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen)
                throw new IllegalStateException("disconnected: " + mc.screen.getNarrationMessage().getString());
            boolean title = mc.screen instanceof TitleScreen;
            boolean other = !title && mc.screen != null && idle > 400;
            if (mc.level == null && !creating && !REMOTE && (title || other)) {
                if (other) log("start screen skipped: " + mc.screen.getClass().getName());
                log("GPU=" + GL11.glGetString(GL11.GL_RENDERER));
                create(mc);
                return;
            }
            if (mc.level == null || mc.player == null || (mc.getSingleplayerServer() == null && !REMOTE)) return;
            if (burstLeft > 0 && --burst <= 0) {
                burst = burstEvery;
                snap(mc, burstName + "_" + String.format(Locale.ROOT, "%02d", burstLeft--));
            }
            if (perfName != null) {
                if (--perfTicks > 0) return;
                report(mc);
            }
            if (wait > 0) {
                wait--;
                return;
            }
            while (!script.isEmpty() && wait == 0 && perfName == null && awaited == null) step(mc, script.poll());
            if (awaited != null) return;
            if (script.isEmpty() && wait == 0 && burstLeft == 0 && perfName == null) {
                finished = true;
                log("PASS");
                mc.stop();
            }
        } catch (Throwable t) {
            finished = true;
            log("FAIL " + t);
            t.printStackTrace(System.out);
            try {
                snap(mc, "failure");
            } catch (Exception ignored) {
            }
            mc.stop();
        }
    }

    private static void report(Minecraft mc) {
        long[] a = Arrays.copyOf(frames, count);
        Arrays.sort(a);
        double mean = Arrays.stream(a).average().orElse(0);
        long[] t = REMOTE ? new long[0] : mc.getSingleplayerServer().getTickTimesNanos().clone();
        Arrays.sort(t);
        log(String.format(Locale.ROOT, "perf %s frames=%d fps=%.1f ms p50=%.2f p95=%.2f p99=%.2f | server mspt p50=%.2f p95=%.2f p99=%.2f",
                perfName, count, mean == 0 ? 0 : 1e9 / mean, q(a, .5), q(a, .95), q(a, .99), q(t, .5), q(t, .95), q(t, .99)));
        perfName = null;
        if (watching) {
            cpu(true);
            reportDrawing(true);
        }
        reportSlow();
    }

    private static final Map<String, Integer> SLOW = new ConcurrentHashMap<>();
    private static volatile int slowTicks, slowSamples;
    private static boolean watching;

    private static void watch(net.minecraft.server.MinecraftServer server, int limitMs) {
        Thread watched = server.getRunningThread();
        Thread watcher = new Thread(() -> {
            java.util.List<StackTraceElement[]> tick = new java.util.ArrayList<>();
            long begun = 0;
            int number = -1;
            while (watched.isAlive()) {
                try {
                    Thread.sleep(2);
                } catch (InterruptedException e) {
                    return;
                }
                StackTraceElement[] stack = watched.getStackTrace();
                boolean idle = Arrays.stream(stack).anyMatch(f -> f.getMethodName().equals("waitUntilNextTick") || f.getMethodName().equals("managedBlock"));
                long now = System.nanoTime();
                if (idle || server.getTickCount() != number) {
                    if (!tick.isEmpty() && now - begun > limitMs * 1_000_000L) {
                        slowTicks++;
                        slowSamples += tick.size();
                        tick.forEach(t -> Arrays.stream(t).map(f -> f.getClassName().replaceAll(".*\\.", "") + "." + f.getMethodName()).distinct()
                                .forEach(m -> SLOW.merge(m, 1, Integer::sum)));
                    }
                    tick.clear();
                    number = server.getTickCount();
                    begun = now;
                }
                if (!idle) {
                    tick.add(stack);
                }
            }
        }, "lab watcher");
        watcher.setDaemon(true);
        watcher.start();
    }

    private static final Map<Long, Long> CPU = new java.util.HashMap<>();
    private static long cpuAll, cpuSince;

    private static void cpu(boolean print) {
        var threads = java.lang.management.ManagementFactory.getThreadMXBean();
        var system = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        long now = System.nanoTime(), all = system.getProcessCpuTime();
        double span = Math.max(1, now - cpuSince) / 100.0;
        Map<String, Long> used = new java.util.HashMap<>();
        for (long id : threads.getAllThreadIds()) {
            var info = threads.getThreadInfo(id);
            long t = threads.getThreadCpuTime(id);
            Long before = CPU.put(id, t);
            if (info != null && t > 0) {
                used.merge(info.getThreadName().replaceAll("[-#]?\\d+$", ""), t - (before == null ? 0 : before), Long::sum);
            }
        }
        if (print) {
            log(String.format(Locale.ROOT, "cpu all %.0f%%, java %.0f%%, machine %.0f%% of %d cores: ", (all - cpuAll) / span,
                    used.values().stream().mapToLong(x -> x).sum() / span, system.getCpuLoad() * 100, system.getAvailableProcessors())
                    + used.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(8)
                    .map(e -> e.getKey() + String.format(Locale.ROOT, " %.0f%%", e.getValue() / span)).collect(java.util.stream.Collectors.joining(", ")));
        }
        cpuAll = all;
        cpuSince = now;
    }

    private static final Map<String, Integer> DRAWN = new ConcurrentHashMap<>();
    private static volatile int drawnSamples;

    private static void watchDrawing(Thread drawing) {
        Thread watcher = new Thread(() -> {
            while (drawing.isAlive()) {
                try {
                    Thread.sleep(4);
                } catch (InterruptedException e) {
                    return;
                }
                if (perfName != null) {
                    drawnSamples++;
                    StackTraceElement[] stack = drawing.getStackTrace();
                    if (Arrays.stream(stack).noneMatch(f -> f.getClassName().startsWith("com.en001"))) {
                        continue;
                    }
                    Arrays.stream(stack).filter(f -> f.getClassName().startsWith("com.en001") || f.getClassName().startsWith("com.mojang.blaze3d"))
                            .map(f -> f.getClassName().replaceAll(".*\\.", "") + "." + f.getMethodName()).distinct()
                            .forEach(m -> DRAWN.merge(m, 1, Integer::sum));
                }
            }
        }, "lab drawing watcher");
        watcher.setDaemon(true);
        watcher.start();
    }

    private static void reportDrawing(boolean print) {
        int all = Math.max(1, drawnSamples);
        if (print) {
            DRAWN.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(45).filter(e -> e.getValue() * 200 > all)
                    .forEach(e -> log(String.format(Locale.ROOT, "drawing %4.1f%% %s", 100.0 * e.getValue() / all, e.getKey())));
        }
        DRAWN.clear();
        drawnSamples = 0;
    }

    private static void reportSlow() {
        reportSlow(true);
    }

    private static void reportSlow(boolean print) {
        if (print && slowSamples > 0) {
            int all = slowSamples;
            log("slow ticks " + slowTicks + ", samples " + all);
            SLOW.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(40)
                    .forEach(e -> log(String.format(Locale.ROOT, "slow %3d%% %s", 100 * e.getValue() / all, e.getKey())));
        }
        SLOW.clear();
        slowTicks = slowSamples = 0;
    }

    private static double q(long[] a, double p) {
        return a.length == 0 ? 0 : a[Math.min(a.length - 1, (int) (a.length * p))] / 1e6;
    }

    private static Object get(Class<?> c, Object o, String name) {
        try {
            var f = c.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            return "?" + name;
        }
    }

    private static void field(Minecraft mc, BlockPos p, String wanted) throws Exception {
        var server = mc.getSingleplayerServer();
        String there = REMOTE ? "remote" : server.submit(() -> {
            var level = server.overworld();
            var player = server.getPlayerList().getPlayers().getFirst();
            var chunk = new net.minecraft.world.level.ChunkPos(p);
            if (!(level.getBlockEntity(p) instanceof com.en001.bulwark.core.BulwarkCoreHolder h)) return "no generator";
            Object core = h.bulwark$assembly();
            var full = h.bulwark$assembly();
            log(String.format(Locale.ROOT, "perk now=%d %s level=%.2f integrity=%.1f/%.0f pulse=%.0f fe=%s temp=%.1f lockout=%s cold=%s", level.getGameTime(),
                    full.shape().perk() == null ? "none" : full.shape().perk().id(), full.perkShown(level.getGameTime()), full.integrity(), full.maxIntegrity(),
                    full.fcStored(), get(core.getClass(), core, "feStored"), full.temperature(), get(core.getClass(), core, "lockoutTicks"), get(core.getClass(), core, "coldStartTicks")));
            return "state=" + get(core.getClass(), core, "state") + " lastSync=" + get(core.getClass(), core, "lastSyncTick") + " now=" + level.getGameTime()
                    + " lit=" + level.getBlockState(p).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                    + " tracking=" + level.getChunkSource().chunkMap.getPlayers(chunk, false).size()
                    + " inView=" + player.getChunkTrackingView().contains(chunk) + " pending=" + player.connection.chunkSender.isPending(chunk.toLong())
                    + " playerChunk=" + player.chunkPosition() + " viewCentre=" + player.getLastSectionPos().chunk();
        }).join();
        var status = com.en001.bulwark.client.ClientCoreCache.get(p);
        var be = mc.level.getBlockEntity(p);
        Object globals = get(net.minecraft.client.renderer.LevelRenderer.class, mc.levelRenderer, "globalBlockEntities");
        Object states = get(Class.forName("com.en001.bulwark.client.visual.FieldRenderer"), null, "STATES");
        Object st = states instanceof Map<?, ?> m ? m.get(be) : null;
        log("field server " + there);
        String here = "field client now=" + mc.level.getGameTime() + " status=" + (status == null ? null : com.en001.bulwark.core.CoreState.values()[status.state()] + "/" + status.integrity() + " class=" + status.generatorClass())
                + " be=" + (be != null) + " lit=" + mc.level.getBlockState(p).getOptionalValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                + " global=" + (globals instanceof java.util.Collection<?> c ? c.contains(be) : globals) + " drawn=" + (st != null)
                + " fps=" + mc.getFps();
        log(here);
        if (!wanted.isEmpty() && !java.util.regex.Pattern.compile(wanted).matcher(here).find()) throw new IllegalStateException("the client's field is not " + wanted);
    }

    private static double d(String s) {
        return Double.parseDouble(s);
    }

    private static BlockPos pos(String[] w, int i) {
        return new BlockPos(Integer.parseInt(w[i]), Integer.parseInt(w[i + 1]), Integer.parseInt(w[i + 2]));
    }

    private static boolean hearing;

    @SubscribeEvent
    static void onSound(net.neoforged.neoforge.client.event.sound.PlaySoundEvent e) {
        var s = e.getSound();
        if (hearing && s != null && !s.getLocation().getNamespace().equals("minecraft")) {
            var mc = Minecraft.getInstance();
            boolean known = mc.getSoundManager().getSoundEvent(s.getLocation()) != null;
            log("sound " + s.getLocation() + (known ? "" : " UNKNOWN") + " loop=" + s.isLooping() + " at=" + (mc.level == null ? -1 : mc.level.getGameTime())
                    + String.format(java.util.Locale.ROOT, " pos=%.1f,%.1f,%.1f", s.getX(), s.getY(), s.getZ()));
        }
    }

    private static void step(Minecraft mc, String line) throws Exception {
        String[] w = line.split("\\s+");
        var server = mc.getSingleplayerServer();
        switch (w[0]) {
            case "wait" -> wait = Integer.parseInt(w[1]);
            case "slow" -> {
                watching = true;
                watchDrawing(Thread.currentThread());
                watch(mc.getSingleplayerServer(), Integer.parseInt(w[1]));
            }
            case "await" -> {
                int left = Integer.parseInt(w[1]);
                Path file = Path.of(w[2]);
                String text = line.substring(line.indexOf(w[2]) + w[2].length()).strip();
                boolean there;
                try {
                    there = Files.exists(file) && Files.readString(file).contains(text);
                } catch (java.io.IOException e) {
                    there = false;
                }
                if (there || left <= 0) {
                    log("await " + text + (there ? " with " + left + " ticks left" : ": never came"));
                } else {
                    script.addFirst("await " + (left - 5) + " " + w[2] + " " + text);
                    wait = 5;
                }
            }
            case "cmd" -> {
                String c = line.substring(4).strip();
                if (REMOTE) {
                    mc.player.connection.sendCommand(c);
                    return;
                }
                server.submit(() -> {
                    ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                    server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4), c);
                }).join();
            }
            case "ask" -> {
                String c = line.substring(4).strip();
                server.submit(() -> {
                    ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                    server.getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(4).withSource(new net.minecraft.commands.CommandSource() {
                        public void sendSystemMessage(net.minecraft.network.chat.Component m) {
                            log("answer " + c + " -> " + m.getString());
                        }

                        public boolean acceptsSuccess() {
                            return true;
                        }

                        public boolean acceptsFailure() {
                            return true;
                        }

                        public boolean shouldInformAdmins() {
                            return false;
                        }
                    }), c);
                }).join();
            }
            case "loadbe" -> {
                BlockPos p = pos(w, 1);
                String nbt = line.substring(line.indexOf('{'));
                server.submit(() -> {
                    try {
                        var level = server.overworld();
                        var be = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(p, level.getBlockState(p), net.minecraft.nbt.TagParser.parseTag(nbt), level.registryAccess());
                        level.setBlockEntity(be);
                        log("loadbe " + be.getClass().getSimpleName() + " saved as " + be.saveWithFullMetadata(level.registryAccess()));
                    } catch (Exception e) {
                        log("loadbe failed: " + e);
                    }
                }).join();
            }
            case "stranger" -> {
                BlockPos p = pos(w, 2);
                server.submit(() -> {
                    var level = server.overworld();
                    var who = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(new java.util.UUID(7, 7), "Stranger"));
                    who.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    who.setPos(p.getX() + .5, p.getY() + 1, p.getZ() + 2.5);
                    if (w[1].equals("set")) {
                        var box = ((com.simibubi.create.foundation.blockEntity.SmartBlockEntity) level.getBlockEntity(p)).getAllBehaviours().stream()
                                .filter(b -> b instanceof com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour)
                                .map(b -> (com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour) b).toList().get(Integer.parseInt(w[5]));
                        String before = box.getValueSettings().toString();
                        box.setValueSettings(who, new com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings(
                                Integer.parseInt(w[6]), Integer.parseInt(w[7])), false);
                        log("stranger set " + before + " -> " + box.getValueSettings());
                        return;
                    }
                    Direction f = Direction.byName(w[5]);
                    var item = net.minecraft.world.item.ItemStack.EMPTY;
                    if (w.length > 6) {
                        try {
                            var parsed = new net.minecraft.commands.arguments.item.ItemParser(level.registryAccess()).parse(new com.mojang.brigadier.StringReader(w[6]));
                            item = new net.minecraft.world.item.ItemStack(parsed.item(), 1, parsed.components());
                        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                            log("stranger has no such item: " + e.getMessage());
                        }
                    }
                    who.setItemInHand(InteractionHand.MAIN_HAND, item);
                    Vec3 hit = Vec3.atCenterOf(p).add(Vec3.atLowerCornerOf(f.getNormal()).scale(.5));
                    var r = who.gameMode.useItemOn(who, level, who.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(hit, f, p, false));
                    log("stranger use " + r + ", in front now " + level.getBlockState(p.relative(f)).getBlock());
                }).join();
            }
            case "cam" -> {
                Vec3 eye = new Vec3(d(w[1]), d(w[2]), d(w[3])), at = new Vec3(d(w[4]), d(w[5]), d(w[6])), v = at.subtract(eye);
                float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
                float pitch = (float) -Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z)));
                if (REMOTE) {
                    mc.player.getAbilities().flying = true;
                    mc.player.onUpdateAbilities();
                    mc.player.connection.sendCommand(String.format(Locale.ROOT, "tp @s %.3f %.3f %.3f %.2f %.2f", eye.x, eye.y - mc.player.getEyeHeight(), eye.z, yaw, pitch));
                    wait = 20;
                    return;
                }
                server.submit(() -> {
                    ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    p.teleportTo(p.serverLevel(), eye.x, eye.y - p.getEyeHeight(), eye.z, yaw, pitch);
                    p.setDeltaMovement(Vec3.ZERO);
                }).join();
                wait = 3;
            }
            case "sounds" -> hearing = w[1].equals("on");
            case "fov" -> mc.options.fov().set(Integer.parseInt(w[1]));
            case "render" -> mc.options.renderDistance().set(Integer.parseInt(w[1]));
            case "hud" -> mc.options.hideGui = w[1].equals("off");
            case "snap" -> snap(mc, w[1]);
            case "burst" -> {
                burstName = w[1];
                burstLeft = Integer.parseInt(w[2]);
                burstEvery = Integer.parseInt(w[3]);
                burst = 0;
            }
            case "fe" -> {
                BlockPos p = pos(w, 1);
                int rate = Integer.parseInt(w[4]);
                if (rate == 0) supplies.remove(p);
                else supplies.put(p, rate);
            }
            case "fuel" -> {
                BlockPos p = pos(w, 1);
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(w[4]));
                int n = Integer.parseInt(w[5]);
                server.submit(() -> {
                    var in = server.overworld().getCapability(Capabilities.ItemHandler.BLOCK, p, Direction.UP);
                    var left = in == null ? null : net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(in, new net.minecraft.world.item.ItemStack(item, n), false);
                    log("fuel left=" + left);
                }).join();
            }
            case "field" -> field(mc, pos(w, 1), String.join(" ", Arrays.copyOfRange(w, 4, w.length)));
            case "stores" -> log("stores " + server.submit(() -> {
                StringBuilder b = new StringBuilder("tick=" + server.overworld().getGameTime());
                for (int i = 1; i + 2 < w.length; i += 3) {
                    b.append(" | ").append(w[i]).append(' ').append(w[i + 1]).append(' ').append(w[i + 2]).append(": ")
                            .append(server.overworld().getBlockEntity(pos(w, i)) instanceof com.en001.bulwark.core.BulwarkCoreHolder h
                                    ? String.format(Locale.ROOT, "fe=%.1f/%.0f %s", get(h.bulwark$assembly().getClass(), h.bulwark$assembly(), "feStored"),
                                            h.bulwark$assembly().feCapacity(), h.bulwark$assembly().state()) : "none");
                }
                return b.toString();
            }).join());
            case "reopen" -> {
                mc.level.disconnect();
                mc.disconnect(new TitleScreen());
                mc.createWorldOpenFlows().openWorld("lab", () -> log("FAIL the world did not open again"));
                wait = 60;
                log("reopened");
            }
            case "use" -> {
                BlockPos p = pos(w, 1);
                Direction f = Direction.byName(w[4]);
                Vec3 hit = Vec3.atCenterOf(p).add(Vec3.atLowerCornerOf(f.getNormal()).scale(.5));
                log("use " + mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(hit, f, p, false)));
            }
            case "useitem" -> log("useitem " + mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
            case "chat" -> mc.player.connection.sendChat(line.substring(5).strip());
            case "hear" -> awaited = line.substring(5).strip();
            case "slot" -> mc.player.getInventory().selected = Integer.parseInt(w[1]);
            case "close" -> {
                if (mc.screen != null) mc.screen.onClose();
            }
            case "click" -> {
                if (mc.screen == null) throw new IllegalStateException("no screen to click");
                mc.screen.mouseClicked(d(w[1]), d(w[2]), 0);
                mc.screen.mouseReleased(d(w[1]), d(w[2]), 0);
            }
            case "hover" -> {
                var win = mc.getWindow();
                try {
                    for (int i = 0; i < 2; i++) {
                        var f = net.minecraft.client.MouseHandler.class.getDeclaredField(i == 0 ? "xpos" : "ypos");
                        f.setAccessible(true);
                        f.setDouble(mc.mouseHandler, i == 0 ? win.getScreenWidth() / 2.0 + d(w[1]) * win.getScreenWidth() / win.getGuiScaledWidth()
                                : win.getScreenHeight() / 2.0 + d(w[2]) * win.getScreenHeight() / win.getGuiScaledHeight());
                    }
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            }
            case "press" -> {
                String text = line.substring(6).strip();
                var b = mc.screen.children().stream().filter(x -> x instanceof net.minecraft.client.gui.components.Button y && y.getMessage().getString().contains(text)).findFirst();
                log("press " + text + (b.isPresent() ? "" : ": no such button"));
                b.ifPresent(x -> ((net.minecraft.client.gui.components.Button) x).onPress());
            }
            case "screen" -> log("screen " + (mc.screen == null ? "-" : mc.screen.getClass().getSimpleName() + " " + mc.screen.width + "x" + mc.screen.height));
            case "inventory" -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
            case "ponder" -> mc.setScreen(net.createmod.ponder.foundation.ui.PonderUI.of(net.minecraft.resources.ResourceLocation.parse(w[1])));
            case "perf" -> {
                perfName = w[1];
                perfTicks = Integer.parseInt(w[2]);
                reportSlow(false);
                if (watching) {
                    cpu(false);
                    reportDrawing(false);
                }
                count = 0;
                prev = 0;
            }
            default -> throw new IllegalArgumentException("unknown instruction: " + line);
        }
    }
}
