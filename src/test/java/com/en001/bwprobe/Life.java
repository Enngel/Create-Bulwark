package com.en001.bwprobe;

import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.Arrays;
import java.util.Locale;

final class Life {
    private static final String[] NAMES = {"plenty", "half fed", "fed by day", "switched", "shot at", "stormed", "unloaded", "coal"};
    private static final BlockPos[] AT = new BlockPos[NAMES.length];
    private static final double[] stored = new double[NAMES.length], in = new double[NAMES.length], given = new double[NAMES.length],
            paid = new double[NAMES.length], off = new double[NAMES.length], worst = new double[NAMES.length];
    private static final long[] up = new long[NAMES.length], falls = new long[NAMES.length], seen = new long[NAMES.length];
    private static final CoreState[] last = new CoreState[NAMES.length];
    private static long ticks, begun;
    private static final java.util.ArrayDeque<Arrow> ARROWS = new java.util.ArrayDeque<>();

    static int begin(ServerLevel level) {
        for (int i = 0; i < NAMES.length; i++) {
            AT[i] = new BlockPos(8 + i * 48, -58, 8);
            level.setChunkForced(AT[i].getX() >> 4, 0, true);
            level.setBlockAndUpdate(AT[i].below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(AT[i], Rig.block("small_shield_generator"));
            core(level, i).bulwark$assembly().setClassRadius(6);
        }
        begun = System.nanoTime();
        return 1;
    }

    private static BulwarkGeneratorBlockEntity core(ServerLevel level, int i) {
        return level.hasChunkAt(AT[i]) && level.getBlockEntity(AT[i]) instanceof BulwarkGeneratorBlockEntity g ? g : null;
    }

    static void before(ServerLevel level) {
        for (int i = 0; i < NAMES.length; i++) {
            BulwarkGeneratorBlockEntity g = core(level, i);
            in[i] = 0;
            stored[i] = Double.NaN;
            if (g == null) {
                continue;
            }
            CoreAssembly a = g.bulwark$assembly();
            stored[i] = a.feStored();
            double wanted = switch (i) {
                case 1 -> 14;
                case 2 -> ticks % 24000 < 12000 ? 400 : 0;
                case 7 -> 0;
                default -> 2000;
            };
            IEnergyStorage door = level.getCapability(Capabilities.EnergyStorage.BLOCK, AT[i], Direction.UP);
            if (wanted > 0 && door != null) {
                door.receiveEnergy((int) wanted, false);
            }
            in[i] = a.feStored() - stored[i];
            given[i] += in[i];
            if (i == 7 && g.fuelSlot().getStackInSlot(0).isEmpty() && ticks % 24000 < 20000) {
                g.fuelSlot().insertItem(0, new ItemStack(Items.COAL, 1), false);
            }
        }
        while (!ARROWS.isEmpty() && ARROWS.peek().tickCount > 20) {
            ARROWS.poll().discard();
        }
        if (ticks % 600 == 0) {
            level.setBlockAndUpdate(AT[3].below(), (ticks / 600 % 2 == 0 ? Blocks.STONE : Blocks.REDSTONE_BLOCK).defaultBlockState());
        }
        if (ticks % 40 == 0) {
            shoot(level, 4, 2);
        }
        if (ticks % 6000 < 300) {
            shoot(level, 5, 6);
        }
        if (ticks % 2400 == 0) {
            level.setChunkForced(AT[6].getX() >> 4, 0, ticks / 2400 % 2 == 0);
        }
    }

    private static void shoot(ServerLevel level, int i, double damage) {
        Arrow a = new Arrow(level, AT[i].getX() + 0.5, AT[i].getY() + 14, AT[i].getZ() + 0.5, new ItemStack(Items.ARROW), null);
        a.setDeltaMovement(new Vec3(0, -3, 0));
        a.setBaseDamage(damage);
        level.addFreshEntity(a);
        ARROWS.add(a);
    }

    static void after(ServerLevel level) {
        for (int i = 0; i < NAMES.length; i++) {
            BulwarkGeneratorBlockEntity g = core(level, i);
            if (g == null) {
                last[i] = null;
                continue;
            }
            CoreAssembly a = g.bulwark$assembly();
            seen[i]++;
            up[i] += a.state().projecting() ? 1 : 0;
            falls[i] += last[i] != null && last[i] != a.state() && a.state() == CoreState.LOCKOUT ? 1 : 0;
            last[i] = a.state();
            if (Double.isNaN(stored[i])) {
                continue;
            }
            double cost = Rig.paidThisTick(level, a), miss = i == 7 ? 0 : a.feStored() - stored[i] - in[i] + cost;
            paid[i] += cost;
            off[i] += miss;
            worst[i] = Math.max(worst[i], Math.abs(miss));
        }
        ticks++;
    }

    static int books(ServerLevel level) {
        for (int i = 0; i < 3; i++) {
            System.gc();
        }
        Runtime vm = Runtime.getRuntime();
        int entities = 0;
        for (var ignored : level.getAllEntities()) {
            entities++;
        }
        System.out.printf(Locale.ROOT, "PROBE life %d ticks (%.2f days of play) in %.0f s, %.1f MB in use, %d entities%n", ticks, ticks / 1728000.0,
                (System.nanoTime() - begun) / 1.0e9, (vm.totalMemory() - vm.freeMemory()) / 1048576.0, entities);
        for (int i = 0; i < NAMES.length; i++) {
            BulwarkGeneratorBlockEntity g = core(level, i);
            System.out.printf(Locale.ROOT, "PROBE life %-10s seen %d, up %d, falls %d, FE in %.0f, paid %.0f, left %.0f, not explained %.6f, worst tick %.6f%n", NAMES[i],
                    seen[i], up[i], falls[i], given[i], paid[i], g == null ? Double.NaN : g.bulwark$assembly().feStored(), off[i], worst[i]);
        }
        boolean sound = Arrays.stream(off).allMatch(v -> Math.abs(v) < 1) && Arrays.stream(worst).allMatch(v -> v < 0.01);
        System.out.println("PROBE life books " + (sound ? "balance" : "DO NOT BALANCE"));
        return 1;
    }

    private Life() {
    }
}
