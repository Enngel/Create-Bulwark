package com.en001.bwprobe;

import com.en001.bulwark.content.service.ServiceMeterBlock;
import com.en001.bulwark.content.service.ServiceMeterBlockEntity;
import com.en001.bulwark.core.PassageStore;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class ServiceRules {
    private static final int UP = 130;
    private static final long PRICE = 2, BOUGHT = PRICE * 1200;

    private static ServiceMeterBlockEntity meter(Rig r) {
        ServiceMeterBlockEntity m = (ServiceMeterBlockEntity) r.put(r.pos.east(), "service_meter");
        m.getBehaviour(ScrollValueBehaviour.TYPE).setValue((int) PRICE);
        r.core.forceRescan();
        return m;
    }

    private static void signal(Rig r, ServiceMeterBlockEntity m, boolean on) {
        r.level.setBlockAndUpdate(m.getBlockPos().above(), (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState());
    }

    private static long payments(ServiceMeterBlockEntity m) {
        return m.saveWithoutMetadata(m.getLevel().registryAccess()).getLong("Payments");
    }

    private static void left(ServiceMeterBlockEntity m, long ticks) {
        CompoundTag t = m.saveWithoutMetadata(m.getLevel().registryAccess());
        t.putLong("Left", ticks);
        t.putLong("Full", ticks);
        m.loadWithComponents(t, m.getLevel().registryAccess());
    }

    private static int out(Rig r, ServiceMeterBlockEntity m, Direction to) {
        BlockPos at = m.getBlockPos();
        return r.level.getBlockState(at).getSignal(r.level, at, to.getOpposite());
    }

    @GameTest(template = "room", timeoutTicks = 200, batch = "service1")
    public static void onePulseIsOnePayment(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.power(false);
        ServiceMeterBlockEntity m = meter(r);
        test.runAtTickTime(10, () -> {
            r.check(m.left() == 0 && out(r, m, Direction.WEST) == 0, "an unpaid meter holds %d", m.left());
            signal(r, m, true);
        });
        test.runAtTickTime(30, () -> {
            r.check(payments(m) == 1, "a lasting signal paid %d times", payments(m));
            r.check(m.left() > 0 && m.left() <= BOUGHT, "bought %d", m.left());
            r.check(out(r, m, Direction.WEST) == 15 && out(r, m, Direction.DOWN) == 15 && out(r, m, Direction.UP) == 0,
                    "signal west %d, down %d, up %d", out(r, m, Direction.WEST), out(r, m, Direction.DOWN), out(r, m, Direction.UP));
            CompoundTag t = m.saveWithoutMetadata(r.level.registryAccess());
            m.loadWithComponents(t, r.level.registryAccess());
            r.level.neighborChanged(m.getBlockPos(), Blocks.STONE, m.getBlockPos().above());
            r.check(payments(m) == 1, "loading paid: %d", payments(m));
            signal(r, m, false);
            signal(r, m, true);
            r.check(payments(m) == 2, "a second pulse makes %d", payments(m));
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200, batch = "service1")
    public static void placedUnderASignalNobodyPaid(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.level.setBlockAndUpdate(r.pos.east().above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        ServiceMeterBlockEntity m = meter(r);
        test.runAtTickTime(20, () -> {
            r.level.neighborChanged(m.getBlockPos(), Blocks.STONE, m.getBlockPos().above());
            r.check(payments(m) == 0 && m.left() == 0, "%d payments, %d ticks", payments(m), m.left());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200, batch = "service1")
    public static void aFullMeterRefusesAndLocks(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.power(false);
        ServiceMeterBlockEntity m = meter(r);
        left(m, 168L * 60 * 1200 - BOUGHT + 1);
        test.runAtTickTime(20, () -> {
            r.check(out(r, m, Direction.UP) == 15, "a full meter does not lock what stands on it");
            long before = m.left();
            signal(r, m, true);
            r.check(payments(m) == 0 && m.left() == before, "a full meter took a payment: %d, %d", payments(m), m.left() - before);
            signal(r, m, false);
            left(m, 1000);
        });
        test.runAtTickTime(40, () -> {
            r.check(out(r, m, Direction.UP) == 0, "still locked with room for a payment");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 700, batch = "service2")
    public static void timeRunsOnlyWhileTheFieldStands(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.power(false);
        ServiceMeterBlockEntity m = meter(r);
        test.onEachTick(r::fill);
        long[] left = new long[1];
        test.runAtTickTime(20, () -> {
            r.check(!r.core.state().projecting(), "the field is up although nobody paid");
            signal(r, m, true);
        });
        test.runAtTickTime(20 + UP, () -> {
            r.check(r.core.state().projecting(), "paid, but the field is %s", r.core.state());
            left[0] = m.left();
        });
        test.runAtTickTime(60 + UP, () -> {
            r.check(left[0] - m.left() == 40, "40 ticks used %d", left[0] - m.left());
            r.hit("kinetic", 1e6);
        });
        test.runAtTickTime(65 + UP, () -> {
            r.check(!r.core.state().projecting(), "a hit of a million left the field %s", r.core.state());
            left[0] = m.left();
        });
        test.runAtTickTime(105 + UP, () -> {
            r.check(m.left() == left[0], "a fallen field used %d ticks", left[0] - m.left());
            r.check(m.left() > 0 && out(r, m, Direction.WEST) == 15, "the signal went out with paid time left");
            left(m, 30);
        });
        test.runAtTickTime(560, () -> {
            r.check(m.left() == 0 && out(r, m, Direction.WEST) == 0, "after the time %d is left", m.left());
            r.check(!r.core.state().projecting(), "the field stays up unpaid: %s", r.core.state());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200, batch = "service3")
    public static void onlyWhoMayEditTheFieldGivesTimeAway(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.power(false);
        ServiceMeterBlockEntity m = meter(r);
        test.runAtTickTime(30, () -> {
            Vec3 at = Vec3.atCenterOf(m.getBlockPos().offset(1, 0, 1));
            FakePlayer owner = r.player("MeterOwner", GameType.SURVIVAL, at), stranger = r.player("MeterStranger", GameType.SURVIVAL, at);
            PassageStore.setOwner(r.be, owner.getUUID());
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(m.getBlockPos()), Direction.SOUTH, m.getBlockPos(), false);
            for (FakePlayer p : new FakePlayer[]{stranger, owner}) {
                p.setShiftKeyDown(true);
                r.level.getBlockState(m.getBlockPos()).useWithoutItem(r.level, p, hit);
                p.setShiftKeyDown(false);
                r.check((m.left() > 0) == (p == owner), "%s left %d ticks", p.getName().getString(), m.left());
            }
            r.check(payments(m) == 0, "a gift counts as %d sales", payments(m));
            r.check(r.level.getBlockState(m.getBlockPos()).getValue(ServiceMeterBlock.POWERED), "a gift gives no signal");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200, batch = "service3")
    public static void aClockGetsWhatItPaysFor(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.power(false);
        ServiceMeterBlockEntity m = meter(r);
        test.runAtTickTime(20, () -> {
            for (int i = 0; i < 40; i++) {
                signal(r, m, true);
                r.level.neighborChanged(m.getBlockPos(), Blocks.STONE, m.getBlockPos().above());
                signal(r, m, false);
            }
            r.check(payments(m) == 40 && m.left() == 40 * BOUGHT, "40 pulses: %d payments, %d of %d ticks", payments(m), m.left(), 40 * BOUGHT);
            left(m, Long.MAX_VALUE - 5);
            signal(r, m, true);
            signal(r, m, false);
            r.check(m.left() > 0 && payments(m) == 40, "after a broken number: %d ticks, %d payments", m.left(), payments(m));
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 500, batch = "service4")
    public static void twoMetersOnOneBus(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.power(false);
        ServiceMeterBlockEntity a = meter(r), b = (ServiceMeterBlockEntity) r.put(r.pos.west(), "service_meter");
        r.core.forceRescan();
        test.onEachTick(r::fill);
        test.runAtTickTime(20, () -> {
            left(a, 100);
            left(b, 200);
        });
        test.runAtTickTime(100, () -> r.check(a.left() > 0 && b.left() - a.left() == 100, "both run together: %d and %d", a.left(), b.left()));
        test.runAtTickTime(160, () -> r.check(a.left() == 0 && b.left() > 0 && r.core.state().projecting(), "one is empty (%d), the other holds the field (%d): %s",
                a.left(), b.left(), r.core.state()));
        test.runAtTickTime(300, () -> {
            r.check(b.left() == 0 && !r.core.state().projecting(), "both empty (%d): %s", b.left(), r.core.state());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200, batch = "service4")
    public static void timeIsNotForThePocket(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.power(false);
        ServiceMeterBlockEntity m = meter(r);
        test.runAtTickTime(20, () -> {
            left(m, 9000);
            CompoundTag safe = new CompoundTag();
            m.writeSafe(safe, r.level.registryAccess());
            BlockPos at = m.getBlockPos();
            r.level.destroyBlock(at, true);
            var drops = r.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, test.getBounds());
            var item = drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(s -> s.is(Rig.item("service_meter"))).toList();
            r.check(item.size() == 1 && item.get(0).getCount() == 1 && item.get(0).getComponentsPatch().isEmpty(), "it drops %s", item);
            drops.forEach(net.minecraft.world.entity.Entity::discard);
            ServiceMeterBlockEntity again = meter(r);
            r.check(again.left() == 0, "placed again it has %d ticks", again.left());
            again.loadWithComponents(safe, r.level.registryAccess());
            r.check(again.left() == 0 && payments(again) == 0 && again.getBehaviour(ScrollValueBehaviour.TYPE).getValue() == PRICE,
                    "printed it has %d ticks and the price %d", again.left(), again.getBehaviour(ScrollValueBehaviour.TYPE).getValue());
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 200, batch = "service5")
    public static void aMeterBoardsAShip(GameTestHelper test) {
        Rig r = Rig.at(test, new BlockPos(20, 3, 20));
        r.power(false);
        ServiceMeterBlockEntity m = meter(r);
        r.level.setBlockAndUpdate(m.getBlockPos().below(), Blocks.SPRUCE_PLANKS.defaultBlockState());
        test.runAtTickTime(20, () -> {
            signal(r, m, true);
            long left = m.left();
            r.check(payments(m) == 1 && left > 0, "paid once: %d ticks", left);
            java.util.List<BlockPos> hull = java.util.List.of(r.pos, r.pos.below(), m.getBlockPos(), m.getBlockPos().below(), m.getBlockPos().above());
            var sub = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(r.level, r.pos, hull, dev.ryanhcode.sable.companion.math.BoundingBox3i.from(hull));
            ServiceMeterBlockEntity[] aboard = new ServiceMeterBlockEntity[1];
            for (var holder : sub.getPlot().getLoadedChunks()) {
                for (var be : r.level.getChunkAt(holder.getPos().getWorldPosition()).getBlockEntities().values()) {
                    if (be instanceof ServiceMeterBlockEntity s) {
                        aboard[0] = s;
                    }
                }
            }
            test.assertTrue(aboard[0] != null, "no meter aboard");
            test.runAfterDelay(20, () -> {
                r.check(payments(aboard[0]) == 1 && aboard[0].left() <= left && aboard[0].left() > left - 60, "aboard: %d payments, %d of %d ticks",
                        payments(aboard[0]), aboard[0].left(), left);
                test.succeed();
            });
        });
    }

    private ServiceRules() {
    }
}
