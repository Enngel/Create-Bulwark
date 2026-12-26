package com.en001.bwprobe;

import com.en001.bulwark.content.shape.ShapeCardItem;
import com.en001.bulwark.content.shape.ShapeLensBlockEntity;
import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.Fields;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@GameTestHolder("bwprobe")
@PrefixGameTestTemplate(false)
public final class ShotRules {
    private static final int UP = 130, VOLLEY = 60, LIFE = 14;

    private record Shot(Arrow arrow, boolean inside, long born, StringBuilder way) {
        Shot(Arrow arrow, boolean inside, long born) {
            this(arrow, inside, born, new StringBuilder());
        }
    }

    private ShotRules() {
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void noneSlipsThrough(GameTestHelper test) {
        Rig r = Rig.at(test, new BlockPos(20, 9, 20));
        ((ShapeLensBlockEntity) r.put(r.pos.west(), "shape_lens")).swapCard(ShapeCardItem.of("create_bulwark:bubble"));
        volley(test, r);
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void noneSlipsThroughOnAShip(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(20, 12, 20), "bubble", "elastic_shell");
        r.hold(new Vec3(3.3, 4.7, -2.1), 40, 20);
        volley(test, r);
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void noneSlipsThroughAMovingShip(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(20, 12, 20), "bubble", "elastic_shell");
        r.flyNearby(new Vec3(60, 0, 40), 40, 20, new Vec3(1.6, 0.3, 1.2), 0.9, 6);
        volley(test, r);
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void aFastShipMeetsShots(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(20, 12, 20), "bubble", "elastic_shell");
        r.flyNearby(new Vec3(56, 0, 88), 0, 0, new Vec3(8, 0, 0), 0, 6);
        var owner = r.player("FastOwner", GameType.SURVIVAL, new Vec3(200, 0, 88));
        var stranger = r.player("FastStranger", GameType.SURVIVAL, new Vec3(200, 0, 88));
        com.en001.bulwark.core.PassageStore.setOwner(r.be, owner.getUUID());
        Kind[] kinds = {
                new Kind("a stranger's, slower, ahead", false, new Vec3(8, 0, 0), new Vec3(0.15, 0, 0), 1),
                new Kind("a stranger's, dropping past the bow", false, new Vec3(8, -1, 0), new Vec3(0, -0.12, 0), 1),
                new Kind("a stranger's, from behind", false, new Vec3(-8, 0, 0), new Vec3(1.6, 0, 0), 1),
                new Kind("the owner's, forwards", true, new Vec3(0, 2.2, 0), new Vec3(1.6, 0, 0), 12),
                new Kind("the owner's, outrun", true, new Vec3(0, 2.2, 0), new Vec3(0.15, 0, 0), 38)};
        java.util.Map<Shot, Kind> shots = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> inside = new java.util.TreeMap<>();
        Random rnd = new Random(9);
        Vec3[] start = new Vec3[1];
        double[] hits = new double[1];
        int[] made = new int[1];
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
            r.core.setIntegrityFraction(1);
            long t = test.getTick();
            if (t < UP || t >= UP + VOLLEY + 40) {
                return;
            }
            FieldShell shell = Fields.at(r.level, r.pos);
            Vec3 core = WorldPos.of(r.level, Vec3.atCenterOf(r.pos));
            if (start[0] == null) {
                start[0] = core;
                hits[0] = r.number("hits");
            }
            shots.keySet().removeIf(s -> {
                Kind k = shots.get(s);
                if (!s.arrow.isRemoved() && t - s.born >= k.after && shell.clipInstant(core, WorldPos.of(r.level, s.arrow.position())).isEmpty()) {
                    inside.merge(k.name, 1, Integer::sum);
                    s.arrow.discard();
                }
                return s.arrow.isRemoved();
            });
            for (Kind k : t < UP + VOLLEY && t % 3 == 0 ? kinds : new Kind[0]) {
                Vec3 at = core.add(k.from).add(0, k.owners ? 0 : rnd.nextDouble() * 3 - 1.5, rnd.nextDouble() * (k.owners ? 1 : 5) - (k.owners ? 0.5 : 2.5));
                Arrow a = new Arrow(r.level, at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
                a.setOwner(k.owners ? owner : stranger);
                a.setNoGravity(true);
                a.setDeltaMovement(k.move);
                r.level.addFreshEntity(a);
                shots.put(new Shot(a, false, t), k);
                made[0]++;
            }
        });
        test.runAtTickTime(UP + VOLLEY + 40, () -> {
            double flown = WorldPos.of(r.level, Vec3.atCenterOf(r.pos)).distanceTo(start[0]), each = (r.number("hits") - hits[0]) / (made[0] * 0.6);
            shots.keySet().forEach(s -> s.arrow.discard());
            r.check(inside.isEmpty() && flown > 30 && each < 2.5, "the ship flew %.1f blocks, %d shots of %d kinds, a stranger's hit %.1f times each, on the wrong side: %s",
                    flown, made[0], kinds.length, each, inside);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void noneSlipsBetweenTwoFields(GameTestHelper test) {
        Rig a = bubble(Rig.at(test, new BlockPos(17, 9, 20))), b = bubble(Rig.at(test, new BlockPos(22, 9, 20)));
        between(test, UP, a, b);
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void noneSlipsBetweenAShipAndAField(GameTestHelper test) {
        Rig ship = Rig.ship(test, new BlockPos(20, 12, 20), "bubble", "elastic_shell");
        ship.flyNearby(new Vec3(168, 0, 37), 40, 20, new Vec3(1.5, 0, 0), 0.9, 6);
        Rig ground = bubble(Rig.at(test, new BlockPos(190, 0, 40).subtract(test.absolutePos(BlockPos.ZERO))));
        between(test, UP + 60, ship, ground);
        test.runAtTickTime(UP + 60 + VOLLEY + LIFE, () -> BlockPos.betweenClosed(ground.pos.offset(-1, -1, 0), ground.pos)
                .forEach(p -> ground.level.removeBlock(p, false)));
    }

    @GameTest(template = "hall", timeoutTicks = 400)
    public static void aCaughtShotComesToRest(GameTestHelper test) {
        Rig a = bubble(Rig.at(test, new BlockPos(17, 9, 20))), b = bubble(Rig.at(test, new BlockPos(22, 9, 20)));
        Random rnd = new Random(3);
        List<Arrow> shots = new ArrayList<>();
        double[] hits = new double[2];
        test.onEachTick(() -> {
            keep(a);
            keep(b);
        });
        test.runAtTickTime(UP, () -> {
            hits[0] = a.number("hits") + b.number("hits");
            for (int i = 0; i < 40; i++) {
                shots.add(shoot(a, Vec3.atCenterOf(a.pos).lerp(Vec3.atCenterOf(b.pos), 0.5), way(rnd).scale(0.4 + 2.6 * rnd.nextDouble())));
            }
        });
        test.runAtTickTime(UP + 100, () -> hits[1] = a.number("hits") + b.number("hits"));
        test.runAtTickTime(UP + 200, () -> {
            double all = hits[1] - hits[0], late = a.number("hits") + b.number("hits") - hits[1];
            long left = shots.stream().filter(s -> !s.isRemoved()).count();
            shots.forEach(Arrow::discard);
            a.check(all >= 40 && all < 40 * 12 && late < 40, "40 shots between two fields: %.0f hits in 5 s, %.0f more in the next 5 s, %d shots are still there", all, late, left);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void aStoppedShotRollsOffForFree(GameTestHelper test) {
        Rig r = bubble(Rig.at(test, new BlockPos(20, 9, 20)));
        Random rnd = new Random(4);
        List<Arrow> shots = new ArrayList<>();
        double[] hits = new double[2];
        test.onEachTick(() -> keep(r));
        test.runAtTickTime(UP, () -> {
            hits[0] = r.number("hits");
            for (int i = 0; i < 20; i++) {
                Arrow a = shoot(r, Vec3.atCenterOf(r.pos).add(rnd.nextDouble() - 0.5, 9, rnd.nextDouble() - 0.5), new Vec3(0, -0.5 - 2 * rnd.nextDouble(), 0));
                a.setNoGravity(false);
                shots.add(a);
            }
        });
        test.runAtTickTime(UP + 100, () -> hits[1] = r.number("hits"));
        test.runAtTickTime(UP + 300, () -> {
            double first = hits[1] - hits[0], late = r.number("hits") - hits[1];
            long above = shots.stream().filter(s -> !s.isRemoved() && s.getY() > r.pos.getY()).count();
            shots.forEach(Arrow::discard);
            r.check(first >= 20 && first <= 20 * 8 && late == 0 && above == 0, "20 shots from above: %.0f hits in 5 s, %.0f more in the next 10 s, %d of them lie on the field", first, late, above);
            test.succeed();
        });
    }

    @GameTest(template = "hall", timeoutTicks = 500)
    public static void stuckArrowsAreNoShots(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(20, 12, 20), "bubble", "elastic_shell");
        int rest = UP + 60, over = rest + 160;
        double ground = -60;
        r.flyNearby(new Vec3(40, ground + 3.5, 160), 0, 0, new Vec3(8, 0, 0), 0, rest);
        Random rnd = new Random(6);
        java.util.Map<Arrow, Vec3> lying = new java.util.LinkedHashMap<>();
        List<Arrow> deck = new ArrayList<>();
        double[] hits = new double[3], pool = new double[2];
        String[] places = new String[2];
        java.util.function.Supplier<String> where = () -> {
            Vec3 core = WorldPos.of(r.level, Vec3.atCenterOf(r.pos));
            long there = deck.stream().filter(a -> !a.isRemoved() && WorldPos.of(r.level, a.position()).distanceTo(core) < 4).count();
            long moved = lying.entrySet().stream().filter(e -> !e.getKey().isRemoved() && e.getKey().position().distanceTo(e.getValue()) > 0.5).count();
            return there + " in the deck, " + moved + " moved, " + lying.keySet().stream().filter(Arrow::isRemoved).count() + " gone";
        };
        test.onEachTick(r::fill);
        test.runAtTickTime(20, () -> {
            for (int i = 0; i < 60; i++) {
                double x = i < 20 ? 34 + 12 * rnd.nextDouble() : 54 + 30 * rnd.nextDouble();
                lying.put(shoot(r, new Vec3(x, ground + 1.5, 154 + 12 * rnd.nextDouble()), new Vec3(0, -1.5, 0)), Vec3.ZERO);
            }
        });
        test.runAtTickTime(UP, () -> {
            r.core.setIntegrityFraction(1);
            lying.replaceAll((a, at) -> a.position());
            hits[0] = r.number("hits");
            for (int i = 0; i < 12; i++) {
                deck.add(shoot(r, WorldPos.of(r.level, Vec3.atCenterOf(r.pos).add(i % 2 == 0 ? 2 : -2, 1.5, rnd.nextDouble() * 2 - 1)), new Vec3(0, -1.2, 0)));
            }
        });
        test.runAtTickTime(rest - 1, () -> {
            hits[1] = r.number("hits");
            pool[0] = r.core.integrity();
            places[0] = where.get();
        });
        test.runAtTickTime(over, () -> {
            hits[2] = r.number("hits");
            pool[1] = r.core.integrity();
            places[1] = where.get();
            double x = WorldPos.of(r.level, Vec3.atCenterOf(r.pos)).x;
            lying.keySet().forEach(Arrow::discard);
            deck.forEach(Arrow::discard);
            r.check(x > 95 && hits[2] == hits[0] && pool[1] >= pool[0] && places[1].equals("12 in the deck, 0 moved, 0 gone"),
                    "60 arrows in the ground, 12 in the deck. At rest: %.0f hits, %s. Flown to x %.0f: %.0f hits, integrity %.0f to %.0f, %s",
                    hits[1] - hits[0], places[0], x, hits[2] - hits[1], pool[0], pool[1], places[1]);
            test.succeed();
        });
    }

    private static Rig bubble(Rig r) {
        ((ShapeLensBlockEntity) r.put(r.pos.west(), "shape_lens")).swapCard(ShapeCardItem.of("create_bulwark:bubble"));
        return r;
    }

    private static void keep(Rig r) {
        r.fill();
        r.core.setPulseFraction(1);
        r.core.setIntegrityFraction(1);
    }

    private static Vec3 way(Random rnd) {
        return new Vec3(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian()).normalize();
    }

    private static Arrow shoot(Rig r, Vec3 at, Vec3 move) {
        Arrow a = new Arrow(r.level, at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
        a.setNoGravity(true);
        a.setDeltaMovement(move);
        r.level.addFreshEntity(a);
        return a;
    }

    private static void between(GameTestHelper test, int up, Rig... rigs) {
        Random rnd = new Random(7);
        java.util.Map<Arrow, boolean[]> shots = new java.util.LinkedHashMap<>();
        java.util.Map<Arrow, String> last = new java.util.HashMap<>();
        java.util.Map<Arrow, Vec3> lay = new java.util.HashMap<>();
        List<String> slipped = new ArrayList<>();
        int[] made = new int[2];
        double[] hits = new double[1];
        test.onEachTick(() -> {
            keep(rigs[0]);
            keep(rigs[1]);
            long t = test.getTick();
            if (t < up || t >= up + VOLLEY + LIFE) {
                return;
            }
            FieldShell[] shells = new FieldShell[2];
            Vec3[] cores = new Vec3[2];
            for (int i = 0; i < 2; i++) {
                shells[i] = Fields.at(rigs[i].level, rigs[i].pos);
                cores[i] = WorldPos.of(rigs[i].level, Vec3.atCenterOf(rigs[i].pos));
                if (shells[i] == null) {
                    rigs[i].check(false, "field %d at %s is up at %d: %s", i, rigs[i].pos, t, rigs[i].core.state());
                    return;
                }
            }
            hits[0] = t == up ? rigs[0].number("hits") + rigs[1].number("hits") : hits[0];
            shots.entrySet().removeIf(e -> {
                Arrow a = e.getKey();
                Vec3 at = WorldPos.of(rigs[0].level, a.position());
                if (a.position().equals(lay.put(a, a.position()))) {
                    a.discard();
                    return true;
                }
                String way = "%s from the one, %s from the other, speed %s".formatted(at.subtract(cores[0]), at.subtract(cores[1]), a.getDeltaMovement());
                for (int i = 0; i < 2 && !a.isRemoved(); i++) {
                    if (shells[i].clipInstant(cores[i], at).isEmpty() != e.getValue()[i]) {
                        slipped.add("%s field %d after %d ticks, the fields %.1f apart: before %s, now %s".formatted(e.getValue()[i] ? "out of" : "into", i, a.tickCount,
                                cores[0].distanceTo(cores[1]), last.get(a), way));
                        a.discard();
                    }
                }
                last.put(a, way);
                if (a.tickCount > LIFE) {
                    a.discard();
                }
                return a.isRemoved();
            });
            Vec3 middle = cores[0].lerp(cores[1], 0.5);
            for (int i = 0; t < up + VOLLEY && i < 8; i++) {
                Vec3 way = way(rnd), from = i % 4 == 0 ? middle.add(way.scale(0.5)) : i % 4 == 3 ? middle.add(way.scale(11)) : cores[i % 4 - 1].add(way.scale(2));
                shots.put(shoot(rigs[0], from, way.scale((i % 4 == 3 ? -1 : 1) * (0.4 + 2.6 * rnd.nextDouble()))),
                        new boolean[]{shells[0].clipInstant(cores[0], from).isEmpty(), shells[1].clipInstant(cores[1], from).isEmpty()});
                made[0]++;
                made[1] += shells[0].clipInstant(cores[0], from).isEmpty() && shells[1].clipInstant(cores[1], from).isEmpty() ? 1 : 0;
            }
        });
        test.runAtTickTime(up + VOLLEY + LIFE, () -> {
            double each = (rigs[0].number("hits") + rigs[1].number("hits") - hits[0]) / made[0];
            rigs[0].check(slipped.isEmpty() && made[1] > 20 && each < 4, "%d shots, %d of them where both fields are, %.1f hits each, %d slipped through: %s",
                    made[0], made[1], each, slipped.size(), slipped.stream().limit(5).toList());
            test.succeed();
        });
    }

    private record Kind(String name, boolean owners, Vec3 from, Vec3 move, int after) {
    }

    @GameTest(template = "hall", timeoutTicks = 300)
    public static void aFastShipIsSafeFromBlastsAstern(GameTestHelper test) {
        Rig r = Rig.ship(test, new BlockPos(20, 12, 20), "bubble", "elastic_shell");
        r.flyNearby(new Vec3(40, 0, 136), 0, 0, new Vec3(18, 0, 0), 0, UP - 25);
        int[] blocks = new int[2];
        double[] hits = new double[1];
        Vec3[] start = new Vec3[1];
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
            r.core.setIntegrityFraction(1);
        });
        java.util.function.IntSupplier standing = () -> {
            int n = 0;
            for (BlockPos p : BlockPos.betweenClosed(r.pos.offset(-2, -1, -1), r.pos.offset(2, 0, 1))) {
                n += r.level.getBlockState(p).isAir() ? 0 : 1;
            }
            return n;
        };
        test.runAtTickTime(UP, () -> {
            blocks[0] = standing.getAsInt();
            hits[0] = r.number("hits");
            start[0] = WorldPos.of(r.level, Vec3.atCenterOf(r.pos));
        });
        for (int k = 0; k < 8; k++) {
            boolean bow = k % 2 == 1;
            test.runAtTickTime(UP + 5 + 6 * k, () -> {
                Vec3 core = WorldPos.of(r.level, Vec3.atCenterOf(r.pos)), way = new Vec3(bow ? 1 : -1, 0, 0);
                Vec3 at = Fields.at(r.level, r.pos).clipInstant(core, core.add(way.scale(30))).orElseThrow().world().add(way.scale(0.4));
                r.level.explode(null, at.x, at.y, at.z, 5, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
                r.say("a blast %s: %d blocks stand".formatted(bow ? "before the bow" : "behind the stern", standing.getAsInt()));
            });
        }
        test.runAtTickTime(UP + 60, () -> {
            double flown = WorldPos.of(r.level, Vec3.atCenterOf(r.pos)).distanceTo(start[0]);
            r.check(standing.getAsInt() == blocks[0] && r.number("hits") - hits[0] >= 8 && flown > 40, "the ship flew %.1f blocks through 8 blasts: %d of %d blocks stand, %.0f hits",
                    flown, standing.getAsInt(), blocks[0], r.number("hits") - hits[0]);
            test.succeed();
        });
    }

    private static void volley(GameTestHelper test, Rig r) {
        Random rnd = new Random(5);
        List<Shot> shots = new ArrayList<>();
        List<String> slipped = new ArrayList<>();
        int[] made = new int[1];
        Vec3[] from = new Vec3[1], to = new Vec3[1];
        test.onEachTick(() -> {
            r.fill();
            r.core.setPulseFraction(1);
            r.core.setIntegrityFraction(1);
            long t = test.getTick();
            if (t < UP || t >= UP + VOLLEY + LIFE + 5) {
                return;
            }
            FieldShell shell = Fields.at(r.level, r.pos);
            if (shell == null) {
                r.check(false, "the field is up at %d", t);
                return;
            }
            Vec3 core = WorldPos.of(r.level, Vec3.atCenterOf(r.pos));
            if (t % 20 == 0) {
                var near = Fields.in(r.level).stream().filter(f -> !f.generator().equals(r.pos) && f.bounds().inflate(12).contains(core))
                        .map(f -> f.generator().toShortString() + " with " + f.bounds()).toList();
                r.check(near.isEmpty(), "no other field in this room at %d: %s; the room begins at %s", t, near, test.absolutePos(BlockPos.ZERO).toShortString());
            }
            from[0] = from[0] == null ? core : from[0];
            Vec3 step = to[0] == null ? Vec3.ZERO : core.subtract(to[0]);
            to[0] = core;
            shots.removeIf(s -> {
                Vec3 at = WorldPos.of(r.level, s.arrow.position());
                s.way.append(" t%d ship %s shot %s%s v %s hits %.0f;".formatted(t, step, at.subtract(core), at.distanceTo(s.arrow.position()) > 1 ? " IN THE HULL" : "", s.arrow.getDeltaMovement(), r.number("hits")));
                if (!s.arrow.isRemoved() && shell.clipInstant(core, at).isEmpty() != s.inside) {
                    slipped.add("%s after %d ticks, %.2f from the core".formatted(s.inside ? "outward" : "inward", t - s.born, at.distanceTo(core)) + s.way + Fields.in(r.level).stream()
                            .filter(f -> !f.generator().equals(r.pos) && f.bounds().inflate(1).contains(at)).map(f -> " beside the field " + f.generator().toShortString()).toList());
                    s.arrow.discard();
                }
                if (t - s.born > LIFE) {
                    s.arrow.discard();
                }
                return s.arrow.isRemoved();
            });
            for (int i = 0; t < UP + VOLLEY && i < 8; i++) {
                boolean inside = i % 2 == 0;
                Vec3 way = new Vec3(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian()).normalize();
                Vec3 at = core.add(way.scale(inside ? 2.0 : 9));
                Arrow a = new Arrow(r.level, at.x, at.y, at.z, new ItemStack(Items.ARROW), null);
                a.setNoGravity(true);
                a.setDeltaMovement(way.scale((inside ? 1 : -1) * (0.4 + 2.6 * rnd.nextDouble())));
                r.level.addFreshEntity(a);
                shots.add(new Shot(a, inside, t));
                made[0]++;
            }
        });
        test.runAtTickTime(UP + VOLLEY + LIFE + 5, () -> {
            r.check(slipped.isEmpty(), "%d shots, %.0f hits, the field moved %.1f blocks, %d slipped through: %s", made[0], r.number("hits"), from[0].distanceTo(to[0]),
                    slipped.size(), slipped.stream().limit(5).toList());
            test.succeed();
        });
    }
}
