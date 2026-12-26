package com.en001.bulwark.field;

import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreRegistry;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.PassageCategory;
import com.en001.bulwark.core.PassageConfig;
import com.en001.bulwark.core.PassageMath;
import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PassageHooks {
    private record Ctx(BlockEntity be, CoreAssembly assembly, PassageRules rules) {
    }

    private static final class Track {
        Vec3 prev, cur;
        long prevTick, curTick, lastBounce = Long.MIN_VALUE / 2, lastRepulse = Long.MIN_VALUE / 2;

        Track(Vec3 at, long tick) {
            prev = cur = at;
            prevTick = curTick = tick;
        }
    }

    private static volatile boolean dirty = true;
    private static volatile boolean anyRules;
    private static volatile Map<ResourceKey<Level>, List<BlockPos>> watched = Map.of();

    private static final Map<Integer, Track> TRACKS = new HashMap<>();

    private PassageHooks() {
    }

    public static void invalidate() {
        dirty = true;
    }

    public static Boolean leaving(ServerLevel level, Entity e, BlockPos generator, ShellHit sh, Vec3 m) {
        try {
            if (!ready()) {
                return null;
            }
            Vec3 n = sh.normal();
            if (PassageMath.incoming(m.x, m.y, m.z, n.x, n.y, n.z)) {
                return null;
            }
            BlockEntity be = level.getBlockEntity(generator);
            if (be instanceof BulwarkCoreHolder holder && holder.bulwark$assembly().runsImpacts()
                    && holder.bulwark$assembly().hasPool()) {
                return Boolean.FALSE;
            }
            Ctx c = anyRules ? rulesAt(level, generator) : null;
            if (c == null || !fieldUp(c.assembly)) {
                return null;
            }
            if (c.rules.allows(PassageRules.Category.PROJECTILES, false, m.length())) {
                return Boolean.TRUE;
            }
            return sectorOpen(c.be, c.assembly, sh.local()) ? Boolean.TRUE : Boolean.FALSE;
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
            return null;
        }
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<BlockPos> cores = watched.get(level.dimension());
        if (cores == null || cores.isEmpty() || !ready()) {
            return;
        }
        try {
            long now = level.getGameTime();
            globalLeft = PassageConfig.globalEntityChecksPerTick();
            for (net.minecraft.server.level.ServerPlayer p : level.players()) {
                Entity root = p.getRootVehicle();
                track(root, root.getBoundingBox().getCenter(), now);
            }
            int n = cores.size();
            int start = PassageConfig.rotationStart(now, n);
            for (int k = 0; k < n && globalLeft > 0; k++) {
                BlockPos pos = cores.get((start + k) % n);
                FieldShell shell = Fields.at(level, pos);
                if (shell != null) {
                    watch(level, pos, shell, now);
                }
            }
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
    }

    private static int globalLeft;

    private static void watch(ServerLevel level, BlockPos pos, FieldShell shell, long now) {
        Ctx c = rulesAt(level, pos);
        if (c == null || !c.rules.watchesEntities() || !fieldUp(c.assembly)) {
            return;
        }
        AABB box = shell.bounds();
        if (box == null) {
            return;
        }
        SubLevelPassage.watch(level, pos, shell, c.rules, c.assembly);
        int budget = Math.min(PassageConfig.entityChecksPerTick(), Math.max(0, globalLeft));
        int startBudget = budget;
        List<Entity> found = level.getEntities((Entity) null, box.inflate(1.5),
                e -> e.isAlive() && e.getVehicle() == null && !(e instanceof Projectile) && !e.isSpectator());
        boolean repulse = c.rules.has(PassageRules.Extra.REPULSE);
        for (Entity e : found) {
            Vec3 at = e.getBoundingBox().getCenter();
            Track t = track(e, at, now);
            if (repulse && e instanceof net.minecraft.world.entity.monster.Enemy && ((now + e.getId()) & 3) == 0
                    && repulse(level, c, shell, e, at, box, now)) {
                continue;
            }
            if (com.en001.bulwark.compat.create.CreateAddons.isTrain(e)) {
                trainAhead(level, c, shell, e, t, now);
                continue;
            }
            Vec3 move = t.cur.subtract(t.prev);
            double d2 = move.lengthSqr();
            if (d2 < 1.0e-6 || d2 > 64.0) {
                continue;
            }
            if (!anyShut(c.rules, e)) {
                continue;
            }
            if (budget-- <= 0) {
                break;
            }
            Optional<ShellHit> hit = shell.clip(t.prev, t.cur);
            if (hit.isEmpty()) {
                continue;
            }
            ShellHit h = hit.get();
            Vec3 n = h.normal();
            boolean in = PassageMath.incoming(move.x, move.y, move.z, n.x, n.y, n.z);
            double ticks = Math.max(1, t.curTick - t.prevTick);
            double speed = Math.sqrt(d2) / ticks;
            if (!denied(c.rules, e, in, speed) || alliedGroup(level, c, e, in, speed) || filterPasses(level, c, e)
                    || sectorOpen(c.be, c.assembly, h.local())) {
                continue;
            }
            double repel = c.rules.repel(PassageConfig.defaultRepel());
            Vec3 vel = move.scale(1.0 / ticks);
            bounce(level, e, t, vel, n, in, now, Math.max(0.15, repel * c.assembly.repelPower()));
            c.assembly.chargeRepel(PassageConfig.repelFc() * repel * vel.length());
        }
        globalLeft -= startBudget - Math.max(0, budget);
    }

    private static Track track(Entity e, Vec3 at, long now) {
        Track t = TRACKS.get(e.getId());
        if (t == null) {
            TRACKS.put(e.getId(), t = new Track(at, now));
        }
        if (t.curTick == now && t.prevTick < now) {
            return t;
        }
        if (now - t.curTick > 5 || t.curTick == now) {
            t.prev = at.subtract(e.getX() - e.xo, e.getY() - e.yo, e.getZ() - e.zo);
            t.prevTick = now - 1;
            t.cur = at;
            t.curTick = now;
            return t;
        }
        t.prev = t.cur;
        t.prevTick = t.curTick;
        t.cur = at;
        t.curTick = now;
        return t;
    }

    private static boolean anyShut(PassageRules r, Entity root) {
        PassageRules.Category c = PassageCategory.of(root);
        if (c != null && r.effectiveGate(c) != PassageRules.Gate.PASS) {
            return true;
        }
        for (Entity p : root.getIndirectPassengers()) {
            PassageRules.Category pc = PassageCategory.of(p);
            if (pc != null && r.effectiveGate(pc) != PassageRules.Gate.PASS) {
                return true;
            }
        }
        return false;
    }

    private static boolean repulse(ServerLevel level, Ctx c, FieldShell shell, Entity e, Vec3 at, AABB box, long now) {
        Vec3 toCentre = box.getCenter().subtract(at);
        double len = toCentre.length();
        if (len < 1.0e-3) {
            return false;
        }
        Vec3 probe = at.add(toCentre.scale(Math.min(len, 1.6) / len));
        Optional<ShellHit> hit = shell.clipInstant(at, probe);
        if (hit.isEmpty()) {
            return false;
        }
        Vec3 n = hit.get().normal();
        if (n == null || !PassageMath.incoming(toCentre.x, toCentre.y, toCentre.z, n.x, n.y, n.z) || alliedGroup(level, c, e, true, 0)) {
            return false;
        }
        Vec3 out = n.lengthSqr() < 1.0e-6 ? toCentre.scale(-1.0 / len) : n.normalize();
        double strength = 0.6 * Math.max(0.25, c.assembly.repelPower());
        e.setDeltaMovement(out.x * strength, Math.max(0.2, out.y * strength + 0.15), out.z * strength);
        e.hasImpulse = true;
        e.hurtMarked = true;
        c.assembly.chargeRepel(PassageConfig.repulseFc());
        Track t = TRACKS.get(e.getId());
        if (t == null || now - t.lastRepulse >= 20) {
            if (t != null) {
                t.lastRepulse = now;
            }
            double dmg = PassageConfig.repulseDamage();
            if (dmg > 0) {
                e.hurt(level.damageSources().magic(), (float) dmg);
            }
            Vec3 w = hit.get().world();
            Vec3 fx = w != null ? w : at;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, fx.x, fx.y, fx.z, 8, 0.3, 0.3, 0.3, 0.08);
            level.playSound(null, fx.x, fx.y, fx.z, com.en001.bulwark.registry.BulwarkSounds.FIELD_REPEL.get(),
                    SoundSource.BLOCKS, 0.7f, 1.15f);
        }
        return true;
    }

    private static boolean filterPasses(ServerLevel level, Ctx c, Entity e) {
        if (c.rules.has(PassageRules.Extra.SOLID)) {
            return false;
        }
        net.minecraft.world.item.ItemStack stack = e instanceof net.minecraft.world.entity.item.ItemEntity item ? item.getItem()
                : com.en001.bulwark.compat.create.CreateAddons.carried(e);
        if (stack.isEmpty()) {
            return false;
        }
        net.minecraft.world.item.ItemStack f = PassageStore.filter(c.be);
        if (f.isEmpty()) {
            return false;
        }
        try {
            return com.simibubi.create.content.logistics.filter.FilterItemStack.of(f).test(level, stack);
        } catch (Throwable t) {
            return net.minecraft.world.item.ItemStack.isSameItem(f, stack);
        }
    }

    private static void trainAhead(ServerLevel level, Ctx c, FieldShell shell, Entity e, Track t, long now) {
        Vec3 move = t.cur.subtract(t.prev);
        double ticks = Math.max(1, t.curTick - t.prevTick);
        if (move.lengthSqr() < 1.0e-6) {
            return;
        }
        Vec3 ahead = com.en001.bulwark.compat.create.CreateAddons.lookAhead(e, t.cur, move.scale(1.0 / ticks));
        Optional<ShellHit> hit = shell.clipInstant(t.cur, ahead);
        if (hit.isEmpty()) {
            return;
        }
        ShellHit h = hit.get();
        Vec3 n = h.normal();
        boolean in = PassageMath.incoming(move.x, move.y, move.z, n.x, n.y, n.z);
        double speed = move.length() / ticks;
        if (!denied(c.rules, e, in, speed) || alliedGroup(level, c, e, in, speed) || sectorOpen(c.be, c.assembly, h.local())) {
            return;
        }
        if (com.en001.bulwark.compat.create.CreateAddons.stopTrain(e) && now - t.lastBounce >= 20) {
            t.lastBounce = now;
            Vec3 at = h.world();
            if (at != null) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 10, 0.4, 0.4, 0.4, 0.05);
                level.playSound(null, at.x, at.y, at.z, com.en001.bulwark.registry.BulwarkSounds.FIELD_REPEL.get(),
                        SoundSource.BLOCKS, 1.2f, 0.7f);
            }
        }
    }

    public static void onPlace(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof net.minecraft.world.entity.player.Player p)) {
            return;
        }
        if (event.getLevel().getBlockEntity(event.getPos()) instanceof com.en001.bulwark.core.BulwarkCoreHolder) {
            PassageStore.claimOwner(event.getLevel().getBlockEntity(event.getPos()), p.getUUID());
        }
    }

    private static boolean alliedGroup(ServerLevel level, Ctx c, Entity root, boolean in, double speed) {
        if (!c.rules.alliesPass()) {
            return false;
        }
        boolean ally = false;
        List<Entity> all = new ArrayList<>();
        all.add(root);
        root.getIndirectPassengers().forEach(all::add);
        for (Entity e : all) {
            if (com.en001.bulwark.core.Affiliation.entityOnSide(level, c.be, e)) {
                ally = true;
            } else if (e instanceof net.minecraft.world.entity.player.Player && !c.rules.allows(PassageCategory.of(e), in, speed)) {
                return false;
            }
        }
        return ally;
    }

    private static boolean denied(PassageRules r, Entity root, boolean in, double speed) {
        if (!r.allows(PassageCategory.of(root), in, speed)) {
            return true;
        }
        for (Entity p : root.getIndirectPassengers()) {
            if (!r.allows(PassageCategory.of(p), in, speed)) {
                return true;
            }
        }
        return false;
    }

    private static void bounce(ServerLevel level, Entity e, Track t, Vec3 velocity, Vec3 n, boolean in, long now, double strength) {
        Vec3 back = t.prev.subtract(t.cur);
        Vec3 target = e.position().add(back);
        double[] v = PassageMath.bounce(velocity.x, velocity.y, velocity.z, n.x, n.y, n.z, in);
        Vec3 nv = new Vec3(v[0], v[1], v[2]).scale(strength);
        if (e instanceof ServerPlayer sp) {
            sp.connection.teleport(target.x, target.y, target.z, sp.getYRot(), sp.getXRot());
        } else {
            e.setPos(target.x, target.y, target.z);
            if (e.getControllingPassenger() instanceof ServerPlayer driver) {
                driver.connection.send(new ClientboundMoveVehiclePacket(e));
            }
        }
        e.setDeltaMovement(nv);
        e.hasImpulse = true;
        e.hurtMarked = true;
        e.resetFallDistance();
        t.cur = t.prev;
        t.curTick = now;
        if (now - t.lastBounce >= 10) {
            t.lastBounce = now;
            Vec3 at = t.prev.add(back.scale(-0.5));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.05);
            level.playSound(null, at.x, at.y, at.z, com.en001.bulwark.registry.BulwarkSounds.FIELD_REPEL.get(),
                    SoundSource.BLOCKS, 0.7f, 0.95f + level.getRandom().nextFloat() * 0.1f);
        }
    }

    static boolean sectorOpen(BlockEntity core, CoreAssembly assembly, Vec3 local) {
        if (assembly == null || local == null) {
            return false;
        }
        int side = assembly.sectorAt(local);
        if ((assembly.gateMask() & (1 << side)) != 0) {
            return true;
        }
        return core != null && core.getLevel() instanceof ServerLevel level ? assembly.openedByFall(level, core.getBlockPos(), local)
                : assembly.openedByFall(local);
    }

    public static boolean blocksContraption(ServerLevel level, Vec3 from, Vec3 to) {
        if (!ready()) {
            return false;
        }
        List<FieldShell> shells = Fields.in(level);
        if (shells.isEmpty()) {
            return false;
        }
        Vec3 move = to.subtract(from);
        AABB seg = new AABB(from, to).inflate(0.5);
        for (FieldShell shell : shells) {
            BlockPos pos = shell.generator();
            AABB box = shell.bounds();
            if (box == null || !box.intersects(seg)) {
                continue;
            }
            Ctx c = rulesAt(level, pos);
            if (c == null || !fieldUp(c.assembly)) {
                continue;
            }
            PassageRules.Gate g = c.rules.effectiveGate(PassageRules.Category.CONTRAPTIONS);
            if (g == PassageRules.Gate.PASS) {
                continue;
            }
            Optional<ShellHit> hit = shell.clip(from, to);
            if (hit.isEmpty()) {
                continue;
            }
            Vec3 n = hit.get().normal();
            boolean in = PassageMath.incoming(move.x, move.y, move.z, n.x, n.y, n.z);
            if (!(in ? g.allowsIn() : g.allowsOut())) {
                return true;
            }
        }
        return false;
    }

    public static boolean fieldUp(CoreAssembly a) {
        CoreState s = a.state();
        return s == CoreState.ONLINE || s == CoreState.STRAINED || s == CoreState.CRITICAL;
    }

    private static Ctx rulesAt(ServerLevel level, BlockPos core) {
        if (core == null) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(core);
        if (!(be instanceof BulwarkCoreHolder holder)) {
            return null;
        }
        CoreAssembly a = holder.bulwark$assembly();
        if (!a.runsImpacts()) {
            return null;
        }
        PassageRules r = PassageStore.get(be);
        return r == null ? null : new Ctx(be, a, r);
    }


    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int tick = server.getTickCount();
        if (!dirty && tick % 20 != 0) {
            return;
        }
        dirty = false;
        try {
            boolean any = false;
            Map<ResourceKey<Level>, List<BlockPos>> watch = new HashMap<>();
            for (ServerLevel level : server.getAllLevels()) {
                for (BlockEntity be : CoreRegistry.in(level)) {
                    PassageRules r = PassageStore.get(be);
                    if (r == null || !((BulwarkCoreHolder) be).bulwark$assembly().linked()) {
                        continue;
                    }
                    any = true;
                    if (r.watchesEntities()) {
                        watch.computeIfAbsent(level.dimension(), k -> new ArrayList<>()).add(be.getBlockPos().immutable());
                    }
                }
            }
            anyRules = any;
            watched = watch;
            FieldExtras.rebuild(server);
            if (tick % 200 == 0 && !TRACKS.isEmpty()) {
                long oldest = server.overworld().getGameTime() - 200;
                TRACKS.values().removeIf(t -> t.curTick < oldest);
            }
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        TRACKS.clear();
        ImpactHooks.clearRecentBounces();
        FieldExtras.clear();
        watched = Map.of();
        anyRules = false;
        dirty = true;
    }

    public static boolean ready() {
        return PassageConfig.enabled();
    }
}
