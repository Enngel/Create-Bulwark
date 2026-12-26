package com.en001.bwprobe;

import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.Fields;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Supplier;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class CrossingRules {
    private static final int UP = 130, TURN = 40;

    private static Rig shut(GameTestHelper test) {
        Rig r = Rig.at(test, new BlockPos(20, 2, 20));
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
        });
        test.runAtTickTime(20, () -> {
            PassageStore.setOwner(r.be, player(r, "CrossOwner").getUUID());
            PassageStore.set(r.be, PassageRules.decode("players=block;vehicles=block;passive=block;hostile=block;allies=pass"));
        });
        return r;
    }

    private static Entity player(Rig r, String name) {
        return r.player(name, GameType.SURVIVAL, Vec3.atCenterOf(r.pos.offset(8, 0, 0)));
    }

    private static Entity cat(Rig r) {
        Cat cat = EntityType.CAT.create(r.level);
        cat.setTame(true, false);
        cat.setOwnerUUID(player(r, "CrossOwner").getUUID());
        cat.setNoAi(true);
        return cat;
    }

    private static void board(Entity e, Entity vehicle) {
        if (!(e instanceof net.neoforged.neoforge.common.util.FakePlayer)) {
            e.startRiding(vehicle, true);
            return;
        }
        try {
            var field = Entity.class.getDeclaredField("vehicle");
            field.setAccessible(true);
            field.set(e, vehicle);
            var add = Entity.class.getDeclaredMethod("addPassenger", Entity.class);
            add.setAccessible(true);
            add.invoke(vehicle, e);
        } catch (ReflectiveOperationException x) {
            throw new IllegalStateException(x);
        }
    }

    private static void go(Rig r, int at, String name, boolean enters, double step, boolean boat, Supplier<Entity[]> crew) {
        Entity[] vehicle = new Entity[1];
        int steps = (int) Math.ceil(6 / step);
        r.test.runAtTickTime(at, () -> {
            Entity[] all = crew.get();
            vehicle[0] = boat ? EntityType.BOAT.create(r.level) : all[0];
            vehicle[0].setPos(r.pos.getX() + 0.5 + steps * step, r.pos.getY() + 1, r.pos.getZ() + 0.5);
            vehicle[0].setNoGravity(true);
            r.level.addFreshEntity(vehicle[0]);
            if (boat) {
                for (Entity e : all) {
                    e.setPos(vehicle[0].position());
                    if (!(e instanceof net.minecraft.world.entity.player.Player)) {
                        r.level.addFreshEntity(e);
                    }
                    board(e, vehicle[0]);
                    r.test.assertTrue(vehicle[0].hasPassenger(e), e + " does not board");
                }
            }
        });
        for (int i = 1; i <= steps; i++) {
            r.test.runAtTickTime(at + 2 + i, () -> {
                vehicle[0].setDeltaMovement(Vec3.ZERO);
                vehicle[0].setPos(vehicle[0].position().add(-step, 0, 0));
            });
        }
        r.test.runAtTickTime(at + steps + 4, () -> {
            FieldShell shell = Fields.at(r.level, r.pos);
            boolean in = shell != null && shell.contains(vehicle[0].getBoundingBox().getCenter());
            int aboard = vehicle[0].getPassengers().size();
            double x = vehicle[0].getX() - r.pos.getX() - 0.5;
            for (Entity e : vehicle[0].getPassengers()) {
                e.stopRiding();
                if (!(e instanceof net.minecraft.world.entity.player.Player)) {
                    e.discard();
                }
            }
            vehicle[0].discard();
            r.check(r.online() && in == enters, "%s: %s (x %.1f, %d aboard)", name, in ? "inside" : "kept out", x, aboard);
        });
    }

    @GameTest(template = "hall", timeoutTicks = 700)
    public static void nobodyTakesAStrangerAlong(GameTestHelper test) {
        Rig r = shut(test);
        int t = UP;
        go(r, t, "a stranger in a boat", false, 0.4, true, () -> new Entity[]{player(r, "CrossStranger")});
        go(r, t += TURN, "a stranger with the owner's cat", false, 0.4, true, () -> new Entity[]{player(r, "CrossStranger"), cat(r)});
        go(r, t += TURN, "the owner's cat in front of a stranger", false, 0.4, true, () -> new Entity[]{cat(r), player(r, "CrossStranger")});
        go(r, t += TURN, "a stranger with the owner", false, 0.4, true, () -> new Entity[]{player(r, "CrossOwner"), player(r, "CrossStranger")});
        go(r, t += TURN, "the owner", true, 0.4, true, () -> new Entity[]{player(r, "CrossOwner")});
        go(r, t += TURN, "the owner with the cat", true, 0.4, true, () -> new Entity[]{player(r, "CrossOwner"), cat(r)});
        go(r, t += TURN, "the owner's cat alone in a boat", true, 0.4, true, () -> new Entity[]{cat(r)});
        go(r, t += TURN, "the owner's cat on foot", true, 0.4, false, () -> new Entity[]{cat(r)});
        test.runAtTickTime(t + TURN, test::succeed);
    }

    @GameTest(template = "hall", timeoutTicks = 700)
    public static void nobodyIsTooFast(GameTestHelper test) {
        Rig r = shut(test);
        int t = UP;
        for (double step : new double[]{0.3, 0.9, 1.6, 2.5, 3.5, 6, 7.5}) {
            fly(r, t, step);
            t += (int) Math.ceil(12 / step) + 10;
        }
        test.runAtTickTime(t, test::succeed);
    }

    private static void fly(Rig r, int at, double step) {
        int steps = (int) Math.ceil(12 / step);
        Entity boat = EntityType.BOAT.create(r.level);
        r.test.runAtTickTime(at, () -> {
            boat.setNoGravity(true);
            boat.moveTo(r.pos.getX() + 0.5 + steps * step, r.pos.getY() + 1, r.pos.getZ() + 0.5, 0, 0);
            r.level.addFreshEntity(boat);
        });
        for (int i = 0; i < steps; i++) {
            r.test.runAtTickTime(at + 1 + i, () -> {
                if (boat.getDeltaMovement().x <= 0) {
                    boat.setDeltaMovement(-step / 0.9, 0, 0);
                }
            });
        }
        r.test.runAtTickTime(at + steps + 2, () -> {
            FieldShell shell = Fields.at(r.level, r.pos);
            boolean in = shell != null && shell.contains(boat.getBoundingBox().getCenter());
            double x = boat.getX() - r.pos.getX() - 0.5;
            boat.discard();
            r.check(r.online() && !in, "a boat at %.1f blocks a tick: %s (x %.1f)", step, in ? "inside" : "kept out", x);
        });
    }
}
