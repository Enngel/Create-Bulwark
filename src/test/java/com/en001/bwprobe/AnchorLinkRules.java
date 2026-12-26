package com.en001.bwprobe;

import com.en001.bulwark.content.anchor.AnchorConfig;
import com.en001.bulwark.content.anchor.AnchorLink;
import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.content.anchor.LinkState;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.registry.AnchorRegistry;
import com.en001.bulwark.util.WorldPos;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class AnchorLinkRules {
    private static final int UP = 130;
    private static final UUID OWNER = new UUID(39, 1);

    private static FieldAnchorBlockEntity anchor(ServerLevel level, BlockPos at, Rig from) {
        ItemStack item = new ItemStack(Rig.item("field_anchor"));
        if (from != null) {
            PassageStore.setOwner(from.be, OWNER);
            item.set(AnchorRegistry.LINK.get(), AnchorLink.to(from.level, from.be));
        }
        level.setBlockAndUpdate(at, Rig.block("field_anchor"));
        FieldAnchorBlockEntity be = (FieldAnchorBlockEntity) level.getBlockEntity(at);
        be.applyComponentsFromItemStack(item);
        PassageStore.setOwner(be, OWNER);
        return be;
    }

    private static ServerSubLevel board(ServerLevel level, BlockPos core, List<BlockPos> machines) {
        List<BlockPos> hull = new ArrayList<>(machines);
        for (BlockPos p : BlockPos.betweenClosed(core.offset(-2, -1, -2), core.offset(2, -1, 2))) {
            hull.add(p.immutable());
        }
        return SubLevelAssemblyHelper.assembleBlocks(level, core, hull, BoundingBox3i.from(hull));
    }

    private static <T extends BlockEntity> T on(ServerLevel level, ServerSubLevel ship, Class<T> type, boolean anchor) {
        for (PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            for (BlockEntity be : level.getChunkAt(holder.getPos().getWorldPosition()).getBlockEntities().values()) {
                if (type.isInstance(be) && be instanceof FieldAnchorBlockEntity == anchor) {
                    return type.cast(be);
                }
            }
        }
        throw new IllegalStateException("not on the ship");
    }

    private static void deck(ServerLevel level, BlockPos core) {
        for (BlockPos p : BlockPos.betweenClosed(core.offset(-2, -1, -2), core.offset(2, -1, 2))) {
            level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState());
        }
    }

    private static double height(BlockEntity be) {
        return WorldPos.of(be.getLevel(), Vec3.atCenterOf(be.getBlockPos())).y;
    }

    private static void boards(GameTestHelper test, boolean generator, boolean anchor) {
        ServerLevel level = test.getLevel();
        BlockPos g = new BlockPos(12, 1, 20), a = generator && anchor ? g.east(2) : new BlockPos(27, 1, 20);
        BlockPos gAt = test.absolutePos(g), aAt = test.absolutePos(a);
        deck(level, gAt);
        deck(level, aAt);
        Rig r = Rig.at(test, g);
        int range = AnchorConfig.RANGE.get();
        AnchorConfig.RANGE.set(512);
        FieldAnchorBlockEntity[] be = {anchor(level, aAt, r)};
        BulwarkGeneratorBlockEntity[] from = {r.be};
        boolean[] watch = {false}, boarded = {false};
        int[] down = new int[1], watched = new int[1];
        long[] time = new long[2];
        List<String> seen = new ArrayList<>();
        test.onEachTick(() -> {
            Rig.fill(from[0].bulwark$assembly());
            LinkState line = be[0].shown().line();
            if (boarded[0] && !watch[0]) {
                boolean up = from[0].bulwark$isActive();
                down[0] += up ? 0 : 1;
                time[1] = up ? time[1] : System.nanoTime();
                watch[0] = up && line == LinkState.SUPPLIED && test.getTick() > UP + (anchor ? 50 : 6);
            }
            if (boarded[0] && !watch[0] && test.getTick() % 400 == 0) {
                r.say("still waiting after %d ms: line %s, generator %s, on %s".formatted((System.nanoTime() - time[0]) / 1_000_000, line,
                        from[0].bulwark$assembly().state(), from[0].bulwark$isActive()));
            }
            watched[0] += watch[0] ? 1 : 0;
            if (watch[0] && line != LinkState.SUPPLIED && seen.size() < 5) {
                var core = from[0].bulwark$assembly();
                seen.add("%d %s (generator %s, on %s, integrity %.2f, FE %.0f, hits %.0f)".formatted(test.getTick(), line, core.state(), from[0].bulwark$isActive(),
                        core.integrity(), core.feStored(), new Rig(test, from[0]).number("hits")));
            }
            if (watch[0] && test.getTick() % 40 == 0) {
                r.say(String.format(java.util.Locale.ROOT, "heights: generator %.1f, anchor %.1f", height(from[0]), height(be[0])));
            }
        });
        test.runAtTickTime(UP, () -> {
            r.check(r.online(), "the generator is up");
            r.check(be[0].shown().line() == LinkState.SUPPLIED, "before: %s at %d blocks", be[0].shown().line(), be[0].shown().distance());
        });
        test.runAtTickTime(UP + 5, () -> {
            List<BlockPos> machines = new ArrayList<>();
            if (generator) {
                machines.add(gAt);
            }
            if (anchor) {
                machines.add(aAt);
            }
            ServerSubLevel ship = board(level, generator ? gAt : aAt, machines);
            if (generator) {
                from[0] = on(level, ship, BulwarkGeneratorBlockEntity.class, false);
            }
            if (anchor) {
                be[0] = on(level, ship, FieldAnchorBlockEntity.class, true);
            }
            boarded[0] = true;
            time[0] = time[1] = System.nanoTime();
        });
        test.onEachTick(() -> {
            if (watched[0] < 150 || !boarded[0]) {
                return;
            }
            boarded[0] = false;
            AnchorConfig.RANGE.set(range);
            r.say("the field was down for %d ticks, %d ms, until the ship had its skin".formatted(down[0], (time[1] - time[0]) / 1_000_000));
            AnchorLink link = be[0].link();
            r.check(seen.isEmpty(), "%s%sboarded: seen %s", generator ? "generator " : "", anchor ? "anchor " : "", seen);
            r.check(link.pos().equals(from[0].getBlockPos()), "the line leads to the generator at %s", link.where());
            r.check(be[0].shown().line() == LinkState.SUPPLIED, "after 150 ticks: %s at %d blocks", be[0].shown().line(), be[0].shown().distance());
            level.removeBlock(be[0].getBlockPos(), false);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 3000, batch = "link1")
    public static void theGeneratorBoardsAShip(GameTestHelper test) {
        boards(test, true, false);
    }

    @GameTest(template = "hall", timeoutTicks = 3000, batch = "link2")
    public static void theAnchorBoardsAShip(GameTestHelper test) {
        boards(test, false, true);
    }

    @GameTest(template = "hall", timeoutTicks = 3000, batch = "link3")
    public static void bothBoardOneShip(GameTestHelper test) {
        boards(test, true, true);
    }

    @GameTest(template = "room", timeoutTicks = 2000, batch = "link4")
    public static void aLineEndsAtAPortal(GameTestHelper test) {
        Rig r = Rig.small(test);
        ServerLevel end = r.level.getServer().getLevel(Level.END);
        BlockPos at = new BlockPos(200, 90, 200);
        end.setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        FieldAnchorBlockEntity a = anchor(end, at, r);
        Rig.fill(a.bulwark$assembly());
        Supplier<LinkState> line = () -> a.shown().line();
        test.onEachTick(r::fill);
        double[] pulse = new double[1];
        long[] runs = new long[1];
        test.onEachTick(() -> {
            runs[0] += line.get() == LinkState.NONE ? 0 : 1;
            if (runs[0] == UP) {
                pulse[0] = a.bulwark$assembly().feStored();
            }
            if (runs[0] != UP + 100) {
                return;
            }
            double fe = a.bulwark$assembly().feStored();
            boolean up = a.bulwark$isActive();
            end.removeBlock(at, false);
            end.setChunkForced(at.getX() >> 4, at.getZ() >> 4, false);
            r.check(line.get() == LinkState.OTHER_DIMENSION, "in the End: %s", line.get());
            r.check(up && fe < pulse[0], "it runs on its own store: %.0f FE, 5 s earlier %.0f", fe, pulse[0]);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 400, batch = "link5")
    public static void aCellIsUsedOnce(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos at = test.absolutePos(new BlockPos(4, 2, 4));
        FieldAnchorBlockEntity a = anchor(level, at, null);
        ItemStack cell = new ItemStack(Rig.item("emergency_cell")), empty = new ItemStack(Rig.item("spent_emergency_cell"));
        double[] store = {1};
        int[] opened = new int[1];
        var core = a.bulwark$assembly();
        test.onEachTick(() -> {
            if (store[0] >= 0) {
                store(core, store[0]);
            }
        });
        Runnable count = () -> opened[0] = 3 - a.cells().getStackInSlot(FieldAnchorBlockEntity.CELL_SLOT).getCount();
        test.runAtTickTime(UP, () -> {
            a.cells().setStackInSlot(FieldAnchorBlockEntity.CELL_SLOT, cell.copyWithCount(3));
            say(test, a.bulwark$isActive(), "the anchor runs without a line: %s", a.shown().line());
            store[0] = 0.55;
        });
        test.runAtTickTime(UP + 30, () -> {
            count.run();
            say(test, opened[0] == 0, "at 55 %% it opens none: %d", opened[0]);
            store[0] = -1;
            store(core, 0.45);
        });
        test.runAtTickTime(UP + 60, () -> {
            count.run();
            int spent = a.cells().getStackInSlot(FieldAnchorBlockEntity.SPENT_SLOT).getCount();
            say(test, opened[0] == 1 && spent == 1, "at 45 %% it opens %d and keeps %d empty", opened[0], spent);
            say(test, core.feStored() > core.feCapacity() * 0.45, "store %.0f of %.0f, %d FE left in the cell", core.feStored(), core.feCapacity(), a.shown().openCellFe());
            a.cells().setStackInSlot(FieldAnchorBlockEntity.SPENT_SLOT, empty.copyWithCount(empty.getMaxStackSize()));
            empty(a);
            store(core, 0.3);
        });
        test.runAtTickTime(UP + 90, () -> {
            count.run();
            int lying = 0;
            for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3))) {
                lying += e.getItem().is(empty.getItem()) ? e.getItem().getCount() : 0;
            }
            say(test, opened[0] == 2 && lying == 1, "no room for the empty one: %d opened, %d lies beside the anchor", opened[0], lying);
            var out = a.fuelAccess();
            int taken = 0, full = 0;
            for (int i = 0; i < out.getSlots(); i++) {
                ItemStack s = out.extractItem(i, 64, true);
                taken += s.is(empty.getItem()) ? s.getCount() : 0;
                full += s.is(cell.getItem()) ? s.getCount() : 0;
            }
            say(test, taken > 0 && full == 0, "a hopper gets %d empty and %d full ones", taken, full);
            test.succeed();
        });
    }

    private static void store(com.en001.bulwark.core.CoreAssembly core, double share) {
        set(com.en001.bulwark.core.CoreAssembly.class, core, "feStored", core.feCapacity() * share);
    }

    private static void empty(FieldAnchorBlockEntity a) {
        set(FieldAnchorBlockEntity.class, a, "openCell", 0.0);
    }

    private static void set(Class<?> type, Object on, String field, Object value) {
        try {
            var f = type.getDeclaredField(field);
            f.setAccessible(true);
            f.set(on, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void say(GameTestHelper test, boolean ok, String text, Object... args) {
        String s = String.format(java.util.Locale.ROOT, text, args);
        System.out.println("PROBE " + test.testInfo.getTestName() + " t=" + test.getTick() + " " + (ok ? "ok   " : "FAIL ") + s);
        test.assertTrue(ok, s);
    }
}
