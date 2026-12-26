package com.en001.bwprobe;

import com.en001.bulwark.content.personal.PersonalConfig;
import com.en001.bulwark.content.personal.PersonalFieldUnitItem;
import com.en001.bulwark.content.personal.UnitProtocol;
import com.en001.bulwark.content.personal.UnitRules;
import com.en001.bulwark.content.personal.UnitState;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.util.WorldPos;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class PersonalRules {
    private static final int UP = 130;

    private static final class Wearer extends FakePlayer {

        Wearer(GameTestHelper test, String name, Vec3 at) {
            super(test.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(("bwprobe:" + name).getBytes(StandardCharsets.UTF_8)), name));
            setGameMode(GameType.SURVIVAL);
            setPos(at);
            getInventory().clearContent();
            try {
                Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                f.setAccessible(true);
                f.setInt(this, 0);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public boolean isInvulnerableTo(DamageSource source) {
            return false;
        }

        @Override
        public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) {
            return true;
        }

        Wearer wears(UnitProtocol protocol, int charge) {
            ItemStack unit = new ItemStack(Rig.item("personal_field_unit"));
            PersonalFieldUnitItem.set(unit, UnitState.EMPTY.withCharge(charge).withProtocol(protocol));
            setItemInHand(InteractionHand.OFF_HAND, unit);
            return this;
        }

        UnitState unit() {
            return PersonalFieldUnitItem.state(getOffhandItem());
        }

        float lose(DamageSource s, float amount) {
            invulnerableTime = 0;
            float before = getHealth();
            hurt(s, amount);
            return before - getHealth();
        }

        void use(InteractionHand hand) {
            gameMode.useItem(this, level(), getItemInHand(hand), hand);
        }
    }

    private static Wearer wearer(GameTestHelper test, String name) {
        return new Wearer(test, name, Vec3.atCenterOf(test.absolutePos(new BlockPos(4, 2, 4))));
    }

    private static LivingEntity attacker(GameTestHelper test) {
        return test.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 6));
    }

    private static void check(GameTestHelper test, boolean ok, String text, Object... args) {
        String s = String.format(Locale.ROOT, text, args);
        System.out.println("PROBE " + test.testInfo.getTestName() + " t=" + test.getTick() + " " + (ok ? "ok   " : "FAIL ") + s);
        test.assertTrue(ok, s);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.02;
    }

    @GameTest(template = "room", timeoutTicks = 60, batch = "personal1")
    public static void itWorksOnWhatArmourLeaves(GameTestHelper test) {
        DamageSource blow = test.getLevel().damageSources().mobAttack(attacker(test));
        Wearer bare = wearer(test, "UnitNone"), reserve = wearer(test, "UnitReserve").wears(UnitProtocol.RESERVE, UnitRules.CAPACITY),
                grid = wearer(test, "UnitGrid").wears(UnitProtocol.GRID, UnitRules.CAPACITY);
        for (Wearer w : new Wearer[]{bare, reserve, grid}) {
            w.getAttribute(Attributes.ARMOR).setBaseValue(15);
        }
        float past = bare.lose(blow, 12), r = reserve.lose(blow, 12), g = grid.lose(blow, 12);
        check(test, past > 4 && past < 12, "armour alone lets %.2f of 12 through", past);
        check(test, near(r, past * 0.5) && Math.abs(UnitRules.CAPACITY - reserve.unit().charge() - (past - r) * 1000) <= 1,
                "Reserve: %.2f lost, %d Pulse paid", r, UnitRules.CAPACITY - reserve.unit().charge());
        check(test, near(g, past * 0.7), "Grid: %.2f lost, %d Pulse paid", g, UnitRules.CAPACITY - grid.unit().charge());
        for (Wearer w : new Wearer[]{bare, reserve}) {
            w.setHealth(20);
            w.getAttribute(Attributes.ARMOR).setBaseValue(0);
        }
        check(test, near(reserve.lose(blow, 19), 11), "a blow of 19 leaves %.1f health with Reserve", reserve.getHealth());
        reserve.wears(UnitProtocol.RESERVE, 1_500).setHealth(20);
        check(test, near(reserve.lose(blow, 10), 8.5) && reserve.unit().charge() == 0, "1,500 Pulse take 1.5 of 10: %.1f health left, %d Pulse",
                reserve.getHealth(), reserve.unit().charge());
        reserve.setHealth(20);
        check(test, near(reserve.lose(blow, 10), 10), "empty: %.1f health left", reserve.getHealth());
        ItemStack unit = new ItemStack(Rig.item("personal_field_unit"));
        PersonalFieldUnitItem.set(unit, UnitState.EMPTY.withCharge(UnitRules.CAPACITY));
        bare.setHealth(20);
        bare.getInventory().add(unit);
        check(test, near(bare.lose(blow, 10), 10), "a unit in the bag: %.1f health left", bare.getHealth());
        test.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 60, batch = "personal2")
    public static void whatPassesArmourPassesTheUnit(GameTestHelper test) {
        var d = test.getLevel().damageSources();
        LivingEntity zombie = attacker(test);
        Map<String, DamageSource> passes = new LinkedHashMap<>(), stopped = new LinkedHashMap<>();
        passes.put("lava", d.lava());
        passes.put("fire", d.inFire());
        passes.put("burning", d.onFire());
        passes.put("magma", d.hotFloor());
        passes.put("fall", d.fall());
        passes.put("magic", d.magic());
        passes.put("drowning", d.drown());
        passes.put("hunger", d.starve());
        passes.put("void", d.fellOutOfWorld());
        passes.put("/kill", d.genericKill());
        stopped.put("blow", d.mobAttack(zombie));
        stopped.put("explosion", d.explosion(zombie, zombie));
        stopped.put("cactus", d.cactus());
        stopped.put("lightning", d.lightningBolt());
        Wearer w = wearer(test, "UnitTypes");
        StringBuilder wrong = new StringBuilder();
        for (boolean stops : new boolean[]{false, true}) {
            for (var e : (stops ? stopped : passes).entrySet()) {
                w.wears(UnitProtocol.RESERVE, UnitRules.CAPACITY).setHealth(20);
                float lost = w.lose(e.getValue(), 4);
                if (!near(lost, stops ? 2 : 4) || w.unit().charge() != (stops ? 38_000 : UnitRules.CAPACITY)) {
                    wrong.append(' ').append(e.getKey()).append(' ').append(lost).append('/').append(w.unit().charge());
                }
            }
        }
        check(test, wrong.isEmpty(), "%d kinds pass, %d are halved; wrong:%s", passes.size(), stopped.size(), wrong.isEmpty() ? " none" : wrong);
        test.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 200, batch = "personal3")
    public static void emergencyOpensOnceAndRests(GameTestHelper test) {
        DamageSource blow = test.getLevel().damageSources().mobAttack(attacker(test));
        Wearer w = wearer(test, "UnitEmergency").wears(UnitProtocol.EMERGENCY, UnitRules.CAPACITY);
        w.setHealth(20);
        check(test, near(w.lose(blow, 10), 10) && w.unit().charge() == UnitRules.CAPACITY, "20 - 10: it waits, %.0f health", w.getHealth());
        check(test, near(w.lose(blow, 5), 0), "10 - 5 would leave 5: it opens, %.0f health, %d Pulse", w.getHealth(), w.unit().charge());
        check(test, near(w.lose(blow, 9), 0), "9 more: %.0f health, %d Pulse", w.getHealth(), w.unit().charge());
        check(test, near(w.lose(blow, 8), 2) && w.unit().charge() == 20_000, "8 more, 6 of them covered: %.0f health, %d Pulse", w.getHealth(), w.unit().charge());
        test.runAfterDelay(UnitRules.OPEN_TICKS + 5, () -> {
            check(test, near(w.lose(blow, 4), 4), "it rests: %.0f health", w.getHealth());
            w.wears(UnitProtocol.EMERGENCY, UnitRules.CAPACITY);
            check(test, near(w.lose(blow, 2), 2) && w.unit().charge() == UnitRules.CAPACITY, "a second unit rests too: %.0f health", w.getHealth());
            for (int i = 0; i < UnitRules.OPEN_TICKS + UnitRules.REST_TICKS; i++) {
                w.getCooldowns().tick();
            }
            check(test, near(w.lose(blow, 1), 0), "after the rest it opens again: %.0f health", w.getHealth());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 40, batch = "personal9")
    public static void comingBackWakesNoSecondUnit(GameTestHelper test) {
        DamageSource blow = test.getLevel().damageSources().mobAttack(attacker(test));
        Wearer w = wearer(test, "UnitRelog").wears(UnitProtocol.EMERGENCY, UnitRules.CAPACITY);
        w.setHealth(8);
        check(test, near(w.lose(blow, 5), 0), "the first opens, %.0f health", w.getHealth());
        net.minecraft.nbt.CompoundTag file = w.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        Wearer back = wearer(test, "UnitRelog");
        back.load(file);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(back));
        back.wears(UnitProtocol.EMERGENCY, UnitRules.CAPACITY).setHealth(8);
        check(test, near(back.lose(blow, 5), 5) && back.unit().charge() == UnitRules.CAPACITY, "after coming back a second unit rests: %.0f health", back.getHealth());
        test.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 40, batch = "personal9")
    public static void aTotemWaitsForItsTurn(GameTestHelper test) {
        DamageSource blow = test.getLevel().damageSources().mobAttack(attacker(test));
        for (float hit : new float[]{12, 45}) {
            Wearer w = wearer(test, "UnitTotem" + (int) hit).wears(UnitProtocol.EMERGENCY, UnitRules.CAPACITY);
            w.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.TOTEM_OF_UNDYING));
            w.setHealth(10);
            w.lose(blow, hit);
            boolean both = hit > 20;
            check(test, !w.isDeadOrDying() && near(w.getHealth(), both ? 1 : 10) && w.getMainHandItem().isEmpty() == both && w.unit().charge() == (both ? 20_000 : 28_000),
                    "a blow of %.0f at 10 health: %.0f left, the totem is %s, %d Pulse", hit, w.getHealth(), w.getMainHandItem().isEmpty() ? "gone" : "still there", w.unit().charge());
        }
        test.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 700, batch = "personal4")
    public static void onlyTheOwnFieldFillsIt(GameTestHelper test) {
        Rig r = Rig.small(test);
        double[] share = {1}, paid = {0};
        int[] full = {0};
        Wearer[] p = new Wearer[3];
        test.onEachTick(() -> {
            r.fill();
            r.set("temperature", 20.0);
            if (p[0] == null) {
                return;
            }
            for (Wearer w : p) {
                r.core.setPulseFraction(share[0]);
                double before = r.core.fcStored();
                w.getInventory().tick();
                if (w == p[0]) {
                    paid[0] += before - r.core.fcStored();
                } else {
                    r.test.assertTrue(before == r.core.fcStored(), "the field paid for " + w.getGameProfile().getName());
                }
            }
        });
        test.runAtTickTime(UP, () -> {
            r.check(r.online(), "the field is up");
            Vec3 in = Vec3.atCenterOf(r.pos.offset(1, 0, 1));
            p[0] = new Wearer(test, "GridOwner", in).wears(UnitProtocol.GRID, 0);
            p[1] = new Wearer(test, "GridStranger", in).wears(UnitProtocol.GRID, 0);
            p[2] = new Wearer(test, "GridReserve", in).wears(UnitProtocol.RESERVE, 0);
            PassageStore.setOwner(r.be, p[0].getUUID());
            PassageStore.setTrusted(r.be, java.util.Set.of(p[2].getUUID()));
        });
        test.runAtTickTime(UP + 61, () -> {
            int c = p[0].unit().charge();
            full[0] = c;
            r.check((c == 6_000 || c == 7_000) && near(paid[0], c), "about 60 ticks: %d Pulse in the unit, %.0f paid by the field", c, paid[0]);
            r.check(p[1].unit().charge() == 0, "a stranger in the same field: %d", p[1].unit().charge());
            r.check(p[2].unit().charge() == 0, "a friend on Reserve: %d", p[2].unit().charge());
            share[0] = 0.5;
        });
        test.runAtTickTime(UP + 101, () -> {
            r.check(p[0].unit().charge() == full[0], "a field at half its Pulse gives nothing: %d", p[0].unit().charge());
            share[0] = 1;
            p[0].setPos(p[0].position().add(0, 5, 0));
        });
        test.runAtTickTime(UP + 141, () -> {
            r.check(p[0].unit().charge() == full[0], "outside: %d", p[0].unit().charge());
            p[0].setPos(p[0].position().add(0, -5, 0));
            p[0].lose(r.level.damageSources().mobAttack(test.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(7, 2, 7))), 10);
            full[0] -= 3_000;
            r.check(p[0].unit().charge() == full[0], "a blow of 10 takes 3 points: %d", p[0].unit().charge());
        });
        test.runAtTickTime(UP + 141 + 99, () -> r.check(p[0].unit().charge() == full[0], "5 s after a hit: %d", p[0].unit().charge()));
        test.runAtTickTime(UP + 141 + 101 + 200, () -> {
            r.check(p[0].unit().charge() == UnitRules.GRID_CAPACITY && near(paid[0], UnitRules.GRID_CAPACITY + 3_000),
                    "full for a field: %d, %.0f paid in all", p[0].unit().charge(), paid[0]);
            p[0].wears(UnitProtocol.GRID, 0);
            r.power(false);
        });
        test.runAtTickTime(UP + 141 + 101 + 205, () -> p[0].wears(UnitProtocol.GRID, 0));
        test.runAtTickTime(UP + 141 + 101 + 250, () -> {
            r.check(p[0].unit().charge() == 0, "the field is off: %d", p[0].unit().charge());
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 300, batch = "personal4c")
    public static void aShipsFieldFillsItToo(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(10, 3, 10), "bubble", "feather_field");
        Wearer[] p = new Wearer[1];
        double[] paid = {0};
        test.onEachTick(() -> {
            r.fill();
            if (p[0] != null) {
                p[0].setPos(WorldPos.of(r.level, Vec3.atCenterOf(r.pos.offset(0, 1, 1))));
                r.core.setPulseFraction(1);
                double before = r.core.fcStored();
                p[0].getInventory().tick();
                paid[0] += before - r.core.fcStored();
            }
        });
        test.runAtTickTime(UP + 20, () -> {
            r.check(r.online(), "the ship's field is up");
            p[0] = new Wearer(test, "GridSailor", Vec3.atCenterOf(r.pos)).wears(UnitProtocol.GRID, 0);
            PassageStore.setOwner(r.be, p[0].getUUID());
        });
        test.runAtTickTime(UP + 51, () -> {
            r.check(p[0].unit().charge() >= 3_000 && p[0].unit().charge() <= 4_000 && near(paid[0], p[0].unit().charge()), "about 30 ticks aboard at %s: %d Pulse in the unit, %.0f paid",
                    p[0].blockPosition().toShortString(), p[0].unit().charge(), paid[0]);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 1000, batch = "personal4b")
    public static void aUnitDoesNotOverheatTheField(GameTestHelper test) {
        Rig r = Rig.small(test);
        Wearer[] p = new Wearer[1];
        double[] seen = {0, 1, 1};
        boolean[] rich = {false};
        test.onEachTick(() -> {
            r.fill();
            if (p[0] != null) {
                if (rich[0]) {
                    r.core.setPulseFraction(1);
                }
                p[0].getInventory().tick();
                seen[0] = Math.max(seen[0], r.core.temperature());
                seen[1] = Math.min(seen[1], r.core.integrityFraction());
            }
        });
        test.runAtTickTime(UP, () -> {
            p[0] = new Wearer(test, "GridCook", Vec3.atCenterOf(r.pos.offset(1, 0, 1))).wears(UnitProtocol.GRID, 0);
            PassageStore.setOwner(r.be, p[0].getUUID());
            r.core.setPulseFraction(1);
            seen[1] = seen[2] = r.core.integrityFraction();
        });
        test.runAtTickTime(UP + 300, () -> {
            r.check(seen[0] < 190 && seen[1] >= seen[2], "a plain Small field, 15 s: %d Pulse in the unit, %.0f of %.0f left, at most %.0f degrees, integrity from %.2f to %.2f",
                    p[0].unit().charge(), r.core.fcStored(), r.core.fcCapacity(), seen[0], seen[2], r.core.integrityFraction());
            rich[0] = true;
        });
        test.runAtTickTime(UP + 800, () -> {
            r.check(seen[0] < 190 && seen[1] >= seen[2] && r.online(), "Pulse without end, 25 s: %d in the unit, at most %.0f degrees, integrity never under %.2f",
                    p[0].unit().charge(), seen[0], seen[1]);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 300, batch = "personal5")
    public static void cellsAndProtocolsByHand(GameTestHelper test) {
        Wearer w = wearer(test, "UnitHands").wears(UnitProtocol.RESERVE, 0);
        w.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Rig.item("emergency_cell"), 2));
        w.use(InteractionHand.MAIN_HAND);
        int spent = w.getInventory().countItem(Rig.item("spent_emergency_cell"));
        check(test, w.unit().charge() == UnitRules.CAPACITY && w.getMainHandItem().getCount() == 1 && spent == 1,
                "one cell: %d Pulse, %d cell left, %d empty", w.unit().charge(), w.getMainHandItem().getCount(), spent);
        w.use(InteractionHand.MAIN_HAND);
        check(test, w.getMainHandItem().getCount() == 1 && w.getInventory().countItem(Rig.item("spent_emergency_cell")) == 1, "a full unit refuses the next one");
        w.use(InteractionHand.OFF_HAND);
        check(test, w.unit().protocol() == UnitProtocol.RESERVE, "off hand: %s", w.unit().protocol());
        w.lose(test.getLevel().damageSources().mobAttack(attacker(test)), 4);
        ItemStack unit = w.getOffhandItem();
        w.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        w.setItemInHand(InteractionHand.MAIN_HAND, unit);
        w.use(InteractionHand.MAIN_HAND);
        check(test, PersonalFieldUnitItem.state(unit).protocol() == UnitProtocol.RESERVE, "just hit: %s", PersonalFieldUnitItem.state(unit).protocol());
        test.runAfterDelay(UnitRules.PROTOCOL_DELAY + 1, () -> {
            StringBuilder seen = new StringBuilder();
            for (int i = 0; i < 3; i++) {
                w.use(InteractionHand.MAIN_HAND);
                seen.append(PersonalFieldUnitItem.state(unit).protocol()).append(' ');
            }
            check(test, seen.toString().equals("GRID EMERGENCY RESERVE "), "three clicks: %s", seen);
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 300, batch = "personal7")
    public static void twoPlayersAndAnotherDimension(GameTestHelper test) {
        Rig r = Rig.small(test);
        Wearer[] p = new Wearer[3];
        double[] paid = {0};
        test.onEachTick(() -> {
            r.fill();
            if (p[0] == null) {
                return;
            }
            r.core.setPulseFraction(1);
            r.set("temperature", 20.0);
            double before = r.core.fcStored();
            for (Wearer w : p) {
                w.getInventory().tick();
            }
            paid[0] += before - r.core.fcStored();
        });
        test.runAtTickTime(UP, () -> {
            Vec3 in = Vec3.atCenterOf(r.pos.offset(1, 0, 1));
            p[0] = new Wearer(test, "PairOwner", in).wears(UnitProtocol.GRID, 0);
            p[1] = new Wearer(test, "PairFriend", in).wears(UnitProtocol.GRID, 0);
            p[2] = new Wearer(test, "PairTraveller", in).wears(UnitProtocol.GRID, 0);
            p[2].setServerLevel(r.level.getServer().getLevel(net.minecraft.world.level.Level.END));
            PassageStore.setOwner(r.be, p[0].getUUID());
            PassageStore.setTrusted(r.be, java.util.Set.of(p[1].getUUID(), p[2].getUUID()));
        });
        test.runAtTickTime(UP + 31, () -> {
            int a = p[0].unit().charge(), b = p[1].unit().charge(), far = p[2].unit().charge();
            r.check(a >= 3_000 && a <= 4_000 && b >= 3_000 && b <= 4_000 && far == 0 && near(paid[0], a + b), "about 30 ticks: owner %d, friend %d, the same place in the End %d; the field paid %.0f", a, b, far, paid[0]);
            DamageSource blow = r.level.damageSources().playerAttack(p[1]);
            p[0].wears(UnitProtocol.EMERGENCY, UnitRules.CAPACITY).setHealth(10);
            p[1].wears(UnitProtocol.EMERGENCY, UnitRules.CAPACITY).setHealth(10);
            r.check(near(p[0].lose(blow, 6), 0), "a player's blow of 6 at 10 health opens Emergency: %.0f left", p[0].getHealth());
            r.check(near(p[1].lose(r.level.damageSources().playerAttack(p[0]), 6), 0), "and the other one's unit does not rest with it: %.0f left", p[1].getHealth());
            test.succeed();
        });
    }

    @GameTest(template = "room", timeoutTicks = 40, batch = "personal8")
    public static void deathAndTheOffSwitch(GameTestHelper test) {
        DamageSource blow = test.getLevel().damageSources().mobAttack(attacker(test));
        Wearer w = wearer(test, "UnitDeath").wears(UnitProtocol.EMERGENCY, UnitRules.CAPACITY);
        w.setHealth(20);
        w.lose(blow, 45);
        check(test, w.isDeadOrDying() && w.unit().charge() == 20_000, "a blow of 45: dead %s, %d Pulse left", w.isDeadOrDying(), w.unit().charge());
        w.getInventory().dropAll();
        int lying = 0;
        for (var e : test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, w.getBoundingBox().inflate(4))) {
            lying += e.getItem().is(Rig.item("personal_field_unit")) ? PersonalFieldUnitItem.state(e.getItem()).charge() : 0;
        }
        check(test, lying == 20_000 && w.getOffhandItem().isEmpty(), "on the ground: a unit with %d Pulse", lying);
        Wearer off = wearer(test, "UnitOff").wears(UnitProtocol.RESERVE, 10_000);
        off.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Rig.item("emergency_cell")));
        PersonalConfig.ENABLED.set(false);
        float lost;
        try {
            lost = off.lose(blow, 10);
            off.use(InteractionHand.MAIN_HAND);
        } finally {
            PersonalConfig.ENABLED.set(true);
        }
        check(test, near(lost, 10) && off.unit().charge() == 10_000 && off.getMainHandItem().getCount() == 1,
                "switched off: %.0f of 10 lost, %d Pulse kept, the cell stays in the hand", lost, off.unit().charge());
        test.succeed();
    }

    @GameTest(template = "room", timeoutTicks = 40, batch = "personal6")
    public static void itIsSavedAndSent(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        ItemStack unit = new ItemStack(Rig.item("personal_field_unit"));
        PersonalFieldUnitItem.set(unit, new UnitState(12_345, UnitProtocol.EMERGENCY, 7, 60, 1_260, 3.5));
        ItemStack loaded = ItemStack.parse(level.registryAccess(), unit.save(level.registryAccess())).orElse(ItemStack.EMPTY);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        ItemStack.STREAM_CODEC.encode(buf, unit);
        ItemStack sent = ItemStack.STREAM_CODEC.decode(buf);
        check(test, ItemStack.matches(unit, loaded) && ItemStack.matches(unit, sent), "saved %s, sent %s", PersonalFieldUnitItem.state(loaded), PersonalFieldUnitItem.state(sent));
        java.util.List<net.minecraft.network.chat.Component> tip = new java.util.ArrayList<>();
        unit.getItem().appendHoverText(unit, net.minecraft.world.item.Item.TooltipContext.of(level), tip, net.minecraft.world.item.TooltipFlag.NORMAL);
        check(test, tip.size() == 3, "tooltip on a dedicated server: %d lines, %s", tip.size(), tip.getFirst().getString());
        test.succeed();
    }
}
