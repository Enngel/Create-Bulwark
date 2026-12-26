package com.en001.bwprobe;

import com.en001.bulwark.core.PassageStore;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class PeopleRules {
    private static final int UP = 130;

    private static FakePlayer join(Rig r, String name, GameType mode, Vec3 at) {
        FakePlayer p = r.player(name, mode, at);
        if (!p.isAddedToLevel()) {
            r.level.addNewPlayer(p);
        }
        p.setPos(at);
        return p;
    }

    private static void leave(FakePlayer... players) {
        for (FakePlayer p : players) {
            p.serverLevel().removePlayerImmediately(p, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "room", timeoutTicks = 500, batch = "people1")
    public static void hearthHealsFriendsForPulse(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.lens("dome", "hearth");
        boolean[] pulse = {true};
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(pulse[0] ? 1 : 0);
        });
        FakePlayer[] p = new FakePlayer[2];
        LivingEntity[] villager = new LivingEntity[1];
        test.runAtTickTime(UP, () -> {
            Vec3 in = Vec3.atCenterOf(r.pos.offset(1, 0, 1));
            p[0] = join(r, "HearthOwner", GameType.SURVIVAL, in);
            p[1] = join(r, "HearthStranger", GameType.SURVIVAL, in);
            PassageStore.setOwner(r.be, p[0].getUUID());
            villager[0] = test.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(3, 2, 3));
            villager[0].setNoGravity(true);
            for (LivingEntity e : new LivingEntity[]{p[0], p[1], villager[0]}) {
                e.setHealth(5);
            }
        });
        test.runAtTickTime(UP + 45, () -> {
            r.check(p[0].getHealth() > 5 && villager[0].getHealth() > 5, "owner %.1f, villager %.1f", p[0].getHealth(), villager[0].getHealth());
            r.check(p[1].getHealth() == 5, "stranger %.1f", p[1].getHealth());
            pulse[0] = false;
            p[0].setHealth(5);
        });
        test.runAtTickTime(UP + 110, () -> {
            r.check(p[0].getHealth() <= 6, "without Pulse the owner stays at %.1f", p[0].getHealth());
            pulse[0] = true;
            r.hit("kinetic", 1);
            p[0].setHealth(5);
        });
        test.runAtTickTime(UP + 180, () -> {
            r.check(p[0].getHealth() == 5, "in a fight the owner stays at %.1f", p[0].getHealth());
            leave(p);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 400, batch = "people2")
    public static void hearthTakesTurns(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.lens("dome", "hearth");
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
            r.core.setPulseFraction(90 / r.number("fcStored"));
        });
        LivingEntity[] v = new LivingEntity[2];
        test.runAtTickTime(UP, () -> {
            for (int i = 0; i < 2; i++) {
                v[i] = test.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(3, 2, 2 + i));
                v[i].setNoGravity(true);
                v[i].setHealth(5);
            }
        });
        test.runAtTickTime(UP + 125, () -> {
            float a = v[0].getHealth(), b = v[1].getHealth();
            r.check(a + b >= 14 && Math.abs(a - b) <= 1, "six treatments, two villagers: %.1f and %.1f", a, b);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 400, batch = "people2")
    public static void sentryShowsStrangersOnly(GameTestHelper test) {
        Rig r = Rig.small(test);
        r.lens("dome", "sentry_light");
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
        });
        FakePlayer[] p = new FakePlayer[5];
        test.runAtTickTime(UP, () -> {
            Vec3 in = Vec3.atCenterOf(r.pos.offset(1, 0, 1)), out = Vec3.atCenterOf(r.pos.offset(4, 0, 4));
            p[0] = join(r, "SentryOwner", GameType.SURVIVAL, in);
            p[1] = join(r, "SentryStranger", GameType.SURVIVAL, in);
            p[2] = join(r, "SentryBuilder", GameType.CREATIVE, in);
            p[3] = join(r, "SentryGhost", GameType.SPECTATOR, in);
            p[4] = join(r, "SentryPasser", GameType.SURVIVAL, out);
            PassageStore.setOwner(r.be, p[0].getUUID());
        });
        test.runAtTickTime(UP + 25, () -> {
            boolean[] glow = new boolean[5];
            for (int i = 0; i < 5; i++) {
                glow[i] = p[i].hasEffect(MobEffects.GLOWING);
                p[i].removeAllEffects();
            }
            leave(p);
            r.check(!glow[0] && glow[1] && !glow[2] && !glow[3] && !glow[4], "glowing: owner %s, stranger %s, creative %s, spectator %s, outside %s",
                    glow[0], glow[1], glow[2], glow[3], glow[4]);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 400, batch = "people3")
    public static void featherCatchesFriends(GameTestHelper test) {
        feather(test, false);
    }

    @GameTest(template = "hall", timeoutTicks = 400, batch = "people4")
    public static void featherCatchesFriendsOnAShip(GameTestHelper test) {
        feather(test, true);
    }

    private static void feather(GameTestHelper test, boolean ship) {
        Rig r = ship ? Rig.ship(test, new BlockPos(10, 3, 10), "bubble", "feather_field") : Rig.small(test);
        if (!ship) {
            r.lens("bubble", "feather_field");
        }
        boolean[] pulse = {true};
        test.onEachTick(() -> {
            r.fill();
            if (!pulse[0]) {
                r.core.setPulseFraction(0);
            }
        });
        test.runAtTickTime(UP, () -> r.core.setPulseFraction(1));
        test.runAtTickTime(UP + 21, () -> {
            Vec3 in = com.en001.bulwark.util.WorldPos.of(r.level, Vec3.atCenterOf(r.pos.offset(0, 1, 1)));
            FakePlayer owner = r.player("FeatherOwner", GameType.SURVIVAL, in), stranger = r.player("FeatherStranger", GameType.SURVIVAL, in);
            PassageStore.setOwner(r.be, owner.getUUID());
            double full = r.core.fcStored();
            r.check(r.online() && fall(owner, 13), "the owner's fall is caught (ship %s, perk %s)", ship, r.core.shape().perk() == null ? "none" : r.core.shape().perk().id());
            double paid = full - r.core.fcStored();
            r.check(paid > 0, "for %.0f Pulse", paid);
            r.check(!fall(stranger, 13) && r.core.fcStored() == full - paid, "a stranger's is not, and costs nothing");
            owner.setPos(in.add(0, 30, 0));
            r.check(!fall(owner, 13), "nor a fall outside the field");
            owner.setPos(in);
            r.core.setPulseFraction(0);
            r.set("fcIncome", 0.0);
            r.check(!fall(owner, 13), "nor one without Pulse");
            test.succeed();
        });
    }

    private static boolean fall(LivingEntity who, float blocks) {
        return NeoForge.EVENT_BUS.post(new LivingFallEvent(who, blocks, 1)).isCanceled();
    }
}
