package com.en001.bulwark.test;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.module.PatternProjectorBlockEntity;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.registry.BulwarkRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class VisualAutoTest {
    static final double RADIUS = 12;
    private static final String[] STYLES = com.en001.bulwark.visual.StyleIds.BUILT_IN.toArray(String[]::new);
    private static final String[] VIEWS = {"outside", "close", "top", "inside"};
    private static final int VIEW_TICKS = 70;
    private static final int[] HIT_FRAMES = {1, 3, 6, 10, 15, 22};

    private record Step(long at, Runnable action) {
    }

    private final List<Step> steps = new ArrayList<>();
    private final ServerLevel level;
    private final ServerPlayer player;
    private final BlockPos gen;
    private final BlockPos site;
    private final String prefix;
    private int next;
    private long end;
    private long start = -1;
    private long waitStart = -1;

    VisualAutoTest(ServerLevel level, ServerPlayer player, BlockPos gen, BlockPos site, String prefix) {
        this.level = level;
        this.player = player;
        this.gen = gen;
        this.site = site;
        this.prefix = prefix;
        script();
    }

    boolean step(long in) {
        if (start < 0) {
            if (waitStart < 0) {
                waitStart = in;
                look(0);
                setRadius(gen, RADIUS);
            }
            CoreAssembly a = assembly(gen);
            boolean ready = a != null && level.getBlockEntity(gen) instanceof BulwarkGeneratorBlockEntity sg && sg.bulwark$isActive()
                    && a.state().projecting() && a.coldStartRemaining() == 0;
            if (!ready && in - waitStart < 1200) {
                return false;
            }
            log("visual autotest starts after " + (in - waitStart) + " ticks" + (ready ? "" : " (field not ready)"));
            start = in;
        }
        long t = in - start;
        while (next < steps.size() && steps.get(next).at() <= t) {
            steps.get(next++).action().run();
        }
        return t > end;
    }

    private void script() {
        long t = 1;
        at(t, () -> {
            log("visual autotest: radius " + RADIUS + ", prefix " + prefix);
            BlockPos projector = site.offset(1, -1, 0);
            if (!(level.getBlockEntity(projector) instanceof PatternProjectorBlockEntity)) {
                level.setBlock(projector, BulwarkRegistry.PATTERN_PROJECTOR.getDefaultState(), 3);
            }
            setRadius(gen, RADIUS);
            assembly(gen).forceRescan();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            level.setDayTime(6000);
            level.setWeatherParameters(12000, 0, false, false);
            AutoTestClient.begin();
        });
        t += 100;
        for (String style : STYLES) {
            String s = style.substring(style.indexOf(':') + 1);
            long styleStart = t;
            at(styleStart, () -> {
                applyStyle(site.offset(1, -1, 0), style);
                assembly(gen).setIntegrityFraction(1.0);
            });
            for (int v = 0; v < VIEWS.length; v++) {
                final int view = v;
                long v0 = styleStart + 20 + (long) v * VIEW_TICKS;
                at(v0, () -> look(view));
                at(v0 + 30, () -> AutoTestClient.shotIn(0, name(s, VIEWS[view], "idle")));
                at(v0 + 34, () -> {
                    Vec3[] hit = hitPoint(view);
                    AutoTestClient.hit(gen, hit[0], hit[1], 150f, name(s, VIEWS[view], ""), HIT_FRAMES);
                });
            }
            t = styleStart + 20 + (long) VIEWS.length * VIEW_TICKS + 10;
        }
        long multi = t;
        at(multi, () -> {
            applyStyle(site.offset(1, -1, 0), STYLES[0]);
            for (int side : new int[]{-1, 1}) {
                extraField(side);
            }
        });
        at(multi + 220, () -> {
            Vec3 c = centre();
            pose(c.add(-46, 22, 0), c.add(-4, 2, 0));
        });
        at(multi + 260, () -> {
            AutoTestClient.shotIn(0, name("deflector_screen", "multi", "idle"));
            AutoTestClient.measure(prefix + " three fields, Bulwark renderer", 200, () -> AutoTestClient.setCustomRenderer(true));
            AutoTestClient.measure(prefix + " three fields, base renderer", 200, () -> AutoTestClient.setCustomRenderer(false));
            AutoTestClient.measure(prefix + " (renderer back on)", 1, () -> AutoTestClient.setCustomRenderer(true));
        });
        at(multi + 480, () -> AutoTestClient.shotIn(30, name("deflector_screen", "multi", "base_renderer")));
        at(multi + 700, () -> look(1));
        at(multi + 720, () -> AutoTestClient.measure(prefix + " one field from the shell", 160, null));
        long collapse = multi + 900;
        at(collapse, () -> {
            assembly(gen).setIntegrityFraction(1.0);
            look(0);
        });
        at(collapse + 40, () -> {
            CoreAssembly a = assembly(gen);
            if (level.getBlockEntity(gen) instanceof BulwarkCoreHolder h) {
                a.collapse(level, level.getBlockEntity(gen), h, "visual autotest");
            }
            for (int f : new int[]{1, 3, 6, 10, 14, 18, 22}) {
                AutoTestClient.shotIn(f, name("deflector_screen", "outside", String.format(java.util.Locale.ROOT, "collapse%02d", f)));
            }
        });
        long catalog = collapse + 120;
        at(catalog, () -> AutoTestClient.catalogCheck(prefix + "_catalog_creative_jei"));
        at(catalog + 60, AutoTestClient::closeCatalog);
        at(catalog + 80, () -> {
            AutoTestClient.end();
            restoreExtraFields();
        });
        end = catalog + 120;
    }

    private void at(long tick, Runnable action) {
        steps.add(new Step(tick, action));
    }

    private String name(String style, String view, String what) {
        return prefix + "_" + style + "_" + view + (what.isEmpty() ? "" : "_" + what);
    }

    private Vec3 centre() {
        return Vec3.atLowerCornerOf(gen).add(0.5, 0.5, 0.5);
    }

    private Vec3[] view(int view) {
        Vec3 c = centre();
        double r = RADIUS;
        return switch (view) {
            case 0 -> new Vec3[]{c.add(-27, 6, -3), c.add(0, 4, 0)};
            case 1 -> {
                Vec3 dir = new Vec3(-0.85, 0.45, -0.28).normalize();
                Vec3 on = new Vec3(-0.45, 0.55, -0.70).normalize();
                yield new Vec3[]{c.add(dir.scale(r + 1.5)), c.add(on.scale(r))};
            }
            case 2 -> new Vec3[]{c.add(0.01, r + 18, 0), c};
            default -> new Vec3[]{c.add(2, 1.6, 0), c.add(-10, 6, 3)};
        };
    }

    private void look(int view) {
        Vec3[] v = view(view);
        pose(v[0], v[1]);
    }

    private void pose(Vec3 eye, Vec3 target) {
        double eyeHeight = player.getEyeHeight();
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        player.teleportTo(level, eye.x, eye.y - eyeHeight, eye.z, Set.of(), yaw, pitch);
    }

    private Vec3[] hitPoint(int view) {
        Vec3[] v = view(view);
        Vec3 c = centre();
        Vec3 d = v[1].subtract(v[0]).normalize();
        Vec3 oc = v[0].subtract(c);
        double b = oc.dot(d), cc = oc.dot(oc) - RADIUS * RADIUS, disc = b * b - cc;
        Vec3 world;
        if (disc < 0) {
            world = c.add(v[1].subtract(c).normalize().scale(RADIUS));
        } else {
            double t = cc > 0 ? -b - Math.sqrt(disc) : -b + Math.sqrt(disc);
            world = v[0].add(d.scale(t));
        }
        if (world.y < c.y + 0.5) {
            world = c.add(new Vec3(world.x - c.x, 0.5, world.z - c.z).normalize().scale(RADIUS));
        }
        Vec3 n = world.subtract(c).normalize();
        return new Vec3[]{world.subtract(Vec3.atLowerCornerOf(gen)), n};
    }

    private final java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> saved = new java.util.LinkedHashMap<>();

    private void restoreExtraFields() {
        java.util.List<BlockPos> order = new java.util.ArrayList<>(saved.keySet());
        java.util.Collections.reverse(order);
        for (BlockPos p : order) {
            level.setBlock(p, saved.get(p), 3);
        }
        log("restored " + saved.size() + " blocks of the extra fields");
        saved.clear();
    }

    private void extraField(int side) {
        BlockPos p = site.offset(-6, 0, side * 26);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        BlockPos g = new BlockPos(p.getX(), y, p.getZ());
        for (BlockPos q : new BlockPos[]{g.below(), g, g.south(), g.north(), g.east()}) {
            saved.putIfAbsent(q.immutable(), level.getBlockState(q));
        }
        level.setBlock(g.below(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        level.setBlock(g, com.en001.bulwark.registry.GeneratorRegistry.SMALL.get().defaultBlockState(), 3);
        level.setBlock(g.south(), BulwarkRegistry.CREATIVE_FIELD_CELL.getDefaultState(), 3);
        level.setBlock(g.north(), BulwarkRegistry.INTEGRITY_MATRIX.getDefaultState(), 3);
        level.setBlock(g.east(), BulwarkRegistry.PATTERN_PROJECTOR.getDefaultState(), 3);
        applyStyle(g.east(), STYLES[side < 0 ? 1 : 2]);
        setRadius(g, RADIUS);
        log("extra field at " + g.toShortString());
    }

    private void applyStyle(BlockPos projector, String style) {
        if (level.getBlockEntity(projector) instanceof PatternProjectorBlockEntity pp) {
            pp.apply(style, -1, 1f, 1f, 1f);
        }
    }

    private void setRadius(BlockPos generator, double radius) {
        try {
            if (level.getBlockEntity(generator) instanceof BulwarkGeneratorBlockEntity sg) {
                sg.bulwark$assembly().setClassRadius(radius);
                sg.setChanged();
            }
        } catch (Exception e) {
            log("could not set the ground radius: " + e);
        }
    }

    private CoreAssembly assembly(BlockPos p) {
        return level.getBlockEntity(p) instanceof BulwarkCoreHolder h ? h.bulwark$assembly() : null;
    }

    private static void log(String msg) {
        Bulwark.LOG.info("[Bulwark AUTOTEST] " + msg);
    }
}
