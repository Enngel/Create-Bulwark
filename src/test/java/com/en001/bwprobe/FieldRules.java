package com.en001.bwprobe;

import com.en001.bulwark.content.energy.FieldEnergyPortBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.SectorModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class FieldRules {
    private static final int UP = 130;

    @GameTest(template = "room", timeoutTicks = 700)
    public static void feIsConserved(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.put(r.pos.east(), "field_bus");
        r.put(r.pos.east(2), "field_bus");
        r.put(r.pos.east().above(), "field_energy_port");
        r.put(r.pos.east(2).above(), "field_energy_port");
        List<IEnergyStorage> body = new ArrayList<>(), ports = new ArrayList<>();
        double[] in = new double[1], out = new double[1], start = {Double.NaN};
        int[] ticks = new int[1];
        double limit = r.core.maxEnergyInput();
        test.onEachTick(() -> {
            long t = test.getTick();
            if (body.isEmpty()) {
                for (Direction d : Direction.values()) {
                    body.add(r.level.getCapability(Capabilities.EnergyStorage.BLOCK, r.pos, d));
                    body.add(r.level.getCapability(Capabilities.EnergyStorage.BLOCK, r.pos.east(), d));
                    ports.add(r.level.getCapability(Capabilities.EnergyStorage.BLOCK, r.pos.east().above(), d));
                }
            }
            if (t > 40) {
                if (Double.isNaN(start[0])) {
                    start[0] = r.core.feStored();
                } else {
                    out[0] += r.paidThisTick();
                    double drift = start[0] + in[0] - out[0] - r.core.feStored();
                    if (Math.abs(drift) > 1.0e-3 * Math.max(1, in[0])) {
                        r.check(false, "FE drift %.3f after %d ticks (in %.1f, out %.1f, stored %.1f)", drift, ticks[0], in[0], out[0], r.core.feStored());
                    }
                }
                ticks[0]++;
                double direct = 0, port = 0;
                int ask = t % 90 < 60 ? 37 : 9000;
                for (IEnergyStorage s : body) {
                    int said = s.receiveEnergy(ask, true), got = s.receiveEnergy(ask, false);
                    test.assertTrue(said == got, "simulated " + said + " but took " + got);
                    direct += got;
                }
                for (IEnergyStorage s : ports) {
                    port += s.receiveEnergy(ask, false);
                    test.assertTrue(s.extractEnergy(1000, false) == 0, "FE came out of a port");
                }
                test.assertTrue(direct <= limit, "body and bus took " + direct + " of " + limit);
                test.assertTrue(port <= FieldEnergyPortBlockEntity.ratePerTick(7), "one port took " + port);
                in[0] += direct + port;
                if (t % 100 == 0 && r.online()) {
                    r.hit("kinetic", r.core.integrity() * (t == 400 ? 2 : 0.5));
                }
            }
        });
        test.runAtTickTime(600, () -> {
            r.check(in[0] > 0 && out[0] > 0 && r.core.totalCollapses() == 1, "in %.0f, paid %.0f, stored %.0f, integrity %.0f/%.0f", in[0], out[0],
                    r.core.feStored(), r.core.integrity(), r.core.maxIntegrity());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 200)
    public static void cachedHandlesAfterBreak(GameTestHelper test) {
        Rig r = Rig.small(test);
        BlockPos bus = r.pos.east(), port = bus.above();
        r.put(bus, "field_bus");
        r.put(port, "field_energy_port");
        IEnergyStorage body = r.level.getCapability(Capabilities.EnergyStorage.BLOCK, r.pos, Direction.UP);
        IEnergyStorage viaBus = r.level.getCapability(Capabilities.EnergyStorage.BLOCK, bus, Direction.UP);
        IEnergyStorage viaPort = r.level.getCapability(Capabilities.EnergyStorage.BLOCK, port, Direction.UP);
        test.runAtTickTime(60, () -> {
            r.set("feStored", 0.0);
            r.check(body.receiveEnergy(10, false) == 10 && viaBus.receiveEnergy(10, false) == 10 && viaPort.receiveEnergy(10, false) == 10,
                    "all three routes work");
            r.level.removeBlock(port, false);
            r.check(viaPort.receiveEnergy(10, false) == 0, "a removed port takes nothing");
            r.level.removeBlock(bus, false);
            r.check(viaBus.receiveEnergy(10, false) == 0, "a removed bus takes nothing");
            r.level.removeBlock(r.pos, false);
            r.check(body.receiveEnergy(10, false) == 0 && body.getEnergyStored() == 0, "a removed generator takes nothing");
            r.put(r.pos, "small_shield_generator");
            r.check(body.receiveEnergy(10, false) == 0, "the old handle does not feed a new generator");
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 900)
    public static void switchingOffAndOnHealsNothing(GameTestHelper test) {
        Rig r = Rig.small(test);
        test.onEachTick(r::fill);
        double[] healed = new double[2], last = new double[1];
        test.runAtTickTime(UP, () -> {
            r.check(r.online(), "field up, integrity %.0f/%.0f", r.core.integrity(), r.core.maxIntegrity());
            r.core.setIntegrityFraction(0.02);
            last[0] = r.core.integrity();
        });
        for (int i = 1; i <= 300; i++) {
            int n = i;
            test.runAtTickTime(UP + i, () -> {
                double now = r.core.integrity();
                healed[0] += Math.max(0, now - last[0]);
                r.hit("kinetic", 1);
                last[0] = r.core.integrity();
                r.power(n % 65 >= 2);
            });
        }
        test.runAtTickTime(UP + 301, () -> {
            double share = healed[0] / r.core.maxIntegrity();
            r.check(share < 0.02, "healed %.1f %% of the maximum in 15 s under fire by switching", share * 100);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 500)
    public static void leavingAFleetHealsNothing(GameTestHelper test) {
        Rig a = Rig.at(test, new BlockPos(2, 2, 4)), b = Rig.at(test, new BlockPos(6, 2, 4));
        for (int x = 1; x <= 3; x++) {
            a.put(a.pos.east(x), "field_bus");
        }
        a.put(a.pos.east(2).above(), "integrity_matrix");
        test.onEachTick(() -> {
            a.fill();
            b.fill();
        });
        test.runAtTickTime(UP, () -> {
            a.check(a.online() && b.online(), "both up");
            Rig follower = a.pos.asLong() < b.pos.asLong() ? b : a;
            follower.core.setIntegrityFraction(0.05);
            a.core.setMultiCore(CoreAssembly.MultiCore.SHARED);
            b.core.setMultiCore(CoreAssembly.MultiCore.SHARED);
        });
        test.runAtTickTime(UP + 50, () -> {
            Rig follower = a.core.fleetLeader() != null ? a : b;
            follower.check(follower.core.fleetLeader() != null, "follows its leader, integrity %.0f", follower.core.integrity());
            follower.core.setMultiCore(CoreAssembly.MultiCore.INDEPENDENT);
        });
        test.runAtTickTime(UP + 55, () -> {
            Rig follower = a.pos.asLong() < b.pos.asLong() ? b : a;
            follower.check(follower.core.integrityFraction() < 0.35, "left the fleet with %.0f %% (it joined with 5 %%)",
                    follower.core.integrityFraction() * 100);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 300)
    public static void ramPlatingIsNoGenerator(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(4, 2, 4), "hull_skin", "ram_plating");
        test.runAtTickTime(UP / 2, r::fill);
        test.onEachTick(() -> {
            if (test.getTick() < UP) {
                r.fill();
            }
            r.core.setPulseFraction(1);
        });
        test.runAtTickTime(UP + 1, () -> {
            r.check(r.core.shape().perk() != null, "perk %s on %s", r.core.shape().perk(), r.core.shape().effectiveTypeId());
            r.set("feStored", 0.0);
            double perPoint = (double) r.call("recoveryFePerPoint", new Class<?>[0]);
            double lost = r.hit("impact", 1.0e6);
            r.check(r.core.feStored() <= 0.5 * lost * perPoint + 1.0e-6, "lost %.0f points (repair %.1f FE), got %.1f FE", lost,
                    lost * perPoint, r.core.feStored());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 500)
    public static void elasticDebtSurvivesAnOpenSide(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.lens("bubble", "elastic_shell");
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
            if (test.getTick() > UP) {
                r.set("lastHitTick", r.level.getGameTime());
            }
        });
        Vec3 fore = new Vec3(0.5, 0.5, -6), aft = new Vec3(0.5, 0.5, 7);
        double[] before = new double[1];
        test.runAtTickTime(UP, () -> {
            r.core.setSectorMode(true);
            r.core.setIntegrityFraction(1);
        });
        test.runAtTickTime(UP + 2, () -> {
            int s = r.core.sectorAt(aft), o = r.core.sectorAt(fore);
            double side = r.core.sectors().pool(s);
            r.hit("kinetic", side * 4, aft);
            r.check(r.core.sectors().down(s), "aft side open");
            r.set("perkState", fresh(r));
            r.hit("kinetic", r.core.sectors().pool(o) * 0.8, fore);
            r.check(r.perk("owed") > 0, "owes %.1f", r.perk("owed"));
            r.set("lastSector", s);
            before[0] = r.core.integrity();
        });
        double[] owed = new double[1];
        test.runAtTickTime(UP + 3, () -> owed[0] = r.perk("owed"));
        test.runAtTickTime(UP + 140, () -> {
            double paid = before[0] - r.core.integrity();
            r.check(r.perk("owed") == 0 && paid > owed[0] * 0.9, "paid %.1f of a debt of %.1f", paid, owed[0]);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 500)
    public static void swappingCardsForgivesNothing(GameTestHelper test) {
        Rig r = Rig.small(test);
        var lens = r.lens("bubble", "elastic_shell");
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
        });
        double[] due = new double[2];
        test.runAtTickTime(UP, () -> {
            r.core.setIntegrityFraction(1);
            r.hit("kinetic", 600);
            due[0] = r.perk("owed");
            due[1] = r.core.integrity();
            r.check(due[0] > 100, "owes %.1f", due[0]);
            lens.swapPerkCard(net.minecraft.world.item.ItemStack.EMPTY);
            r.core.forceRescan();
        });
        test.runAtTickTime(UP + 50, () -> {
            lens.swapCard(net.minecraft.world.item.ItemStack.EMPTY);
            r.core.forceRescan();
        });
        test.runAtTickTime(UP + 59, () -> r.check(due[1] - r.core.integrity() > due[0] * 0.45 && r.perk("owed") < due[0] * 0.55,
                "paid %.1f of %.1f without the card, %.1f left", due[1] - r.core.integrity(), due[0], r.perk("owed")));
        test.runAtTickTime(UP + 60, () -> {
            lens.swapCard(com.en001.bulwark.content.shape.ShapeCardItem.of("create_bulwark:dome"));
            lens.swapPerkCard(com.en001.bulwark.content.shape.PerkCardItem.of("create_bulwark:second_dawn"));
            r.core.forceRescan();
        });
        test.runAtTickTime(UP + 100, () -> {
            r.hit("kinetic", 1.0e5);
            due[0] = r.core.lockoutRemaining();
            r.check(r.core.state() == CoreState.LOCKOUT && r.perk("dawnAt") > r.level.getGameTime(), "first dawn: lockout %.0f", due[0]);
            lens.swapPerkCard(net.minecraft.world.item.ItemStack.EMPTY);
            r.core.forceRescan();
        });
        test.runAtTickTime(UP + 110, () -> {
            lens.swapPerkCard(com.en001.bulwark.content.shape.PerkCardItem.of("create_bulwark:second_dawn"));
            r.core.forceRescan();
        });
        test.runAtTickTime(UP + 230, () -> {
            r.hit("kinetic", 1.0e5);
            r.check(r.core.lockoutRemaining() > due[0] * 1.5, "second fall: lockout %d", r.core.lockoutRemaining());
            test.succeed();
        });
    }

    private static Object fresh(Rig r) {
        try {
            var c = r.get("perkState").getClass().getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = "room", timeoutTicks = 500)
    public static void elasticDebtFollowsTheStrength(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.lens("bubble", "elastic_shell");
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
        });
        double[] share = new double[1];
        test.runAtTickTime(20, () -> r.core.setPower(3));
        test.runAtTickTime(UP + 80, () -> {
            r.core.setIntegrityFraction(1);
            r.hit("kinetic", r.core.maxIntegrity() * 0.9);
            share[0] = r.perk("owed") / r.core.maxIntegrity();
            r.core.setPower(1);
        });
        test.runAtTickTime(UP + 82, () -> {
            double now = r.perk("owed") / r.core.maxIntegrity();
            r.check(r.core.state() != CoreState.LOCKOUT && now < share[0] * 1.05, "debt %.0f %% of the maximum before, %.0f %% after, state %s",
                    share[0] * 100, now * 100, r.core.state());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 400)
    public static void brokenDamageNumbers(GameTestHelper test) {
        Rig r = Rig.small(test);
        test.onEachTick(r::fill);
        test.runAtTickTime(UP, () -> {
            double full = r.core.integrity();
            r.hit("kinetic", Double.NaN);
            r.check(r.core.integrity() == full && r.core.state() != CoreState.LOCKOUT, "NaN damage: integrity %.1f, state %s", r.core.integrity(), r.core.state());
            r.hit("kinetic", -50);
            r.check(r.core.integrity() == full, "negative damage: integrity %.1f", r.core.integrity());
            r.hit("energy", Double.POSITIVE_INFINITY);
            r.check(Double.isFinite(r.core.integrity()) && Double.isFinite(r.core.temperature()) && r.core.state() == CoreState.LOCKOUT,
                    "infinite damage: integrity %.1f, temperature %.1f, state %s", r.core.integrity(), r.core.temperature(), r.core.state());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 500)
    public static void pulseIsConserved(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.lens("bubble", "thermal_lining");
        r.put(r.pos.east(), "creative_field_cell");
        double[] stored = {Double.NaN};
        test.onEachTick(() -> {
            r.fill();
            if (test.getTick() < UP) {
                return;
            }
            double now = r.core.fcStored(), income = r.core.lastIncome();
            test.assertTrue(now >= 0 && now <= r.core.fcCapacity() + 1.0e-6, "store " + now + " of " + r.core.fcCapacity());
            if (!Double.isNaN(stored[0])) {
                double most = Math.min(r.core.fcCapacity(), stored[0] + income);
                test.assertTrue(now <= most + 1.0e-6, "store grew from " + stored[0] + " to " + now + " on an income of " + income);
            }
            if (test.getTick() % 7 == 0) {
                double before = r.core.fcStored(), integrity = r.core.integrity();
                double lost = r.hit("thermal", 50);
                double paid = before - r.core.fcStored();
                test.assertTrue(paid >= -1.0e-9 && lost > 0, "hit paid " + paid + " Pulse and cost " + lost);
            }
            stored[0] = r.core.fcStored();
        });
        test.runAtTickTime(UP + 200, test::succeed);
    }

    @GameTest(template = "room", timeoutTicks = 500)
    public static void sectorsAddUp(GameTestHelper test) {
        Rig r = Rig.small(test);
        test.onEachTick(r::fill);
        test.runAtTickTime(UP, () -> r.core.setSectorMode(true));
        java.util.Random random = new java.util.Random(7);
        for (int i = 1; i <= 200; i++) {
            test.runAtTickTime(UP + i, () -> {
                SectorModel s = r.core.sectors();
                double sum = 0;
                for (int k = 0; k < SectorModel.COUNT; k++) {
                    sum += s.pool(k);
                    test.assertTrue(s.pool(k) >= 0 && s.pool(k) <= s.capacity(k) * 1.0001, "side " + k + " holds " + s.pool(k) + " of " + s.capacity(k));
                }
                if (r.core.state().projecting()) {
                    test.assertTrue(Math.abs(sum - r.core.integrity()) < 1.0e-3 * r.core.maxIntegrity(), "sides " + sum + " but integrity " + r.core.integrity());
                }
                Vec3 at = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(4).add(0.5, 0.5, 0.5);
                double before = r.core.integrity();
                double lost = r.hit("kinetic", random.nextDouble() * 60, at);
                test.assertTrue(lost >= -1.0e-6, "a hit added " + -lost + " integrity, had " + before);
            });
        }
        test.runAtTickTime(UP + 201, test::succeed);
    }

    @GameTest(template = "room", timeoutTicks = 60)
    public static void anUnknownModeIsTheFirstOne(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        BlockPos at = test.absolutePos(new BlockPos(3, 3, 4)), linkAt = test.absolutePos(new BlockPos(6, 3, 4));
        level.setBlockAndUpdate(at, Rig.block("emergency_rack"));
        level.setBlockAndUpdate(linkAt, Rig.block("field_link"));
        for (int bad : new int[]{99, -1, Integer.MIN_VALUE}) {
            for (BlockPos p : new BlockPos[]{at, linkAt}) {
                CompoundTag t = level.getBlockEntity(p).saveWithoutMetadata(level.registryAccess());
                t.putInt("ScrollValue", bad);
                level.getBlockEntity(p).loadWithComponents(t, level.registryAccess());
            }
            test.assertTrue(((com.en001.bulwark.content.energy.EmergencyRackBlockEntity) level.getBlockEntity(at)).mode() == com.en001.bulwark.content.energy.EmergencyRackBlockEntity.Mode.BOTH, "rack mode " + bad);
            ((com.en001.bulwark.content.link.FieldLinkBlockEntity) level.getBlockEntity(linkAt)).channel();
        }
        System.out.println("PROBE unknown modes: fine");
        test.runAfterDelay(10, test::succeed);
    }
}
