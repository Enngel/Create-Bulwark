package com.en001.bwprobe;

import com.en001.bulwark.content.energy.EmergencyRackBlockEntity;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.PassageStore;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class RackRules {
    private static final int UP = 130;

    private static ItemStack cell(boolean full) {
        return new ItemStack(Rig.item(full ? "emergency_cell" : "spent_emergency_cell"));
    }

    private static EmergencyRackBlockEntity rack(Rig r, BlockPos at, int full, int spent) {
        EmergencyRackBlockEntity rack = (EmergencyRackBlockEntity) r.put(at, "emergency_rack");
        fill(rack, full, spent);
        r.core.forceRescan();
        return rack;
    }

    private static void fill(EmergencyRackBlockEntity rack, int full, int spent) {
        for (int i = 0; i < full + spent; i++) {
            ItemStack left = rack.items().insertItem(i, cell(i < full), false);
            if (!left.isEmpty()) {
                throw new IllegalStateException("cradle " + i + " takes no cell");
            }
        }
    }

    private static void mode(EmergencyRackBlockEntity rack, EmergencyRackBlockEntity.Mode mode) {
        rack.getBehaviour(ScrollValueBehaviour.TYPE).setValue(mode.ordinal());
    }

    private static void link(EmergencyRackBlockEntity rack, boolean on) {
        CompoundTag t = rack.saveWithoutMetadata(rack.getLevel().registryAccess());
        t.putBoolean("Remote", on);
        rack.loadWithComponents(t, rack.getLevel().registryAccess());
    }

    private static int cells(EmergencyRackBlockEntity rack) {
        int n = 0;
        for (int i = 0; i < EmergencyRackBlockEntity.SLOTS; i++) {
            n += rack.has(i) ? 1 : 0;
        }
        return n;
    }

    private static double charge(EmergencyRackBlockEntity rack) {
        double sum = 0;
        for (int i = 0; i < EmergencyRackBlockEntity.SLOTS; i++) {
            sum += rack.charge(i);
        }
        return sum;
    }

    private static int onTheGround(GameTestHelper test) {
        return test.getLevel().getEntitiesOfClass(ItemEntity.class, test.getBounds().inflate(4), e -> e.isAlive() && EmergencyRackBlockEntity.isCell(e.getItem()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    @GameTest(template = "hall", timeoutTicks = 60)
    public static void cellsBoardAShipOnce(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos at = test.absolutePos(new BlockPos(20, 6, 20));
        List<BlockPos> hull = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, -1, 1))) {
            level.setBlockAndUpdate(p, Blocks.SPRUCE_PLANKS.defaultBlockState());
            hull.add(p.immutable());
        }
        level.setBlockAndUpdate(at, Rig.block("emergency_rack"));
        fill((EmergencyRackBlockEntity) level.getBlockEntity(at), 2, 1);
        hull.add(at);
        ServerSubLevel sub = SubLevelAssemblyHelper.assembleBlocks(level, at, hull, BoundingBox3i.from(hull));
        test.runAfterDelay(3, () -> {
            var b = sub.getPlot().getBoundingBox();
            int[] aboard = new int[1];
            BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()).forEach(p ->
                    aboard[0] += level.getBlockEntity(p) instanceof EmergencyRackBlockEntity r ? cells(r) : 0);
            int ground = onTheGround(test);
            System.out.println("PROBE rack ship: " + aboard[0] + " cells aboard, " + ground + " on the ground");
            test.assertTrue(aboard[0] == 3 && ground == 0, aboard[0] + " cells aboard and " + ground + " on the ground, 3 went in");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void aBrokenRackDropsEachCellOnce(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos at = test.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(at, Rig.block("emergency_rack"));
        EmergencyRackBlockEntity rack = (EmergencyRackBlockEntity) level.getBlockEntity(at);
        IItemHandler cached = rack.items();
        fill(rack, 2, 1);
        level.destroyBlock(at, true);
        int first = onTheGround(test);
        ItemStack ghost = cached.extractItem(0, 1, false);
        boolean swallowed = cached.insertItem(3, cell(true), false).isEmpty();
        level.setBlockAndUpdate(at, Rig.block("emergency_rack"));
        fill((EmergencyRackBlockEntity) level.getBlockEntity(at), 4, 0);
        level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        int second = onTheGround(test) - first;
        System.out.println("PROBE rack broken: " + first + " of 3, " + second + " of 4, ghost " + ghost + ", swallowed " + swallowed);
        test.assertTrue(first == 3 && second == 4 && ghost.isEmpty() && !swallowed, "dropped " + first + " of 3 and " + second + " of 4; a removed rack gave "
                + ghost + (swallowed ? " and swallowed a cell" : ""));
        test.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 300)
    public static void hoppersMoveCellsOneByOne(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos at = test.absolutePos(new BlockPos(4, 4, 4));
        level.setBlockAndUpdate(at.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(at, Rig.block("emergency_rack"));
        level.setBlockAndUpdate(at.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity in = (HopperBlockEntity) level.getBlockEntity(at.above()), out = (HopperBlockEntity) level.getBlockEntity(at.below());
        in.setItem(0, cell(true).copyWithCount(7));
        in.setItem(1, cell(false).copyWithCount(5));
        EmergencyRackBlockEntity rack = (EmergencyRackBlockEntity) level.getBlockEntity(at);
        Random random = new Random(3);
        int[] hand = new int[1];
        test.onEachTick(() -> {
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.from3DDataValue(random.nextInt(6)));
            for (int i = 0; i < 5; i++) {
                int slot = random.nextInt(4);
                if (random.nextBoolean()) {
                    ItemStack said = h.extractItem(slot, 1 + random.nextInt(64), true), got = h.extractItem(slot, 64, false);
                    test.assertTrue(ItemStack.matches(said, got) && got.getCount() <= 1, "said " + said + ", gave " + got);
                    hand[0] += got.getCount();
                } else if (hand[0] > 0) {
                    ItemStack stack = cell(random.nextBoolean()).copyWithCount(hand[0]);
                    ItemStack said = h.insertItem(slot, stack, true), left = h.insertItem(slot, stack, false);
                    test.assertTrue(ItemStack.matches(said, left) && stack.getCount() == hand[0], "simulated " + said + ", left " + left);
                    hand[0] = left.getCount();
                }
            }
            int hoppers = 0;
            for (int i = 0; i < 5; i++) {
                hoppers += in.getItem(i).getCount() + out.getItem(i).getCount();
            }
            int now = hoppers + hand[0] + cells(rack);
            test.assertTrue(now == 12, now + " cells, 12 at the start (tick " + test.getTick() + ")");
        });
        test.runAtTickTime(250, () -> {
            System.out.println("PROBE rack hoppers: 12 cells after 250 ticks");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 400)
    public static void pullingCellsMakesNoEnergy(GameTestHelper test) {
        Rig r = Rig.small(test);
        EmergencyRackBlockEntity rack = rack(r, r.pos.east(), 4, 0);
        mode(rack, EmergencyRackBlockEntity.Mode.POWER);
        double capacity = EmergencyRackBlockEntity.capacity();
        double[] sum = new double[3];
        test.onEachTick(() -> {
            if (test.getTick() < UP) {
                r.fill();
                r.core.setPulseFraction(0);
                sum[2] = r.core.feStored();
                return;
            }
            r.core.setPulseFraction(0);
            if (test.getTick() == UP) {
                r.set("feStored", 0.0);
                sum[2] = 0;
                return;
            }
            sum[0] += r.core.feStored() - sum[2] + r.paidThisTick();
            sum[2] = r.core.feStored();
            for (int i = 0; i < 4; i++) {
                double before = rack.charge(i);
                ItemStack out = rack.items().extractItem(i, 1, false);
                if (!out.isEmpty()) {
                    sum[1] += before - capacity;
                    rack.items().insertItem(i, out, false);
                }
            }
        });
        test.runAtTickTime(UP + 200, () -> {
            double lost = 4 * capacity - charge(rack);
            double ratio = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.EMERGENCY_FE_PER_PULSE);
            r.check(sum[0] > 0 && sum[0] <= lost * ratio * 1.001 + 1, "the field got %.1f FE, the cells lost %.2f Pulse (worth %.1f FE), state %s",
                    sum[0], lost, lost * ratio, r.core.state());
            test.succeed();
        });
    }

    private static void fell(Rig r) {
        r.set("harmonicType", "");
        r.hit("kinetic", r.core.integrity() + 1);
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void linkedRacksSaveOncePerCell(GameTestHelper test) {
        Rig[] f = {Rig.at(test, new BlockPos(8, 2, 8)), Rig.at(test, new BlockPos(20, 2, 8)), Rig.at(test, new BlockPos(32, 2, 8))};
        EmergencyRackBlockEntity[] rack = new EmergencyRackBlockEntity[3];
        UUID owner = UUID.nameUUIDFromBytes("racks".getBytes());
        int[] saves = new int[1];
        for (int i = 0; i < 3; i++) {
            PassageStore.setOwner(f[i].be, owner);
            rack[i] = rack(f[i], f[i].pos.east(), 1, 0);
            link(rack[i], true);
        }
        test.onEachTick(() -> {
            for (Rig r : f) {
                r.fill();
                r.core.setPulseFraction(0);
            }
        });
        for (int t = 0; t < 40; t++) {
            test.runAtTickTime(UP + t, () -> {
                for (Rig r : f) {
                    if (r.online()) {
                        r.set("rescuedAt", Long.MIN_VALUE / 2);
                        double full = charge(rack[0]) + charge(rack[1]) + charge(rack[2]);
                        fell(r);
                        double now = charge(rack[0]) + charge(rack[1]) + charge(rack[2]);
                        boolean up = r.core.state() != CoreState.LOCKOUT && r.core.integrity() > 0;
                        saves[0] += up ? 1 : 0;
                        double cost = full - now;
                        test.assertTrue(up ? Math.abs(cost - EmergencyRackBlockEntity.capacity()) < 1 : cost == 0, "state " + r.core.state() + ", charge spent " + cost);
                    }
                }
            });
        }
        test.runAtTickTime(UP + 41, () -> {
            f[0].check(saves[0] == 3 && charge(rack[0]) + charge(rack[1]) + charge(rack[2]) == 0 && cells(rack[0]) + cells(rack[1]) + cells(rack[2]) == 3,
                    "%d saves with 3 cells, %d spent cells left", saves[0], cells(rack[0]) + cells(rack[1]) + cells(rack[2]));
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void strangersLendNothing(GameTestHelper test) {
        Rig a = Rig.at(test, new BlockPos(8, 2, 20)), b = Rig.at(test, new BlockPos(24, 2, 20));
        UUID me = UUID.nameUUIDFromBytes("me".getBytes()), them = UUID.nameUUIDFromBytes("them".getBytes());
        EmergencyRackBlockEntity mine = rack(a, a.pos.east(), 0, 1), theirs = rack(b, b.pos.east(), 4, 0);
        test.onEachTick(() -> {
            a.fill();
            b.fill();
            a.core.setPulseFraction(0);
            b.core.setPulseFraction(0);
        });
        String[] name = {"no owner", "another owner who trusts me", "same owner, their rack not linked", "same owner, my rack not linked", "same owner, both linked"};
        for (int i = 0; i < name.length; i++) {
            int n = i;
            test.runAtTickTime(UP + i * 60, () -> {
                a.set("rescuedAt", Long.MIN_VALUE / 2);
                if (n > 0) {
                    PassageStore.setOwner(a.be, me);
                    PassageStore.setOwner(b.be, n == 1 ? them : me);
                    if (n == 1) {
                        PassageStore.setTrusted(b.be, java.util.Set.of(me));
                    }
                }
                link(mine, n != 3);
                link(theirs, n != 2);
                a.set("lockoutTicks", 0);
                a.core.forceRescan();
                b.core.forceRescan();
            });
            test.runAtTickTime(UP + i * 60 + 55, () -> {
                a.core.setIntegrityFraction(0.5);
                a.check(a.online() && b.online(), "%s: both up", name[n]);
                fell(a);
                boolean saved = a.core.state() != CoreState.LOCKOUT && a.core.integrity() > 0;
                a.check(saved == (n == 4), "%s: %s, their charge %.0f", name[n], saved ? "saved" : "fell", charge(theirs));
                a.set("lockoutTicks", 1);
            });
        }
        test.runAtTickTime(UP + 305, test::succeed);
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void editedSavesHoldNoMoreThanACell(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos at = test.absolutePos(new BlockPos(4, 3, 4));
        level.setBlockAndUpdate(at, Rig.block("emergency_rack"));
        EmergencyRackBlockEntity rack = (EmergencyRackBlockEntity) level.getBlockEntity(at);
        double capacity = EmergencyRackBlockEntity.capacity();
        for (double bad : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -1, -1.0e300, 1.0e300, Double.MIN_VALUE, -0.0}) {
            CompoundTag t = rack.saveWithoutMetadata(level.registryAccess());
            for (int i = 0; i < 4; i++) {
                t.putDouble("Cell" + i, bad);
            }
            t.putInt("FeedSlot", Integer.MAX_VALUE);
            t.putLong("Core", Long.MIN_VALUE);
            rack.loadWithComponents(t, level.registryAccess());
            for (int i = 0; i < 4; i++) {
                double c = rack.charge(i);
                test.assertTrue(Double.isFinite(c) && c >= 0 && c <= capacity && Float.isFinite(rack.fill(i)), bad + " became " + c);
                ItemStack out = rack.items().extractItem(i, 1, false);
                test.assertTrue(out.isEmpty() || c >= capacity * 0.999, bad + " gave " + out);
            }
            CompoundTag again = rack.saveWithoutMetadata(level.registryAccess());
            test.assertTrue(!again.toString().contains("NaN") && !again.toString().contains("Infinity"), "saved again as " + again);
        }
        CompoundTag t = rack.saveWithoutMetadata(level.registryAccess());
        t.putString("Cell0", "full");
        t.putString("Core", "here");
        t.putString("FeedSlot", "x");
        rack.loadWithComponents(t, level.registryAccess());
        System.out.println("PROBE rack edited saves: fine");
        test.runAfterDelay(10, test::succeed);
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void aRescueIsNoRamEnergy(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(10, 3, 10), "hull_skin", "ram_plating", "emergency_rack");
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
        });
        test.runAtTickTime(UP + 21, () -> {
            EmergencyRackBlockEntity rack = (EmergencyRackBlockEntity) r.level.getBlockEntity(r.pos.east());
            r.check(rack != null && r.core.shape().perk() != null && r.online(), "the ship's field is up with its perk and rack");
            fill(rack, 1, 0);
            r.core.setIntegrityFraction(0.1);
            r.set("feStored", 0.0);
            double before = r.core.integrity();
            double lost = r.hit("impact", before * 1.5);
            r.check(lost < 0 && r.core.integrity() > 0 && charge(rack) == 0, "saved: integrity %.0f to %.0f", before, r.core.integrity());
            r.check(r.core.feStored() == 0, "got %.1f FE", r.core.feStored());
            test.succeed();
        });
    }
}
