package com.en001.bulwark.test;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.visual.FieldStage;
import com.en001.bulwark.client.visual.IrisCompat;
import com.en001.bulwark.content.module.PatternProjectorBlockEntity;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class ShaderAutoTest {
    private static final double RADIUS = 14;
    private static final String[][] PACKS = {{"off", null}, {"complementary", "ComplementaryReimagined_r5.8.1.zip"},
            {"bsl", "BSL_v10.1.1.zip"}};
    private static final int PACK_WAIT = 400;
    private static final int VIEW_TICKS = 30;

    private record Step(long at, Runnable action) {
    }

    private final List<Step> steps = new ArrayList<>();
    private final ServerLevel level;
    private final ServerPlayer player;
    private final BlockPos gen;
    private final String prefix;
    private final Map<BlockPos, BlockState> saved = new LinkedHashMap<>();
    private int next;
    private long end;
    private long start = -1;
    private long waitStart = -1;

    ShaderAutoTest(ServerLevel level, ServerPlayer player, BlockPos gen, String prefix) {
        this.level = level;
        this.player = player;
        this.gen = gen;
        this.prefix = prefix;
        script();
    }

    boolean step(long in) {
        if (start < 0) {
            if (waitStart < 0) {
                waitStart = in;
                setRadius(RADIUS);
            }
            CoreAssembly a = assembly();
            boolean ready = a != null && level.getBlockEntity(gen) instanceof BulwarkGeneratorBlockEntity sg && sg.bulwark$isActive()
                    && a.state().projecting() && a.coldStartRemaining() == 0;
            if (!ready && in - waitStart < 1200) {
                return false;
            }
            log("shader check starts after " + (in - waitStart) + " ticks" + (ready ? "" : " (field not ready)"));
            start = in;
        }
        CoreAssembly a = assembly();
        if (a != null) {
            a.setIntegrityFraction(1.0);
        }
        long t = in - start;
        while (next < steps.size() && steps.get(next).at() <= t) {
            steps.get(next++).action().run();
        }
        return t > end;
    }

    private record Group(int pack, boolean late, int depth, String type, String style, int[] views) {
    }

    private static final String[] DEPTH_NAMES = {"nodepth", "mask", "film", "auto"};
    private static final String[] NEW_STYLES = {"deflector_screen", "kinetic_barrier", "glass_bubble", "riveted_bulkhead"};

    private void script() {
        List<Group> groups = new ArrayList<>();
        int[] all = {0, 2, 1, 3};
        int[] two = {2, 1};
        for (int depth : new int[]{0, 1, 2}) {
            for (boolean late : new boolean[]{false, true}) {
                groups.add(new Group(1, late, depth, "aegis_umbrella", "", all));
            }
        }
        groups.add(new Group(1, false, 0, "dome", "", two));
        groups.add(new Group(1, false, 1, "dome", "", two));
        groups.add(new Group(1, true, 1, "dome", "", two));
        groups.add(new Group(1, true, 2, "dome", "", two));
        for (String st : NEW_STYLES) {
            groups.add(new Group(1, true, 3, "dome", "create_bulwark:" + st, new int[]{4}));
        }
        groups.add(new Group(2, false, 0, "aegis_umbrella", "", new int[]{2, 1, 0}));
        groups.add(new Group(2, false, 1, "aegis_umbrella", "", new int[]{2, 1, 0}));
        groups.add(new Group(2, true, 1, "aegis_umbrella", "", new int[]{2, 1, 0}));
        groups.add(new Group(2, true, 2, "aegis_umbrella", "", new int[]{2, 1, 0}));
        groups.add(new Group(0, false, 0, "aegis_umbrella", "", two));
        groups.add(new Group(0, true, 3, "aegis_umbrella", "", two));
        for (String st : NEW_STYLES) {
            groups.add(new Group(0, true, 3, "dome", "create_bulwark:" + st, new int[]{4}));
        }

        long t = 1;
        at(t, () -> {
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            command("weather clear 100000");
            command("time set 6000");
            placeWater();
            BlockPos projector = gen.offset(1, -1, 0);
            if (!(level.getBlockEntity(projector) instanceof PatternProjectorBlockEntity)) {
                saved.putIfAbsent(projector.immutable(), level.getBlockState(projector));
                level.setBlock(projector, BulwarkRegistry.PATTERN_PROJECTOR.getDefaultState(), 3);
            }
            AutoTestClient.begin();
        });
        t += 40;
        int pack = -1;
        String type = "";
        String style = "?";
        for (Group g : groups) {
            if (g.pack() != pack) {
                int p = g.pack();
                at(t, () -> AutoTestClient.post(() -> log("shaders -> " + PACKS[p][0] + ": "
                        + (IrisCompat.switchShaders(PACKS[p][1]) ? "ok" : "not available"))));
                t += PACK_WAIT;
                pack = p;
            }
            if (!g.type().equals(type) || !g.style().equals(style)) {
                String ty = g.type(), sty = g.style();
                at(t, () -> {
                    pose(centre().add(3, 2, 1), centre().add(-8, 10, 2));
                    command("bulwark shape " + ty);
                    applyStyle(sty);
                });
                t += 100;
                type = ty;
                style = sty;
            }
            boolean late = g.late();
            int depth = g.depth();
            at(t, () -> AutoTestClient.post(() -> {
                FieldStage.setLate(late);
                FieldStage.setDepthMode(depth == 3 ? -1 : depth);
            }));
            t += 4;
            for (int v : g.views()) {
                at(t, () -> {
                    command(v == 3 ? "time set 18000" : "time set 6000");
                    Vec3[] p = view(v);
                    pose(p[0], p[1]);
                });
                String what = g.style().isEmpty() ? g.type() : g.style().substring(g.style().indexOf(':') + 1);
                String shot = String.format(Locale.ROOT, "%s_%s_%s_%s_%s_%s", prefix, what, PACKS[g.pack()][0],
                        late ? "late" : "be", DEPTH_NAMES[depth], VIEW_NAMES[v]);
                at(t + VIEW_TICKS, () -> AutoTestClient.shotIn(0, shot));
                t += VIEW_TICKS + 10;
            }
        }
        at(t, () -> AutoTestClient.post(() -> {
            FieldStage.setLate(true);
            FieldStage.setDepthMode(-1);
            log("shaders restored to Complementary: " + IrisCompat.switchShaders(PACKS[1][1]));
        }));
        at(t + 20, () -> {
            command("time set 6000");
            applyStyle("");
            restoreWater();
            AutoTestClient.end();
        });
        end = t + 60;
    }

    private void applyStyle(String style) {
        if (level.getBlockEntity(gen.offset(1, -1, 0)) instanceof PatternProjectorBlockEntity pp) {
            pp.apply(style, -1, 1f, 1f, 1f);
        }
    }

    private static final String[] VIEW_NAMES = {"inside_up", "outside_water", "low_rim", "inside_up_night", "style"};

    private Vec3[] view(int view) {
        Vec3 c = centre();
        return switch (view) {
            case 0, 3 -> new Vec3[]{c.add(3, 2, 1), c.add(-8, 11, 2)};
            case 1 -> new Vec3[]{c.add(-RADIUS - 14, 6, 0), c.add(0, 3, 0)};
            case 2 -> new Vec3[]{c.add(-RADIUS - 4, 1.2, -6), c.add(RADIUS, 4, 4)};
            default -> new Vec3[]{c.add(-RADIUS * 2.2, RADIUS * 0.8, -RADIUS * 0.9), c.add(0, RADIUS * 0.3, 0)};
        };
    }

    private void placeWater() {
        BlockPos base = gen.offset((int) RADIUS + 3, -1, -8);
        for (int dx = 0; dx < 14; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                BlockPos p = base.offset(dx, 0, dz);
                saved.put(p.immutable(), level.getBlockState(p));
                level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
                BlockPos above = p.above();
                if (!level.getBlockState(above).isAir()) {
                    saved.put(above.immutable(), level.getBlockState(above));
                    level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        log("water pool placed at " + base.toShortString());
    }

    private void restoreWater() {
        for (Map.Entry<BlockPos, BlockState> e : saved.entrySet()) {
            level.setBlock(e.getKey(), e.getValue(), 2);
        }
        log("restored " + saved.size() + " blocks around the water pool");
        saved.clear();
    }

    private Vec3 centre() {
        return Vec3.atLowerCornerOf(gen).add(0.5, 0.5, 0.5);
    }

    private void pose(Vec3 eye, Vec3 target) {
        double eyeHeight = player.getEyeHeight();
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        player.teleportTo(level, eye.x, eye.y - eyeHeight, eye.z, Set.of(), yaw, pitch);
    }

    private void command(String cmd) {
        try {
            level.getServer().getCommands().performPrefixedCommand(
                    player.createCommandSourceStack().withPermission(4).withSuppressedOutput(), cmd);
        } catch (Exception e) {
            log("command failed: " + cmd + " (" + e + ")");
        }
    }

    private void setRadius(double radius) {
        try {
            if (level.getBlockEntity(gen) instanceof BulwarkGeneratorBlockEntity sg) {
                sg.bulwark$assembly().setClassRadius(radius);
                sg.setChanged();
            }
        } catch (Exception e) {
            log("could not set the ground radius: " + e);
        }
    }

    private CoreAssembly assembly() {
        return level.getBlockEntity(gen) instanceof BulwarkCoreHolder h ? h.bulwark$assembly() : null;
    }

    private void at(long tick, Runnable action) {
        steps.add(new Step(tick, action));
    }

    private static void log(String msg) {
        Bulwark.LOG.info("[Bulwark AUTOTEST] " + msg);
    }
}
