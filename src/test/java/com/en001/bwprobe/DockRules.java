package com.en001.bwprobe;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.energy.MooringCouplerBlock;
import com.en001.bulwark.content.energy.MooringCouplerBlockEntity;
import com.en001.bulwark.content.energy.MooringCouplerBlockEntity.Mode;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.UUID;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class DockRules {
    private static final int UP = 60, JOIN = 80;

    private record Dock(Rig a, Rig b, MooringCouplerBlockEntity ca, MooringCouplerBlockEntity cb) {
    }

    private static MooringCouplerBlockEntity coupler(Rig r, BlockPos at, Direction out) {
        r.level.setBlockAndUpdate(at, Rig.block("mooring_coupler").setValue(MooringCouplerBlock.FACING, out));
        return (MooringCouplerBlockEntity) r.level.getBlockEntity(at);
    }

    private static Dock dock(GameTestHelper test, UUID ownerA, UUID ownerB) {
        Rig a = Rig.at(test, new BlockPos(9, 2, 20)), b = Rig.at(test, new BlockPos(26, 2, 20));
        for (int i = 1; i <= 5; i++) {
            a.put(a.pos.east(i), "field_bus");
            b.put(b.pos.west(i), "field_bus");
        }
        PassageStore.setOwner(a.be, ownerA);
        PassageStore.setOwner(b.be, ownerB);
        return new Dock(a, b, coupler(a, a.pos.east(6), Direction.EAST), coupler(b, b.pos.west(6), Direction.WEST));
    }

    private static void mode(MooringCouplerBlockEntity c, int m) {
        CompoundTag t = c.saveWithoutMetadata(c.getLevel().registryAccess());
        t.putInt("ScrollValue", m);
        c.loadWithComponents(t, c.getLevel().registryAccess());
    }

    private static void fe(Rig r, double share) {
        r.set("feStored", r.core.feCapacity() * share);
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aHoseMakesNothing(GameTestHelper test) {
        UUID me = UUID.nameUUIDFromBytes("dock".getBytes());
        Dock d = dock(test, me, me);
        double[] total = new double[2];
        double loss = BulwarkConfig.get(BulwarkConfig.MOORING_LOSS), reserve = BulwarkConfig.get(BulwarkConfig.MOORING_RESERVE);
        test.runAtTickTime(UP, () -> {
            fe(d.a, 1);
            fe(d.b, 0);
            mode(d.ca, Mode.GIVE.ordinal());
            total[0] = d.a.core.feStored() + d.b.core.feStored();
        });
        for (int t = UP + 1; t < UP + 280; t++) {
            test.runAtTickTime(t, () -> {
                double now = d.a.core.feStored() + d.b.core.feStored();
                test.assertTrue(now <= total[0] + 1.0e-6, "FE rose from " + total[0] + " to " + now);
                total[0] = now;
                int left = -d.ca.flow(), came = d.cb.flow();
                test.assertTrue(left >= 0 && came >= 0 && came <= left * (1 - loss) + 1.0e-6, "left " + left + ", came " + came);
                total[1] += came;
            });
        }
        test.runAtTickTime(UP + 280, () -> {
            d.a.check(total[1] > 1000 && d.b.core.feStored() <= total[1] + 1, "%.0f FE came through, B holds %.0f", total[1], d.b.core.feStored());
            d.a.check(d.a.core.feStored() <= d.a.core.feCapacity() * reserve + 1 || d.b.core.feStored() >= d.b.core.feCapacity() * 0.9,
                    "A gave down to %.0f of %.0f (upkeep takes from the reserve), B %.0f", d.a.core.feStored(), d.a.core.feCapacity(), d.b.core.feStored());
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aCircleOfHosesOnlyLoses(GameTestHelper test) {
        UUID me = UUID.nameUUIDFromBytes("dock".getBytes());
        Dock d = dock(test, me, me);
        MooringCouplerBlockEntity[] second = new MooringCouplerBlockEntity[2];
        d.a.put(d.a.pos.east(5).south(), "field_bus");
        d.b.put(d.b.pos.west(5).south(), "field_bus");
        second[0] = coupler(d.a, d.a.pos.east(6).south(), Direction.EAST);
        second[1] = coupler(d.b, d.b.pos.west(6).south(), Direction.WEST);
        double[] total = {Double.MAX_VALUE, 0};
        test.runAtTickTime(UP, () -> {
            fe(d.a, 0.8);
            fe(d.b, 0.8);
            for (MooringCouplerBlockEntity c : new MooringCouplerBlockEntity[]{d.ca, second[1]}) {
                mode(c, Mode.GIVE.ordinal());
            }
        });
        for (int t = UP + 1; t < UP + 200; t++) {
            test.runAtTickTime(t, () -> {
                double now = d.a.core.feStored() + d.b.core.feStored();
                test.assertTrue(now <= total[0] + 1.0e-6, "FE rose from " + total[0] + " to " + now);
                total[0] = now;
                total[1] = Math.max(total[1], Math.min(Math.abs(d.ca.flow()), Math.abs(second[1].flow())));
            });
        }
        test.runAtTickTime(UP + 200, () -> {
            d.a.check(d.ca.partner() != null && second[0].partner() != null, "both hoses are joined, %.0f FE per tick went round", total[1]);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 900)
    public static void onlyTheGiverDecides(GameTestHelper test) {
        UUID a = UUID.nameUUIDFromBytes("giver".getBytes()), b = UUID.nameUUIDFromBytes("taker".getBytes());
        Dock d = dock(test, a, b);
        String[] name = {"strangers", "the taker trusts the giver", "no owners", "the giver trusts the taker"};
        for (int i = 0; i < name.length; i++) {
            int n = i, t = UP + i * (JOIN + 60);
            test.runAtTickTime(t, () -> {
                PassageStore.setOwner(d.a.be, n == 2 ? null : a);
                PassageStore.setOwner(d.b.be, n == 2 ? null : b);
                PassageStore.setTrusted(d.a.be, n == 3 ? Set.of(b) : Set.of());
                PassageStore.setTrusted(d.b.be, n == 1 ? Set.of(a) : Set.of());
                fe(d.a, 1);
                fe(d.b, 0);
                mode(d.ca, Mode.GIVE.ordinal());
                mode(d.cb, Mode.TAKE.ordinal());
            });
            double[] most = new double[1];
            for (int k = 5; k < JOIN + 55; k++) {
                test.runAtTickTime(t + k, () -> most[0] = Math.max(most[0], d.cb.flow()));
            }
            test.runAtTickTime(t + JOIN + 55, () -> d.a.check(most[0] > 0 == (n == 3), "%s: at most %.0f FE per tick, status %s", name[n], most[0], d.cb.status()));
        }
        test.runAtTickTime(UP + name.length * (JOIN + 60) + 5, test::succeed);
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void oneEndGoesAway(GameTestHelper test) {
        UUID me = UUID.nameUUIDFromBytes("dock".getBytes());
        Dock d = dock(test, me, me);
        test.onEachTick(() -> {
            if (test.getTick() > UP) {
                fe(d.a, 1);
                fe(d.b, 0);
            }
        });
        test.runAtTickTime(UP, () -> mode(d.ca, Mode.GIVE.ordinal()));
        BlockPos at = d.cb.getBlockPos();
        test.runAtTickTime(UP + 100, () -> {
            d.a.check(d.ca.flow() < 0, "flowing %d", d.ca.flow());
            CompoundTag t = d.cb.saveWithFullMetadata(d.b.level.registryAccess());
            var state = d.cb.getBlockState();
            d.b.level.removeBlockEntity(at);
            d.b.level.setBlockEntity(net.minecraft.world.level.block.entity.BlockEntity.loadStatic(at, state, t, d.b.level.registryAccess()));
        });
        test.runAtTickTime(UP + 115, () -> d.a.check(d.ca.flow() == 0 && d.ca.partner() == null, "after the other end reloaded: flow %d, partner %s", d.ca.flow(), d.ca.partner()));
        test.runAtTickTime(UP + 215, () -> {
            d.a.check(d.ca.flow() < 0, "joined again, flowing %d", d.ca.flow());
            d.b.level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        });
        test.runAtTickTime(UP + 230, () -> {
            d.a.check(d.ca.flow() == 0 && d.ca.partner() == null, "after the other end broke: flow %d", d.ca.flow());
            mode(d.ca, 99);
        });
        test.runAtTickTime(UP + 240, test::succeed);
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void aMooredShipLeaves(GameTestHelper test) {
        Rig ship = Rig.ship(test, new BlockPos(14, 3, 20), "bubble", "elastic_shell"), shore = Rig.at(test, new BlockPos(23, 3, 20));
        for (int i = 1; i <= 3; i++) {
            shore.put(shore.pos.west(i), "field_bus");
        }
        UUID me = UUID.nameUUIDFromBytes("dock".getBytes());
        PassageStore.setOwner(ship.be, me);
        PassageStore.setOwner(shore.be, me);
        MooringCouplerBlockEntity aboard = coupler(ship, ship.pos.east(), Direction.EAST), ashore = coupler(shore, shore.pos.west(4), Direction.WEST);
        test.onEachTick(() -> {
            if (test.getTick() > UP) {
                fe(shore, 1);
                fe(ship, 0.2);
            }
        });
        test.runAtTickTime(UP, () -> mode(ashore, Mode.GIVE.ordinal()));
        test.runAtTickTime(UP + 120, () -> {
            shore.check(aboard.flow() > 0 && ashore.flow() < 0, "moored: %d ashore, %d aboard (%s)", ashore.flow(), aboard.flow(), aboard.status());
            sail(ship, -12);
        });
        test.runAtTickTime(UP + 135, () -> shore.check(aboard.flow() == 0 && ashore.flow() == 0 && ashore.partner() == null && aboard.partner() == null,
                "sailed off: %d ashore, %d aboard", ashore.flow(), aboard.flow()));
        test.runAtTickTime(UP + 150, () -> sail(ship, 12));
        test.runAtTickTime(UP + 270, () -> {
            shore.check(aboard.flow() > 0 && ashore.flow() < 0, "back: %d ashore, %d aboard (%s)", ashore.flow(), aboard.flow(), aboard.status());
            test.succeed();
        });
    }

    private static void sail(Rig ship, double x) {
        var sub = (dev.ryanhcode.sable.sublevel.ServerSubLevel) dev.ryanhcode.sable.Sable.HELPER.getContaining(ship.be);
        var pose = sub.logicalPose();
        dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(sub).teleport(new org.joml.Vector3d(pose.position()).add(x, 0, 0), new org.joml.Quaterniond(pose.orientation()));
    }
}
