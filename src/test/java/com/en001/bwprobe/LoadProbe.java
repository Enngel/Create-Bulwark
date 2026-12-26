package com.en001.bwprobe;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

@Mod("bwprobe")
public final class LoadProbe {
    private static final List<BlockPos> FIELDS = new ArrayList<>();
    private static final List<Arrow> ARROWS = new ArrayList<>();
    private static final Random RANDOM = new Random(5);
    private static long[] times = {};
    private static int taken, perTick;
    private static long started, bytes;
    private static final List<Guest> GUESTS = new ArrayList<>();
    private static final java.util.Set<String> PACKETS = new java.util.TreeSet<>();
    private static final List<String> PROBLEMS = new ArrayList<>();
    private static boolean alive;

    public LoadProbe() {
        NeoForge.EVENT_BUS.addListener(LoadProbe::commands);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
            if (alive) {
                Life.before(e.getServer().overworld());
            }
            started = System.nanoTime();
        });
        NeoForge.EVENT_BUS.addListener(LoadProbe::ticked);
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("bwprobe").requires(s -> s.hasPermission(4))
                .then(Commands.literal("fields").then(Commands.argument("count", IntegerArgumentType.integer(1, 2000))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 256))
                                .then(Commands.argument("spacing", IntegerArgumentType.integer(2, 1000)).executes(c -> build(c.getSource().getLevel(),
                                        IntegerArgumentType.getInteger(c, "count"), IntegerArgumentType.getInteger(c, "radius"),
                                        IntegerArgumentType.getInteger(c, "spacing")))))))
                .then(Commands.literal("guests").then(Commands.argument("count", IntegerArgumentType.integer(1, 500))
                        .executes(c -> join(c.getSource().getLevel(), IntegerArgumentType.getInteger(c, "count")))))
                .then(Commands.literal("life").executes(c -> {
                    alive = true;
                    return Life.begin(c.getSource().getLevel());
                }))
                .then(Commands.literal("books").executes(c -> Life.books(c.getSource().getLevel())))
                .then(Commands.literal("clear").executes(c -> clear(c.getSource().getLevel())))
                .then(Commands.literal("measure").then(Commands.argument("ticks", IntegerArgumentType.integer(1, 20000))
                        .then(Commands.argument("arrows", IntegerArgumentType.integer(0, 2000)).executes(c -> {
                            times = new long[IntegerArgumentType.getInteger(c, "ticks")];
                            taken = 0;
                            perTick = IntegerArgumentType.getInteger(c, "arrows");
                            return 1;
                        })))));
    }

    private static int build(ServerLevel level, int count, int radius, int spacing) {
        String id = radius <= 64 ? "small" : radius <= 96 ? "medium" : radius <= 128 ? "big" : radius <= 192 ? "large" : "gigantic";
        int side = (int) Math.ceil(Math.sqrt(count));
        for (int i = 0; i < count; i++) {
            BlockPos p = new BlockPos(8 + i % side * spacing, -58, 8 + i / side * spacing);
            level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
            level.setBlockAndUpdate(p.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(p, Rig.block(id + "_shield_generator"));
            ((BulwarkGeneratorBlockEntity) level.getBlockEntity(p)).bulwark$assembly().setClassRadius(radius);
            FIELDS.add(p);
        }
        System.out.println("PROBE load built " + count + " " + id + " fields of radius " + radius);
        return count;
    }

    private static int join(ServerLevel level, int count) {
        for (int i = 0; i < count; i++) {
            Guest g = Guest.join(level, "Guest" + GUESTS.size());
            BlockPos p = FIELDS.get(RANDOM.nextInt(FIELDS.size()));
            g.player().moveTo(p.getX() + RANDOM.nextInt(17) - 8, p.getY() + 14, p.getZ() + RANDOM.nextInt(17) - 8);
            GUESTS.add(g);
        }
        System.out.println("PROBE load " + GUESTS.size() + " guests");
        return count;
    }

    private static int clear(ServerLevel level) {
        GUESTS.forEach(Guest::leave);
        GUESTS.clear();
        for (BlockPos p : FIELDS) {
            level.removeBlock(p, false);
            level.removeBlock(p.below(), false);
            level.setChunkForced(p.getX() >> 4, p.getZ() >> 4, false);
        }
        FIELDS.clear();
        System.out.println("PROBE load cleared");
        return 1;
    }

    private static void ticked(ServerTickEvent.Post event) {
        long spent = System.nanoTime() - started;
        ServerLevel level = event.getServer().overworld();
        if (alive) {
            Life.after(level);
        }
        for (Guest g : GUESTS) {
            bytes += g.read(PACKETS, PROBLEMS);
            if (level.getGameTime() % 100 == 0 && !FIELDS.isEmpty()) {
                BlockPos p = FIELDS.get(RANDOM.nextInt(FIELDS.size()));
                g.player().teleportTo(p.getX() + RANDOM.nextInt(17) - 8, p.getY() + 14, p.getZ() + RANDOM.nextInt(17) - 8);
            }
        }
        List<CoreAssembly> cores = new ArrayList<>();
        for (BlockPos p : FIELDS) {
            if (level.getBlockEntity(p) instanceof BulwarkGeneratorBlockEntity g) {
                CoreAssembly a = g.bulwark$assembly();
                Rig.fill(a);
                cores.add(a);
            }
        }
        if (taken >= times.length) {
            return;
        }
        bytes = taken == 0 ? 0 : bytes;
        times[taken++] = spent;
        ARROWS.removeIf(a -> {
            boolean old = a.isRemoved() || a.tickCount > 30;
            if (old) {
                a.discard();
            }
            return old;
        });
        for (int i = 0; i < perTick && !FIELDS.isEmpty(); i++) {
            int n = RANDOM.nextInt(FIELDS.size());
            BlockPos p = FIELDS.get(n);
            double r = cores.get(n).classRadius();
            Vec3 dir = new Vec3(RANDOM.nextGaussian(), Math.abs(RANDOM.nextGaussian()) + 0.3, RANDOM.nextGaussian()).normalize();
            Vec3 from = Vec3.atCenterOf(p).add(dir.scale(r + 12));
            Arrow a = new Arrow(level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
            a.setNoGravity(true);
            a.setDeltaMovement(dir.scale(-3));
            level.addFreshEntity(a);
            ARROWS.add(a);
        }
        if (taken == times.length) {
            long[] t = times.clone();
            Arrays.sort(t);
            double mean = Arrays.stream(t).average().orElse(0) / 1.0e6;
            long up = cores.stream().filter(a -> a.state().projecting()).count();
            System.out.printf(Locale.ROOT, "PROBE load %d fields (%d up), %d arrows/tick, %d ticks: mean %.2f ms, median %.2f, p95 %.2f, p99 %.2f, worst %.2f%n",
                    FIELDS.size(), up, perTick, t.length, mean, t[t.length / 2] / 1.0e6, t[(int) (t.length * 0.95)] / 1.0e6,
                    t[(int) (t.length * 0.99)] / 1.0e6, t[t.length - 1] / 1.0e6);
            if (!GUESTS.isEmpty()) {
                System.out.printf(Locale.ROOT, "PROBE load %d players, each %.0f bytes/s, packets %s, problems %s%n", GUESTS.size(),
                        bytes * 20.0 / t.length / GUESTS.size(), PACKETS, new java.util.TreeSet<>(PROBLEMS));
            }
        }
    }
}
