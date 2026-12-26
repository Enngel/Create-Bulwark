package com.en001.bwprobe;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.anchor.AnchorConfig;
import com.en001.bulwark.content.anchor.AnchorLink;
import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.content.anchor.LinkState;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.registry.AnchorRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class AnchorLineRules {
    private static final int UP = 60;
    private static final UUID OWNER = UUID.nameUUIDFromBytes("anchor-owner".getBytes()), OTHER = UUID.nameUUIDFromBytes("anchor-other".getBytes());

    private static Rig anchor(GameTestHelper test, BlockPos local, UUID owner, AnchorLink link) {
        ItemStack item = new ItemStack(Rig.item("field_anchor"));
        item.set(AnchorRegistry.LINK.get(), link);
        return place(test, local, owner, item);
    }

    private static Rig place(GameTestHelper test, BlockPos local, UUID owner, ItemStack item) {
        BlockPos pos = test.absolutePos(local);
        test.getLevel().setBlockAndUpdate(pos, Rig.block("field_anchor"));
        FieldAnchorBlockEntity be = (FieldAnchorBlockEntity) test.getLevel().getBlockEntity(pos);
        PassageStore.setOwner(be, owner);
        be.applyComponentsFromItemStack(item);
        return new Rig(test, be);
    }

    private static LinkState line(Rig anchor) {
        return ((FieldAnchorBlockEntity) anchor.be).shown().line();
    }

    private static Rig parent(GameTestHelper test) {
        Rig r = Rig.at(test, new BlockPos(6, 2, 20));
        PassageStore.setOwner(r.be, OWNER);
        return r;
    }

    private static void fe(Rig r, double amount) {
        r.set("feStored", amount);
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aLineMakesNoEnergy(GameTestHelper test) {
        Rig from = parent(test);
        test.onEachTick(() -> {
            if (test.getTick() < UP) {
                from.fill();
            }
        });
        Rig[] to = new Rig[1];
        double[] total = {Double.MAX_VALUE}, best = new double[1];
        test.runAtTickTime(UP, () -> to[0] = anchor(test, new BlockPos(32, 2, 20), OWNER, AnchorLink.to(from.level, from.be)));
        test.onEachTick(() -> {
            if (to[0] == null) {
                return;
            }
            double now = from.core.feStored() + to[0].core.feStored();
            test.assertTrue(now <= total[0] + 1.0e-6, "FE rose from " + total[0] + " to " + now);
            total[0] = now;
            best[0] = Math.max(best[0], to[0].core.feStored());
        });
        test.runAtTickTime(UP + 300, () -> {
            double keeps = from.core.feCapacity() * BulwarkConfig.get(AnchorConfig.PARENT_KEEPS);
            to[0].check(best[0] > 100, "the anchor had up to %.0f FE, the line says %s", best[0], line(to[0]));
            from.check(from.number("feStored") >= 0 && best[0] <= from.core.feCapacity() - keeps, "the generator holds %.0f, its share is %.0f", from.core.feStored(), keeps);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void noChainsAndNoCrowd(GameTestHelper test) {
        Rig from = parent(test);
        test.onEachTick(from::fill);
        Rig[] a = new Rig[3];
        test.runAtTickTime(UP, () -> a[0] = anchor(test, new BlockPos(18, 2, 20), OWNER, AnchorLink.to(from.level, from.be)));
        test.runAtTickTime(UP + 5, () -> {
            a[1] = anchor(test, new BlockPos(30, 2, 20), OWNER, new AnchorLink(from.level.dimension(), a[0].pos, Optional.empty()));
            a[2] = anchor(test, new BlockPos(18, 2, 34), OWNER, AnchorLink.to(from.level, from.be));
        });
        test.runAtTickTime(UP + 100, () -> {
            a[0].check(a[0].core.feStored() > 0 && line(a[0]) == LinkState.SUPPLIED, "the first is %s with %.0f FE", line(a[0]), a[0].core.feStored());
            a[1].check(a[1].core.feStored() == 0 && line(a[1]) == LinkState.GONE, "one bound to an anchor is %s with %.0f FE", line(a[1]), a[1].core.feStored());
            a[2].check(a[2].core.feStored() == 0 && line(a[2]) == LinkState.NO_SEAT, "one too many is %s with %.0f FE", line(a[2]), a[2].core.feStored());
            from.level.setBlockAndUpdate(a[0].pos, Blocks.AIR.defaultBlockState());
        });
        test.runAtTickTime(UP + 200, () -> {
            a[2].check(a[2].core.feStored() > 0, "with a seat free it is %s with %.0f FE", line(a[2]), a[2].core.feStored());
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void onlyWhileTrusted(GameTestHelper test) {
        Rig from = parent(test);
        test.onEachTick(from::fill);
        Rig[] a = new Rig[1];
        double[] had = new double[1];
        test.runAtTickTime(UP, () -> a[0] = anchor(test, new BlockPos(20, 2, 20), OTHER, AnchorLink.to(from.level, from.be)));
        test.runAtTickTime(UP + 50, () -> {
            a[0].check(a[0].core.feStored() == 0 && line(a[0]) == LinkState.NOT_ALLOWED, "a stranger's anchor is %s with %.0f FE", line(a[0]), a[0].core.feStored());
            PassageStore.setTrusted(from.be, Set.of(OTHER));
        });
        test.runAtTickTime(UP + 100, () -> {
            a[0].check(a[0].core.feStored() > 0, "trusted: %s with %.0f FE", line(a[0]), a[0].core.feStored());
            PassageStore.setTrusted(from.be, Set.of());
            fe(a[0], 0);
        });
        test.runAtTickTime(UP + 150, () -> {
            a[0].check(a[0].core.feStored() == 0 && line(a[0]) == LinkState.NOT_ALLOWED, "no longer trusted: %s with %.0f FE", line(a[0]), a[0].core.feStored());
            PassageStore.setOwner(from.be, OTHER);
        });
        test.runAtTickTime(UP + 200, () -> {
            a[0].check(a[0].core.feStored() > 0, "the generator is theirs now: %s with %.0f FE", line(a[0]), a[0].core.feStored());
            PassageStore.setOwner(from.be, OWNER);
            PassageStore.setOwner(a[0].be, null);
            fe(a[0], 0);
        });
        test.runAtTickTime(UP + 250, () -> {
            a[0].check(a[0].core.feStored() == 0, "an anchor without an owner has %.0f FE, %s", a[0].core.feStored(), line(a[0]));
            test.succeed();
        });
    }

    private static List<ItemEntity> lying(GameTestHelper test) {
        return test.getLevel().getEntitiesOfClass(ItemEntity.class, test.getBounds().inflate(2));
    }

    private static int count(GameTestHelper test, String item) {
        return lying(test).stream().filter(e -> e.getItem().is(Rig.item(item))).mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static void stock(Rig a, int cells, double openCell) {
        CompoundTag t = a.be.saveWithoutMetadata(a.level.registryAccess());
        t.putDouble("OpenCell", openCell);
        a.be.loadWithComponents(t, a.level.registryAccess());
        ((FieldAnchorBlockEntity) a.be).cells().setStackInSlot(FieldAnchorBlockEntity.CELL_SLOT, new ItemStack(Rig.item("emergency_cell"), cells));
    }

    private static double held(Rig a) {
        return a.core.feStored() + a.be.saveWithoutMetadata(a.level.registryAccess()).getDouble("OpenCell");
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void packingDoublesNothing(GameTestHelper test) {
        BlockPos at = new BlockPos(4, 2, 4);
        Rig a = place(test, at, OWNER, new ItemStack(Rig.item("field_anchor")));
        a.level.setBlockAndUpdate(a.pos.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        a.core.setClassRadius(7);
        fe(a, 3000);
        stock(a, 5, 70000);
        double had = held(a);
        a.level.destroyBlock(a.pos, true);
        a.check(count(test, "field_anchor") == 1 && count(test, "emergency_cell") == 5, "%d anchors and %d cells on the ground",
                count(test, "field_anchor"), count(test, "emergency_cell"));
        for (int round = 0; round < 3; round++) {
            ItemStack item = lying(test).stream().map(ItemEntity::getItem).filter(s -> s.is(Rig.item("field_anchor"))).findFirst().orElseThrow().copy();
            lying(test).stream().filter(e -> e.getItem().is(Rig.item("field_anchor"))).forEach(net.minecraft.world.entity.Entity::discard);
            Rig b = place(test, at, OWNER, item);
            b.check(held(b) <= had + 1.0e-6 && held(b) >= had - 5 && b.core.classRadius() == 7, "round %d: %.0f of %.0f FE, radius %.0f", round, held(b), had, b.core.classRadius());
            had = held(b);
            b.level.destroyBlock(b.pos, true);
            b.check(count(test, "field_anchor") == 1 && count(test, "emergency_cell") == 5, "round %d: %d anchors, %d cells", round,
                    count(test, "field_anchor"), count(test, "emergency_cell"));
        }
        lying(test).forEach(net.minecraft.world.entity.Entity::discard);
        test.succeed();
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void anAnchorBoardsWithItsCells(GameTestHelper test) {
        BlockPos at = new BlockPos(20, 3, 20);
        Rig a = place(test, at, OWNER, new ItemStack(Rig.item("field_anchor")));
        List<BlockPos> hull = new java.util.ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(a.pos.offset(-1, -1, -1), a.pos.offset(1, -1, 1))) {
            a.level.setBlock(p, Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_ALL);
            hull.add(p.immutable());
        }
        hull.add(a.pos);
        test.runAfterDelay(5, () -> {
            fe(a, 0);
            stock(a, 5, 0);
            ((FieldAnchorBlockEntity) a.be).cells().setStackInSlot(FieldAnchorBlockEntity.SPENT_SLOT, new ItemStack(Rig.item("spent_emergency_cell"), 3));
            a.level.setBlockAndUpdate(a.pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            fe(a, a.core.feCapacity() * 0.9);
            var sub = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(a.level, a.pos, hull, dev.ryanhcode.sable.companion.math.BoundingBox3i.from(hull));
            FieldAnchorBlockEntity aboard = null;
            for (var holder : sub.getPlot().getLoadedChunks()) {
                for (BlockEntity be : a.level.getChunkAt(holder.getPos().getWorldPosition()).getBlockEntities().values()) {
                    if (be instanceof FieldAnchorBlockEntity f) {
                        aboard = f;
                    }
                }
            }
            test.assertTrue(aboard != null, "no anchor aboard");
            int full = aboard.cells().getStackInSlot(0).getCount(), spent = aboard.cells().getStackInSlot(1).getCount();
            a.check(full == 5 && spent == 3 && count(test, "emergency_cell") == 0 && count(test, "spent_emergency_cell") == 0 && count(test, "field_anchor") == 0,
                    "%d cells and %d cases aboard, %d and %d on the ground, %d anchors on the ground", full, spent, count(test, "emergency_cell"),
                    count(test, "spent_emergency_cell"), count(test, "field_anchor"));
            a.check(OWNER.equals(PassageStore.owner(aboard)) && Math.abs(aboard.bulwark$assembly().feStored() - a.core.feCapacity() * 0.9) < 50,
                    "still its owner's, with %.0f FE", aboard.bulwark$assembly().feStored());
            lying(test).forEach(net.minecraft.world.entity.Entity::discard);
            test.succeed();
        });
    }

    private AnchorLineRules() {
    }
}
