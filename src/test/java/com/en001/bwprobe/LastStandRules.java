package com.en001.bwprobe;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.energy.EmergencyRackBlockEntity;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class LastStandRules {
    private static final int UP = 60;

    private static Rig warded(GameTestHelper test, BlockPos at, String... more) {
        Rig r = Rig.at(test, at);
        r.put(r.pos.south(), "ward_plate");
        for (int i = 0; i < more.length; i++) {
            r.put(r.pos.east(i + 1), more[i]);
        }
        test.onEachTick(() -> {
            r.fill();
            if (test.getTick() < UP) {
                r.core.setPulseFraction(1);
            }
        });
        test.runAtTickTime(UP - 5, () -> {
            r.set("wardStore", r.core.maxIntegrity());
            r.core.setIntegrityFraction(1);
        });
        return r;
    }

    private static Rig warded(GameTestHelper test) {
        return warded(test, new BlockPos(4, 2, 4));
    }

    private static void fell(Rig r) {
        fell(r, new Vec3(0.5, 0.5, 4.5));
    }

    private static void fell(Rig r, Vec3 from) {
        r.set("harmonicType", "");
        r.set("regenDelayOverride", 0);
        r.core.setPulseFraction(0);
        r.hit("kinetic", r.core.integrity() + 1, from);
    }

    private static boolean holding(Rig r) {
        return r.number("wardHolding") == 1;
    }

    private static final class Stand {
        double left, start;
        int ticks, ended;
        String end = "still holding";

        static Stand follow(Rig r, String name, java.util.function.Supplier<CoreAssembly> core, int from) {
            Stand s = new Stand();
            r.test.onEachTick(() -> {
                CoreAssembly c = core.get();
                if (r.test.getTick() <= from ||
                         s.ended > 0 || c == null) {
                    return;
                }
                double now = c.integrityFraction();
                if (!c.wardHolding()) {
                    s.ended = (int) r.test.getTick();
                    int lockout = c.save().getInt("Lockout");
                    s.end = "%s with %.1f %%, lockout %d".formatted(c.state(), now * 100, lockout);
                    r.check(c.state() == CoreState.LOCKOUT && lockout > 0 && now == 0, "%s: after %d ticks it ends as %s", name, s.ticks, s.end);
                    return;
                }
                if (s.ticks++ == 0) {
                    s.start = s.left = now;
                }
                r.test.assertTrue(now <= s.left + 1.0e-3 && now <= s.start + 1.0e-3, name + ": a last stand gained: from " + s.left + " (first " + s.start + ") to " + now + ", " + c.state());
                s.left = now;
            });
            return s;
        }
    }

    @GameTest(template = "room", timeoutTicks = 400)
    public static void itEndsInTheCollapseItPutOff(GameTestHelper test) {
        Rig r = warded(test);
        test.runAtTickTime(UP, () -> {
            r.check(r.online(), "up");
            fell(r);
            r.check(holding(r) && r.core.integrityFraction() <= BulwarkConfig.get(BulwarkConfig.WARD_STORE) + 1.0e-6, "holds with %.1f %%", r.core.integrityFraction() * 100);
        });
        Stand s = Stand.follow(r, "left alone", () -> r.core, UP);
        test.runAtTickTime(UP + 220, () -> {
            int most = BulwarkConfig.get(BulwarkConfig.WARD_TICKS) + 1;
            r.check(s.ended > 0 && s.ticks <= most && s.ticks > most / 2, "it lasted %d ticks", s.ticks);
            r.check(r.number("wardStore") == 0, "store %.1f", r.number("wardStore"));
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 600)
    public static void noWayOutOfIt(GameTestHelper test) {
        String[] way = {"off and on", "strength to 3", "sectors on", "plate broken", "sectors on and off", "standby"};
        for (int i = 0; i < way.length; i++) {
            String w = way[i];
            Rig r = warded(test, new BlockPos(6 + i % 3 * 13, 2, 10 + i / 3 * 18));
            test.runAtTickTime(UP, () -> {
                fell(r);
                r.check(holding(r), "%s: holds", w);
            });
            Stand s = Stand.follow(r, w, () -> r.core, UP);
            test.runAtTickTime(UP + 5, () -> {
                switch (w) {
                    case "off and on", "standby" -> r.power(false);
                    case "strength to 3" -> r.core.setPower(3);
                    case "sectors on", "sectors on and off" -> r.core.setSectorMode(true);
                    case "plate broken" -> r.level.destroyBlock(r.pos.south(), true);
                    default -> throw new IllegalStateException(w);
                }
            });
            test.runAtTickTime(UP + 12, () -> {
                if (w.equals("off and on")) {
                    r.power(true);
                } else if (w.equals("sectors on and off")) {
                    r.core.setSectorMode(false);
                }
            });
            test.runAtTickTime(UP + 230, () -> r.check(s.ended > 0 && s.ticks <= BulwarkConfig.get(BulwarkConfig.WARD_TICKS) + 1, "%s: lasted %d ticks, %s", w, s.ticks, s.end));
        }
        test.runAtTickTime(UP + 235, test::succeed);
    }

    @GameTest(template = "room", timeoutTicks = 400)
    public static void aReloadGivesNoTime(GameTestHelper test) {
        Rig r = warded(test);
        double[] left = new double[1];
        BulwarkGeneratorBlockEntity[] be = new BulwarkGeneratorBlockEntity[1];
        test.runAtTickTime(UP, () -> fell(r));
        test.runAtTickTime(UP + 100, () -> {
            left[0] = r.core.integrityFraction();
            r.check(holding(r) && left[0] > 0, "half way with %.1f %%", left[0] * 100);
            CompoundTag t = r.be.saveWithFullMetadata(r.level.registryAccess());
            var state = r.be.getBlockState();
            r.level.removeBlockEntity(r.pos);
            r.level.setBlockEntity(BlockEntity.loadStatic(r.pos, state, t, r.level.registryAccess()));
            be[0] = (BulwarkGeneratorBlockEntity) r.level.getBlockEntity(r.pos);
        });
        test.onEachTick(() -> {
            if (be[0] != null) {
                Rig.fill(be[0].bulwark$assembly());
            }
        });
        Stand s = Stand.follow(r, "after the reload", () -> be[0] == null ? null : be[0].bulwark$assembly(), UP + 101);
        test.runAtTickTime(UP + 230, () -> {
            r.check(s.ended > 0 && s.ticks <= 102 && s.start <= left[0] + 1.0e-3, "it lasted %d more ticks, from %.1f %%", s.ticks, s.start * 100);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 300)
    public static void aCellEndsIt(GameTestHelper test) {
        Rig r = warded(test, new BlockPos(4, 2, 4), "emergency_rack");
        test.runAtTickTime(UP, () -> {
            fell(r);
            r.check(holding(r), "holds");
            EmergencyRackBlockEntity rack = (EmergencyRackBlockEntity) r.level.getBlockEntity(r.pos.east());
            rack.items().insertItem(0, new ItemStack(Rig.item("emergency_cell")), false);
        });
        test.runAtTickTime(UP + 20, () -> {
            double before = r.core.integrity();
            r.set("harmonicType", "");
            r.hit("kinetic", before + 1, new Vec3(-2.5, 0.5, 1.5));
            r.check(!holding(r) && r.core.integrity() > before, "saved: %.1f to %.1f, %s%s, first in the log %s", before, r.core.integrity(), r.core.state(),
                    holding(r) ? ", holding" : "", r.core.log().get(0));
        });
        test.runAtTickTime(UP + 60, () -> {
            r.check(!holding(r) && r.core.state().projecting(), "still up, %s", r.core.state());
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 200)
    public static void onlyThePlaceAroundItHolds(GameTestHelper test) {
        Rig r = warded(test, new BlockPos(20, 2, 20));
        double radius = BulwarkConfig.get(BulwarkConfig.WARD_RADIUS);
        test.runAtTickTime(UP, () -> {
            fell(r);
            double before = r.core.integrity();
            Vec3 plate = new Vec3(0.5, 0.5, 1.5);
            r.hit("kinetic", 5, plate.add(0, 0, -radius - 0.5));
            r.check(r.core.integrity() == before, "a shot outside the ward cost %.1f", before - r.core.integrity());
            r.set("harmonicType", "");
            r.hit("kinetic", 5, plate.add(0, 1, 0));
            r.check(r.core.integrity() < before, "a shot at the plate cost %.1f", before - r.core.integrity());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 300)
    public static void aCellGoesFirst(GameTestHelper test) {
        Rig r = warded(test, new BlockPos(4, 2, 4), "emergency_rack");
        EmergencyRackBlockEntity[] rack = new EmergencyRackBlockEntity[1];
        test.runAtTickTime(UP - 4, () -> {
            rack[0] = (EmergencyRackBlockEntity) r.level.getBlockEntity(r.pos.east());
            rack[0].items().insertItem(0, new ItemStack(Rig.item("emergency_cell")), false);
            rack[0].items().insertItem(1, new ItemStack(Rig.item("emergency_cell")), false);
        });
        test.runAtTickTime(UP, () -> {
            double store = r.number("wardStore");
            fell(r);
            r.check(!holding(r) && r.core.integrity() > 0 && r.number("wardStore") == store, "the cell saves it: %.0f, store %.0f", r.core.integrity(), r.number("wardStore"));
            fell(r, new Vec3(-3.5, 0.5, 0.5));
            r.check(holding(r) && rack[0].fullSlot() == 1, "in the cell's pause the plate holds, the second cell is still full: %s, %.1f, %s, slot %d", r.core.state(),
                    r.core.integrity(), r.core.log().get(0), rack[0].fullSlot());
        });
        test.runAtTickTime(UP + 230, () -> {
            r.say("then " + r.core.state() + ", second cell " + (rack[0].fullSlot() == 1 ? "unused" : "spent") + ", integrity " + r.core.integrity());
            r.check(!holding(r), "the stand is over");
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void twoPlatesAreOne(GameTestHelper test) {
        Rig r = warded(test, new BlockPos(20, 2, 20), "field_bus", "ward_plate");
        test.runAtTickTime(UP, () -> {
            r.check(r.number("wardStore") <= r.core.maxIntegrity() * BulwarkConfig.get(BulwarkConfig.WARD_STORE) + 1.0e-6, "one store: %.0f of %.0f", r.number("wardStore"), r.core.maxIntegrity());
            fell(r);
            r.check(holding(r), "holds");
            r.level.destroyBlock(r.pos.offset((BlockPos) r.get("wardPos")), false);
        });
        Stand s = Stand.follow(r, "with a second plate", () -> r.core, UP);
        test.runAtTickTime(UP + 230, () -> {
            r.check(s.ended > 0 && s.ticks <= BulwarkConfig.get(BulwarkConfig.WARD_TICKS) + 1, "the stand lasted %d ticks after its plate broke", s.ticks);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void aShipLeavesDuringIt(GameTestHelper test) {
        Rig r = warded(test, new BlockPos(20, 6, 20));
        CoreAssembly[] aboard = new CoreAssembly[1];
        double[] left = new double[1];
        test.runAtTickTime(UP, () -> fell(r));
        test.runAtTickTime(UP + 50, () -> {
            left[0] = r.core.integrityFraction();
            r.check(holding(r) && left[0] > 0, "holds with %.1f %%", left[0] * 100);
            java.util.List<BlockPos> hull = java.util.List.of(r.pos, r.pos.below(), r.pos.south());
            var sub = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(r.level, r.pos, hull, dev.ryanhcode.sable.companion.math.BoundingBox3i.from(hull));
            for (var holder : sub.getPlot().getLoadedChunks()) {
                for (BlockEntity be : r.level.getChunkAt(holder.getPos().getWorldPosition()).getBlockEntities().values()) {
                    if (be instanceof BulwarkGeneratorBlockEntity g) {
                        aboard[0] = g.bulwark$assembly();
                    }
                }
            }
            test.assertTrue(aboard[0] != null, "no generator aboard");
        });
        test.onEachTick(() -> {
            if (aboard[0] != null) {
                Rig.fill(aboard[0]);
            }
        });
        Stand s = Stand.follow(r, "aboard", () -> aboard[0], UP + 51);
        test.runAtTickTime(UP + 230, () -> {
            r.check(s.ended > 0 && s.ticks <= 155 && s.start <= left[0] + 1.0e-3, "aboard it lasted %d more ticks, from %.1f %%", s.ticks, s.start * 100);
            test.succeed();
        });
    }

    private static Rig[] pair(GameTestHelper test, boolean plateOnLeader) {
        Rig a = Rig.at(test, new BlockPos(9, 2, 20)), b = Rig.at(test, new BlockPos(24, 2, 20));
        for (int i = 1; i < 15; i++) {
            a.put(a.pos.east(i), "field_bus");
        }
        Rig leader = a.pos.asLong() < b.pos.asLong() ? a : b, follower = leader == a ? b : a;
        Rig plate = plateOnLeader ? leader : follower;
        plate.put(plate.pos.south(), "ward_plate");
        test.onEachTick(() -> {
            a.fill();
            b.fill();
            if (test.getTick() < UP) {
                a.core.setPulseFraction(1);
                b.core.setPulseFraction(1);
            }
        });
        return new Rig[]{leader, follower};
    }

    private static void share(Rig[] both, CoreAssembly.MultiCore how) {
        for (Rig r : both) {
            r.core.setMultiCore(how);
        }
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aFleetFallsTogether(GameTestHelper test) {
        Rig[] both = pair(test, true);
        Rig leader = both[0], follower = both[1];
        test.runAtTickTime(UP - 40, () -> share(both, CoreAssembly.MultiCore.SHARED));
        test.runAtTickTime(UP + 10, () -> {
            leader.check(follower.core.fleetLeader() != null && leader.online() && follower.online(), "a fleet, plate found %s", leader.core.wardFill());
            leader.set("wardStore", leader.core.maxIntegrity());
            leader.core.setIntegrityFraction(1);
        });
        test.runAtTickTime(UP + 12, () -> {
            fell(leader);
            leader.check(holding(leader), "the leader holds");
        });
        test.runAtTickTime(UP + 16, () -> {
            Vec3 far = new Vec3(0.5, 0.5, 4.9);
            leader.set("harmonicType", "");
            double before = leader.core.integrity();
            follower.hit("kinetic", 3, far);
            leader.check(before == leader.core.integrity(), "a hit on the follower, far from the plate, goes through: %.1f to %.1f", before, leader.core.integrity());
            leader.check(follower.core.openedByFall(follower.level, follower.pos, far), "and so does whoever walks in there");
            leader.check(!leader.core.openedByFall(leader.level, leader.pos, new Vec3(0.5, 0.5, 4.9)), "beside the plate nobody does");
        });
        test.runAtTickTime(UP + 260, () -> {
            leader.check(leader.core.state() == CoreState.LOCKOUT && follower.core.state() == CoreState.LOCKOUT, "both end down: %s, %s", leader.core.state(), follower.core.state());
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void aFleetIsNoHospital(GameTestHelper test) {
        Rig[] both = pair(test, false);
        Rig leader = both[0], follower = both[1];
        leader.put(leader.pos.north(), "flywheel_capacitor");
        test.runAtTickTime(UP - 5, () -> {
            follower.set("wardStore", follower.core.maxIntegrity());
            follower.core.setIntegrityFraction(1);
        });
        test.runAtTickTime(UP, () -> {
            fell(follower);
            follower.check(holding(follower) && leader.online(), "the later follower holds, the other is well");
        });
        Stand s = Stand.follow(follower, "in and out of a fleet", () -> follower.core.fleetLeader() == null
                && Double.isNaN(follower.number("ownShare")) ? follower.core : null, UP);
        test.runAtTickTime(UP + 50, () -> share(both, CoreAssembly.MultiCore.SHARED));
        test.runAtTickTime(UP + 100, () -> {
            follower.check(follower.core.fleetLeader() != null && s.ended == 0, "joined after %d ticks of its stand, shows %.0f %%", s.ticks, follower.core.integrityFraction() * 100);
            share(both, CoreAssembly.MultiCore.INDEPENDENT);
        });
        test.runAtTickTime(UP + 330, () -> {
            follower.check(s.ended > 0, "then %d ticks in all, %s", s.ticks, s.end);
            test.succeed();
        });
    }
}
