package com.en001.bwprobe;

import com.en001.bulwark.content.module.FrequencyModulatorBlockEntity;
import com.en001.bulwark.core.Affiliation;
import com.en001.bulwark.core.FieldAccessService;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Set;
import java.util.UUID;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class AllyRules {
    private static final int UP = 130, FLIGHT = 25;

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void onlyTheDefenderMakesAllies(GameTestHelper test) {
        Rig victim = Rig.at(test, new BlockPos(26, 2, 12)), other = Rig.at(test, new BlockPos(12, 2, 12));
        for (Rig r : new Rig[]{victim, other}) {
            FrequencyModulatorBlockEntity f = (FrequencyModulatorBlockEntity) r.put(r.pos.south(), "frequency_modulator");
            f.setSlot(true, new ItemStack(Items.IRON_INGOT));
            f.setSlot(false, new ItemStack(Items.REDSTONE));
        }
        test.onEachTick(() -> {
            for (Rig r : new Rig[]{victim, other}) {
                r.fill();
                r.core.setPulseFraction(1);
            }
        });
        UUID v = UUID.nameUUIDFromBytes("victim".getBytes()), a = victim.player("AllyAttacker", GameType.SURVIVAL, Vec3.atCenterOf(other.pos.above(2))).getUUID();
        int t = UP;
        shot(victim, other, t, "the attacker trusts the victim", v, a, Set.of(), Set.of(v), "attacker", false);
        shot(victim, other, t += FLIGHT, "the same from a dispenser", v, a, Set.of(), Set.of(v), null, false);
        shot(victim, other, t += FLIGHT, "the victim trusts the attacker", v, a, Set.of(a), Set.of(), "attacker", true);
        shot(victim, other, t += FLIGHT, "a dispenser in the victim's other field", v, v, Set.of(), Set.of(), null, true);
        shot(victim, other, t += FLIGHT, "a stranger in the victim's other field", v, v, Set.of(), Set.of(), "attacker", false);
        shot(victim, other, t += FLIGHT, "a skeleton in the victim's other field", v, v, Set.of(), Set.of(), "skeleton", false);
        test.runAtTickTime(t + FLIGHT, test::succeed);
    }

    private static void shot(Rig victim, Rig other, int at, String name, UUID victimOwner, UUID otherOwner, Set<UUID> victimTrusts,
                             Set<UUID> otherTrusts, String shooter, boolean passes) {
        double[] before = new double[2];
        Arrow[] arrow = new Arrow[1];
        victim.test.runAtTickTime(at, () -> {
            PassageStore.setOwner(victim.be, victimOwner);
            PassageStore.setOwner(other.be, otherOwner);
            PassageStore.setTrusted(victim.be, victimTrusts);
            PassageStore.setTrusted(other.be, otherTrusts);
            victim.core.setIntegrityFraction(1);
            victim.check(victim.online() && other.online() && victim.core.frequencyKey().equals(other.core.frequencyKey())
                    && !victim.core.frequencyKey().isEmpty() && FieldAccessService.trusted(victim.be).equals(victimTrusts), "%s: both fields up", name);
            before[0] = victim.core.friendlyPasses();
            before[1] = victim.number("hits");
            Vec3 from = Vec3.atCenterOf(other.pos.above(1));
            arrow[0] = new Arrow(victim.level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
            LivingEntity by = "attacker".equals(shooter) ? victim.player("AllyAttacker", GameType.SURVIVAL, from)
                    : "skeleton".equals(shooter) ? EntityType.SKELETON.create(victim.level) : null;
            if (by != null) {
                by.setPos(from);
                arrow[0].setOwner(by);
            }
            arrow[0].setNoGravity(true);
            arrow[0].setDeltaMovement(new Vec3(2, 0, 0));
            victim.level.addFreshEntity(arrow[0]);
            boolean allied = Affiliation.alliedOrigin(victim.level, victim.be, victim.core, arrow[0]);
            victim.check(allied == passes, "%s: allied origin %s", name, allied);
        });
        if (shooter == null) {
            return;
        }
        victim.test.runAtTickTime(at + FLIGHT - 3, () -> {
            arrow[0].discard();
            double passed = victim.core.friendlyPasses() - before[0], hit = victim.number("hits") - before[1];
            boolean stays = victimOwner.equals(otherOwner);
            victim.check(passes ? passed == 1 && hit == 0 : passed == 0 && (stays || hit == 1), "%s: %s (passed %.0f, hit %.0f)", name,
                    passes ? "goes through" : "is stopped", passed, hit);
        });
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aDispenserAtHome(GameTestHelper test) {
        home(test, Rig.at(test, new BlockPos(20, 2, 20)));
    }

    @GameTest(template = "hall", timeoutTicks = 260)
    public static void aShipOfTheFleetIsKnown(GameTestHelper test) {
        Rig home = Rig.at(test, new BlockPos(30, 2, 12)), ship = Rig.ship(test, new BlockPos(12, 8, 12), "bubble", "elastic_shell", "frequency_modulator");
        ship.hold(new Vec3(-2.6, 5.2, 1.4), 130, -25);
        FrequencyModulatorBlockEntity[] both = {(FrequencyModulatorBlockEntity) home.put(home.pos.south(), "frequency_modulator"),
                (FrequencyModulatorBlockEntity) ship.level.getBlockEntity(ship.pos.east())};
        for (FrequencyModulatorBlockEntity f : both) {
            f.setSlot(true, new ItemStack(Items.IRON_INGOT));
            f.setSlot(false, new ItemStack(Items.REDSTONE));
        }
        test.onEachTick(() -> {
            home.fill();
            ship.fill();
        });
        test.runAtTickTime(UP, () -> {
            UUID owner = UUID.nameUUIDFromBytes("fleet".getBytes());
            PassageStore.setOwner(home.be, owner);
            PassageStore.setOwner(ship.be, owner);
            home.check(home.online() && ship.online() && !home.core.frequencyKey().isEmpty() && home.core.frequencyKey().equals(ship.core.frequencyKey()), "both fields up");
            for (boolean inside : new boolean[]{true, false}) {
                Vec3 from = com.en001.bulwark.util.WorldPos.of(home.level, Vec3.atCenterOf(ship.pos.above(inside ? 1 : 9)));
                Arrow arrow = new Arrow(home.level, from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
                home.level.addFreshEntity(arrow);
                boolean allied = Affiliation.alliedOrigin(home.level, home.be, home.core, arrow);
                home.check(allied == inside, "a shot from %s the ship's field: allied origin %s", inside ? "inside" : "above", allied);
                arrow.discard();
            }
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aDispenserAtHomeOnAShip(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(20, 12, 20), "bubble", "elastic_shell");
        r.hold(new Vec3(3.3, 4.7, -2.1), 40, 20);
        home(test, r);
    }

    private static void home(GameTestHelper test, Rig r) {
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
            r.core.setIntegrityFraction(1);
        });
        test.runAtTickTime(UP, () -> {
            r.check(r.online(), "the field is up");
            PassageStore.setOwner(r.be, r.player("HomeOwner", GameType.SURVIVAL, Vec3.atCenterOf(r.pos)).getUUID());
            PassageStore.setTrusted(r.be, Set.of(r.player("HomeAlly", GameType.SURVIVAL, Vec3.atCenterOf(r.pos)).getUUID()));
            BlockPos at = r.pos.offset(1, 1, 0);
            r.level.setBlockAndUpdate(at, Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, Direction.EAST));
            ((net.minecraft.world.level.block.entity.DispenserBlockEntity) r.level.getBlockEntity(at)).setItem(0, new ItemStack(Items.ARROW, 1));
            r.level.setBlockAndUpdate(at.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        });
        Arrow[] shot = new Arrow[1];
        test.onEachTick(() -> {
            if (shot[0] == null && test.getTick() > UP) {
                Vec3 at = world(r, new Vec3(1, 1, 0));
                r.level.getEntitiesOfClass(Arrow.class, new AABB(at, at).inflate(2.5)).stream().filter(a -> a.getOwner() == null).findFirst()
                        .ifPresent(a -> shot[0] = a);
            }
        });
        flies(r, UP + 25, "a dispenser's arrow", true, false, shot);
        Vec3 inside = new Vec3(-1, 1, 0), out = new Vec3(-1.5, 0.1, 0), outside = new Vec3(-8, 1, 0);
        int t = UP + 30;
        shoot(r, t, "the owner's arrow", inside, out, "HomeOwner", true);
        shoot(r, t += 25, "a trusted player's arrow", inside, out, "HomeAlly", true);
        shoot(r, t += 25, "a stranger's arrow from inside", inside, out, "HomeStranger", false);
        shoot(r, t += 25, "an arrow born in the air", inside, out, null, false);
        shoot(r, t += 25, "a stranger's arrow from outside", outside, out.scale(-1), "HomeStranger", false);
        test.runAtTickTime(t + 25, test::succeed);
    }

    private static Vec3 world(Rig r, Vec3 fromCore) {
        return com.en001.bulwark.util.WorldPos.of(r.level, Vec3.atCenterOf(r.pos).add(fromCore));
    }

    private static void shoot(Rig r, int t, String name, Vec3 from, Vec3 direction, String shooter, boolean through) {
        Arrow[] own = new Arrow[1];
        r.test.runAtTickTime(t, () -> {
            Vec3 at = world(r, from);
            own[0] = new Arrow(r.level, at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
            if (shooter != null) {
                own[0].setOwner(r.player(shooter, GameType.SURVIVAL, at));
            }
            own[0].setNoGravity(true);
            own[0].setDeltaMovement(world(r, from.add(direction)).subtract(at));
            r.level.addFreshEntity(own[0]);
        });
        flies(r, t + 20, name, through, from.length() > 4, own);
    }

    private static void flies(Rig r, int at, String name, boolean through, boolean inward, Arrow[] arrow) {
        double[] hits = new double[1];
        r.test.runAtTickTime(at - 21, () -> hits[0] = r.number("hits"));
        r.test.runAtTickTime(at, () -> {
            r.check(com.en001.bulwark.field.Fields.at(r.level, r.pos) != null && arrow[0] != null, "%s: the field is up, the shot was made", name);
            double away = com.en001.bulwark.util.WorldPos.of(r.level, arrow[0].position()).distanceTo(world(r, Vec3.ZERO)), hit = r.number("hits") - hits[0];
            var last = r.core.log().isEmpty() ? null : r.core.log().get(0);
            String where = (arrow[0].isRemoved() ? "removed" : "there") + " %.1f blocks away, %.0f hits, last in the log: %s".formatted(away, hit,
                    last == null ? "-" : last.type() + (last.leaked() ? " through" : " stopped"));
            arrow[0].discard();
            r.check(through ? away > 8 && hit == 0 : hit >= 1 && (inward ? away > 2 : away < 8), "%s: %s", name, where);
        });
    }
}
