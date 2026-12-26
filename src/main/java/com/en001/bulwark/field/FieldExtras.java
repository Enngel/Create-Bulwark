package com.en001.bulwark.field;

import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreRegistry;
import com.en001.bulwark.core.PassageConfig;
import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageRules.Extra;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.Fields;
import com.en001.bulwark.field.ShellHit;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class FieldExtras {
    private static final class Entry {
        final BlockPos core;
        final CoreAssembly assembly;
        final PassageRules rules;
        final boolean ship;
        final Long2DoubleOpenHashMap roofs = new Long2DoubleOpenHashMap();

        Entry(BlockPos core, CoreAssembly assembly, PassageRules rules, boolean ship) {
            this.core = core;
            this.assembly = assembly;
            this.rules = rules;
            this.ship = ship;
            roofs.defaultReturnValue(Double.NEGATIVE_INFINITY);
        }

        boolean up() {
            return PassageHooks.fieldUp(assembly);
        }
    }

    private static final class Pocket {
        int cursor;
        long restUntil;
    }

    private static volatile Map<ResourceKey<Level>, List<Entry>> index = Map.of();
    private static final Map<ResourceKey<Level>, Map<BlockPos, Pocket>> POCKETS = new HashMap<>();
    private FieldExtras() {
    }

    static void rebuild(MinecraftServer server) {
        Map<ResourceKey<Level>, List<Entry>> next = new HashMap<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (BlockEntity be : CoreRegistry.in(level)) {
                if (!(be instanceof BulwarkCoreHolder holder)) {
                    continue;
                }
                CoreAssembly a = holder.bulwark$assembly();
                PassageRules r = a.linked() ? PassageStore.get(be) : null;
                int mask = r == null ? 0 : r.extrasMask();
                a.setBarrier(PassageConfig.enabled() ? com.en001.bulwark.visibility.Barrier.of(r) : 0);
                if (mask == 0) {
                    a.setPassageExtras(0, 1.0);
                    continue;
                }
                int water = 0;
                if (r.blocksFluids()) {
                    water = waterAbove(level, Fields.at(level, be.getBlockPos()));
                }
                a.setPassageExtras(mask, PassageConfig.extrasUpkeep(r, water));
                next.computeIfAbsent(level.dimension(), k -> new ArrayList<>())
                        .add(new Entry(be.getBlockPos().immutable(), a, r, a.shape().onShip()));
            }
        }
        index = next;
        POCKETS.entrySet().removeIf(e -> {
            List<Entry> list = next.get(e.getKey());
            e.getValue().keySet().removeIf(p -> list == null || list.stream().noneMatch(x -> x.core.equals(p) && x.rules.has(Extra.POCKET)));
            return e.getValue().isEmpty();
        });
    }

    static void clear() {
        index = Map.of();
        POCKETS.clear();
    }

    private static int waterAbove(ServerLevel level, FieldShell shell) {
        if (shell == null || shell.bounds() == null) {
            return 0;
        }
        AABB b = shell.bounds();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos((int) Math.floor(b.getCenter().x), (int) Math.ceil(b.maxY),
                (int) Math.floor(b.getCenter().z));
        int n = 0;
        while (n < 64 && level.isLoaded(p) && !level.getFluidState(p).isEmpty()) {
            n++;
            p.move(0, 1, 0);
        }
        return n;
    }

    private static List<Entry> in(Level level) {
        return index.get(level.dimension());
    }

    private static FieldShell shell(ServerLevel level, BlockPos core) {
        FieldShell s = Fields.at(level, core);
        return s != null && s.bounds() != null ? s : null;
    }

    public static boolean inside(FieldShell shell, Vec3 p) {
        return shell.contains(p);
    }

    private static double roof(FieldShell shell, double x, double z) {
        AABB b = shell.bounds();
        Optional<ShellHit> hit = shell.clipInstant(new Vec3(x, b.maxY + 1.0, z), new Vec3(x, b.minY - 1.0, z));
        if (hit.isEmpty()) {
            return Double.NaN;
        }
        Vec3 n = hit.get().normal();
        Vec3 w = hit.get().world();
        return n != null && w != null && n.y > 0 ? w.y : Double.NaN;
    }

    private static double cachedRoof(Entry e, FieldShell shell, int x, int z) {
        long key = BlockPos.asLong(x, 0, z);
        double r = e.roofs.get(key);
        if (r == Double.NEGATIVE_INFINITY) {
            r = roof(shell, x + 0.5, z + 0.5);
            e.roofs.put(key, r);
        }
        return r;
    }

    public static boolean covered(ServerLevel level, BlockPos pos) {
        try {
            List<Entry> list = in(level);
            if (list == null) {
                return false;
            }
            for (Entry e : list) {
                if (!e.rules.has(Extra.WEATHER) || e.ship || !e.up()) {
                    continue;
                }
                FieldShell shell = shell(level, e.core);
                if (shell == null) {
                    continue;
                }
                AABB b = shell.bounds();
                if (pos.getX() + 0.5 < b.minX || pos.getX() + 0.5 > b.maxX || pos.getZ() + 0.5 < b.minZ || pos.getZ() + 0.5 > b.maxZ
                        || pos.getY() >= b.maxY) {
                    continue;
                }
                double roof = cachedRoof(e, shell, pos.getX(), pos.getZ());
                if (!Double.isNaN(roof) && pos.getY() < roof) {
                    return true;
                }
            }
        } catch (Throwable t) {
            warn(t);
        }
        return false;
    }

    public static BlockPos lightning(ServerLevel level, BlockPos target) {
        try {
            if (!covered(level, target)) {
                return null;
            }
            for (Entry e : in(level)) {
                if (!e.rules.has(Extra.WEATHER) || e.ship || !e.up()) {
                    continue;
                }
                FieldShell shell = shell(level, e.core);
                if (shell == null) {
                    continue;
                }
                double roof = cachedRoof(e, shell, target.getX(), target.getZ());
                if (Double.isNaN(roof) || target.getY() >= roof) {
                    continue;
                }
                double x = target.getX() + 0.5, z = target.getZ() + 0.5;
                BeamShields.stop(level, new Vec3(x, roof + 4.0, z), new Vec3(x, roof - 1.0, z), "create_bulwark:energy",
                        PassageConfig.lightningDamage());
                return BlockPos.containing(x, roof + 0.05, z);
            }
        } catch (Throwable t) {
            warn(t);
        }
        return null;
    }

    public static boolean fluidBlocked(BlockGetter getter, BlockPos from, BlockPos to) {
        try {
            if (!(getter instanceof ServerLevel level)) {
                return false;
            }
            List<Entry> list = in(level);
            if (list == null) {
                return false;
            }
            Vec3 a = Vec3.atCenterOf(from), b = Vec3.atCenterOf(to);
            for (Entry e : list) {
                if (!e.rules.blocksFluids() || !e.up()) {
                    continue;
                }
                FieldShell shell = shell(level, e.core);
                if (shell == null) {
                    continue;
                }
                AABB box = shell.bounds().inflate(1.0);
                if (!box.contains(a) && !box.contains(b)) {
                    continue;
                }
                if (shell.clipInstant(a, b).isPresent()) {
                    return true;
                }
            }
        } catch (Throwable t) {
            warn(t);
        }
        return false;
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<Entry> list = in(level);
        if (list == null) {
            return;
        }
        try {
            long now = level.getGameTime();
            for (Entry e : list) {
                if (!e.rules.has(Extra.POCKET) || e.ship || !e.up()) {
                    continue;
                }
                FieldShell shell = shell(level, e.core);
                if (shell != null) {
                    pocket(level, e, shell, now);
                }
            }
        } catch (Throwable t) {
            warn(t);
        }
    }

    private static void pocket(ServerLevel level, Entry e, FieldShell shell, long now) {
        Pocket p = POCKETS.computeIfAbsent(level.dimension(), k -> new HashMap<>()).computeIfAbsent(e.core, k -> new Pocket());
        if (now < p.restUntil) {
            return;
        }
        AABB b = shell.bounds();
        int x0 = (int) Math.floor(b.minX), x1 = (int) Math.ceil(b.maxX), z0 = (int) Math.floor(b.minZ), z1 = (int) Math.ceil(b.maxZ);
        int w = Math.max(1, x1 - x0), d = Math.max(1, z1 - z0);
        int total = w * d;
        int budget = PassageConfig.pocketColumns();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 0; i < budget; i++) {
            if (p.cursor >= total) {
                p.cursor = 0;
                p.restUntil = now + 100;
                return;
            }
            int x = x0 + p.cursor % w, z = z0 + p.cursor / w;
            p.cursor++;
            m.set(x, (int) Math.floor(b.maxY), z);
            if (!level.isLoaded(m)) {
                continue;
            }
            clearColumn(level, shell, b, x, z, m);
        }
    }

    private static void clearColumn(ServerLevel level, FieldShell shell, AABB b, int x, int z, BlockPos.MutableBlockPos m) {
        if (!mayContainPocketFluid(level, b, x, z)) {
            return;
        }
        double cx = x + 0.5, cz = z + 0.5;
        double roof = roof(shell, cx, cz);
        if (Double.isNaN(roof)) {
            return;
        }
        double floor = b.minY;
        Optional<ShellHit> up = shell.clipInstant(new Vec3(cx, b.minY - 1.0, cz), new Vec3(cx, roof - 0.01, cz));
        if (up.isPresent()) {
            ShellHit h = up.get();
            if (h.normal() != null && h.normal().y < 0 && h.world() != null) {
                floor = h.world().y;
            }
        }
        for (int y = (int) Math.floor(floor); y + 0.5 < roof; y++) {
            if (y + 0.5 <= floor) {
                continue;
            }
            m.set(x, y, z);
            if (isPocketFluid(level.getBlockState(m))) {
                level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static boolean mayContainPocketFluid(ServerLevel level, AABB bounds, int x, int z) {
        if (level.isDebug()) {
            return true;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        if (chunk == null) {
            return true;
        }
        int bottom = Math.max(level.getMinBuildHeight(), (int) Math.floor(bounds.minY));
        int top = Math.min(level.getMaxBuildHeight() - 1, (int) Math.floor(bounds.maxY));
        int first = chunk.getSectionIndex(bottom);
        int last = chunk.getSectionIndex(top);
        boolean checkColumn = top - bottom < SectionPos.SECTION_SIZE;
        for (int index = first; index <= last; index++) {
            LevelChunkSection section = chunk.getSection(index);
            if (!section.maybeHas(FieldExtras::isPocketFluid)) {
                continue;
            }
            if (!checkColumn) {
                return true;
            }
            int low = index == first ? SectionPos.sectionRelative(bottom) : 0;
            int high = index == last ? SectionPos.sectionRelative(top) : SectionPos.SECTION_SIZE - 1;
            if (hasPocketFluid(section, SectionPos.sectionRelative(x), SectionPos.sectionRelative(z), low, high)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasPocketFluid(LevelChunkSection section, int x, int z, int low, int high) {
        for (int y = low; y <= high; y++) {
            if (isPocketFluid(section.getBlockState(x, y, z))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPocketFluid(BlockState state) {
        return !state.getFluidState().isEmpty() && !state.hasProperty(BlockStateProperties.WATERLOGGED);
    }

    public static void onTeleport(EntityTeleportEvent event) {
        if (!(event instanceof EntityTeleportEvent.EnderPearl || event instanceof EntityTeleportEvent.ChorusFruit
                || event instanceof EntityTeleportEvent.EnderEntity)) {
            return;
        }
        Entity ent = event.getEntity();
        if (ent == null || !(ent.level() instanceof ServerLevel level)) {
            return;
        }
        try {
            List<Entry> list = in(level);
            if (list == null) {
                return;
            }
            double mid = ent.getBbHeight() * 0.5;
            Vec3 to = event.getTarget().add(0, mid, 0);
            Vec3 from = ent.position().add(0, mid, 0);
            for (Entry e : list) {
                if (!e.rules.has(Extra.TELEPORT) || !e.up()) {
                    continue;
                }
                FieldShell shell = shell(level, e.core);
                if (shell == null || !inside(shell, to) || inside(shell, from)) {
                    continue;
                }
                if (e.rules.alliesPass()) {
                    java.util.UUID owner = PassageStore.owner(level.getBlockEntity(e.core));
                    if (owner != null && com.en001.bulwark.compat.teams.Allies.isAlly(level, owner, ent)) {
                        continue;
                    }
                }
                event.setCanceled(true);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, to.x, to.y, to.z, 24, 0.4, 0.6, 0.4, 0.05);
                level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.6f, 0.5f);
                return;
            }
        } catch (Throwable t) {
            warn(t);
        }
    }

    public static void onSpawnCheck(MobSpawnEvent.PositionCheck event) {
        Mob mob = event.getEntity();
        if (mob == null || !(mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER) || !natural(event.getSpawnType())) {
            return;
        }
        try {
            ServerLevel level = event.getLevel().getLevel();
            List<Entry> list = in(level);
            if (list == null) {
                return;
            }
            Vec3 at = new Vec3(event.getX(), event.getY() + Math.min(1.0, mob.getBbHeight() * 0.5), event.getZ());
            for (Entry e : list) {
                if (!e.rules.has(Extra.SANCTUARY) || e.ship || !e.up()) {
                    continue;
                }
                FieldShell shell = shell(level, e.core);
                if (shell != null && inside(shell, at)) {
                    event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                    return;
                }
            }
        } catch (Throwable t) {
            warn(t);
        }
    }

    private static boolean natural(MobSpawnType t) {
        return t == MobSpawnType.NATURAL || t == MobSpawnType.CHUNK_GENERATION || t == MobSpawnType.PATROL
                || t == MobSpawnType.REINFORCEMENT || t == MobSpawnType.EVENT || t == MobSpawnType.JOCKEY;
    }

    private static void warn(Throwable t) {
        ImpactHooks.warnOnce("field-extras", "A field option check failed; that option is skipped where it failed", t);
    }
}
