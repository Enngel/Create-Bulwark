package com.en001.bulwark.field;

import com.en001.bulwark.compat.ntgl.NtglCompat;
import com.en001.bulwark.core.PassageMath;
import com.en001.bulwark.mixin.vanilla.ArrowAccess;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ShotSweep {
    static final double RESTING_SPEED = 0.1;
    static final double SPENT_SPEED = 0.6;
    private static long handledTick = Long.MIN_VALUE;
    private static final it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<Vec3> HANDLED = new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>();

    private ShotSweep() {
    }

    public static void onPre(EntityTickEvent.Pre event) {
        if (!BulwarkFieldEngine.active()) {
            return;
        }
        Entity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel level) || e.isRemoved() || !candidate(e) || sticks(e)) {
            return;
        }
        List<BulwarkFieldEngine.Shell> shells = BulwarkFieldEngine.own(level);
        if (shells.isEmpty()) {
            return;
        }
        Vec3 from = e.position();
        Crossing crossing = sweep(level, e, from, from.add(e.getDeltaMovement()), shells, false);
        if (crossing == Crossing.BLOCKED) {
            handled(level, e);
        }
        if (e.isRemoved() || crossing == Crossing.BLOCKED_ABOARD) {
            event.setCanceled(true);
        }
    }

    public static void onPost(EntityTickEvent.Post event) {
        if (!BulwarkFieldEngine.active()) {
            return;
        }
        Entity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel level) || e.isRemoved() || !candidate(e)) {
            return;
        }
        List<BulwarkFieldEngine.Shell> shells = BulwarkFieldEngine.own(level);
        if (shells.isEmpty()) {
            return;
        }
        Vec3 stopped = handledAt(level, e);
        Vec3 from = stopped != null ? stopped : new Vec3(e.xo, e.yo, e.zo);
        Vec3 to = e.position();
        if (sticks(e) && from.equals(to)) {
            return;
        }
        if (from.distanceToSqr(to) > 1.0e6) {
            to = WorldPos.of(level, to);
        }
        sweep(level, e, from, to, shells, false);
    }

    private static boolean sticks(Entity e) {
        return e instanceof ArrowAccess arrow && arrow.bulwark$inGround();
    }

    public static boolean tryBlock(ServerLevel level, Entity e, Vec3 from, Vec3 to) {
        if (!BulwarkFieldEngine.active() || e.isRemoved()) {
            return e.isRemoved();
        }
        List<BulwarkFieldEngine.Shell> shells = BulwarkFieldEngine.own(level);
        return !shells.isEmpty() && sweep(level, e, from, to, shells, false).compareTo(Crossing.BLOCKED) >= 0;
    }

    public static boolean tryBlockBeam(ServerLevel level, Entity beam, Vec3 from, Vec3 to) {
        if (!BulwarkFieldEngine.active() || beam.isRemoved()) {
            return false;
        }
        List<BulwarkFieldEngine.Shell> shells = BulwarkFieldEngine.own(level);
        return !shells.isEmpty() && sweep(level, beam, from, to, shells, true).compareTo(Crossing.BLOCKED) >= 0;
    }

    static boolean candidate(Entity e) {
        return e instanceof Projectile || NtglCompat.isBullet(e) || ShieldStops.matches(e);
    }


    private enum Crossing {
        NONE,
        PASSED,
        BLOCKED,
        BLOCKED_ABOARD
    }

    record Intersection(BulwarkFieldEngine.Shell shell, double[] raw) {
        double fraction() {
            return raw[0];
        }
    }

    static List<Intersection> crossings(List<BulwarkFieldEngine.Shell> shells, int id, long now, Vec3 from, Vec3 to) {
        boolean still = from.distanceToSqr(to) == 0;
        List<Intersection> hits = null;
        for (BulwarkFieldEngine.Shell shell : shells) {
            if (still && (!shell.onShip() || shell.past(from, to).lengthSqr() == 0) || shell.passes(id, now)) {
                continue;
            }
            double[] raw = shell.clipRaw(from, to);
            if (raw != null) {
                if (hits == null) {
                    hits = new ArrayList<>(2);
                }
                hits.add(new Intersection(shell, raw));
            }
        }
        if (hits == null) {
            return List.of();
        }
        if (hits.size() > 1) {
            hits.sort(Comparator.comparingDouble(Intersection::fraction));
        }
        return hits;
    }

    private static Crossing sweep(ServerLevel level, Entity e, Vec3 from, Vec3 to, List<BulwarkFieldEngine.Shell> shells,
                                  boolean beam) {
        long now = level.getGameTime();
        Crossing result = Crossing.NONE;
        for (Intersection crossing : crossings(shells, e.getId(), now, from, to)) {
            BulwarkFieldEngine.Shell shell = crossing.shell();
            if (cross(level, e, shell, shell.hit(crossing.raw()), from, to, now, beam)) {
                if (!beam && !e.isRemoved()) {
                    keepSide(e, crossing, from, to, shells, now);
                }
                return shell.onShip() ? Crossing.BLOCKED_ABOARD : Crossing.BLOCKED;
            }
            result = Crossing.PASSED;
            if (e.isRemoved()) {
                return result;
            }
        }
        return result;
    }

    private static void keepSide(Entity e, Intersection stop, Vec3 from, Vec3 to, List<BulwarkFieldEngine.Shell> shells, long now) {
        if (crossings(shells, e.getId(), now, from, e.position()).isEmpty()) {
            return;
        }
        Vec3 before = stop.shell().along(from, to, stop.fraction() * 0.99);
        List<Intersection> others = crossings(shells, e.getId(), now, from, before);
        if (others.isEmpty()) {
            e.setPos(before.x, before.y, before.z);
            return;
        }
        Vec3 open = openSide(stop, from, to).add(openSide(others.getFirst(), from, before));
        for (double far : new double[]{0.05, 0.15, 0.35}) {
            Vec3 aside = before.add(open.scale(far));
            if (crossings(shells, e.getId(), now, from, aside).isEmpty()) {
                e.setPos(aside.x, aside.y, aside.z);
                return;
            }
        }
    }

    private static Vec3 openSide(Intersection crossing, Vec3 from, Vec3 to) {
        Vec3 n = crossing.shell().hit(crossing.raw()).normal().normalize();
        return crossing.shell().past(from, to).dot(n) > 0 ? n.reverse() : n;
    }

    private static boolean cross(ServerLevel level, Entity e, BulwarkFieldEngine.Shell shell, ShellHit hit, Vec3 from, Vec3 to,
                                 long now, boolean beam) {
        Vec3 move = shell.past(from, to);
        Vec3 carried = to.subtract(from).subtract(move);
        Vec3 normal = hit.normal();
        if (PassageMath.outgoing(move.x, move.y, move.z, normal.x, normal.y, normal.z)) {
            Boolean leave = PassageHooks.leaving(level, e, shell.generator, hit, move);
            if (leave == null || leave) {
                shell.allowThrough(e.getId(), now);
                return false;
            }
        }
        boolean discarding = !(e instanceof Projectile);
        if (!discarding && ImpactHooks.holdsAgain(level, e, shell.generator, move.length())) {
            bounce(e, hit, move, carried);
            e.setDeltaMovement(e.getDeltaMovement().subtract(carried).scale(0.35).add(carried));
            return true;
        }
        ShotResult result = ImpactHooks.onProjectileImpact(
                level, e, shell.generator, hit.normal(), hit.local(), hit.localNormal(),
                hit.world(), discarding, move, to.subtract(from));
        if (result == ShotResult.LEAKED) {
            shell.allowThrough(e.getId(), now);
            return false;
        }
        if (beam) {
            ImpactHooks.afterDiscardingImpact(level, shell.generator, e, ShotResult.BLOCKED);
            return true;
        }
        if (discarding) {
            if (!ImpactHooks.reflectDiscarding(level, shell.generator, e)) {
                e.discard();
                ImpactHooks.afterDiscardingImpact(level, shell.generator, e, ShotResult.BLOCKED);
            }
            return true;
        }
        bounce(e, hit, move, carried);
        ImpactHooks.afterProjectileImpact(level, shell.generator, e, ShotResult.BLOCKED);
        return true;
    }

    static void bounce(Entity e, ShellHit hit, Vec3 move, Vec3 carried) {
        Vec3 v = reflected(e.getDeltaMovement().subtract(carried), hit.normal(), move).add(carried);
        Vec3 at = CannonShells.bouncePoint(hit.world(), move, hit.normal());
        if (at != null) {
            e.setPos(at.x, at.y, at.z);
            e.xOld = at.x;
            e.yOld = at.y;
            e.zOld = at.z;
        }
        e.setDeltaMovement(v);
        e.hasImpulse = true;
        e.hurtMarked = true;
    }

    static Vec3 reflected(Vec3 v, Vec3 normal, Vec3 move) {
        Vec3 n = normal.lengthSqr() > 1.0e-12 ? normal.normalize() : move.normalize().reverse();
        Vec3 back = move.dot(n) > 0 ? n.reverse() : n;
        double into = v.dot(back);
        return into < 0 ? v.subtract(back.scale(2 * into)) : v;
    }

    private static void handled(ServerLevel level, Entity e) {
        long now = level.getGameTime();
        if (handledTick != now) {
            handledTick = now;
            HANDLED.clear();
        }
        HANDLED.put(e.getId(), e.position());
    }

    private static Vec3 handledAt(ServerLevel level, Entity e) {
        return handledTick == level.getGameTime() ? HANDLED.get(e.getId()) : null;
    }

    public static void clear() {
        handledTick = Long.MIN_VALUE;
        HANDLED.clear();
    }
}
