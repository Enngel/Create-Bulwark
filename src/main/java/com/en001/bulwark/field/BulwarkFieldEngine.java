package com.en001.bulwark.field;

import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.shape.ShapeServer;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

public final class BulwarkFieldEngine implements FieldEngine {
    public static final BulwarkFieldEngine INSTANCE = new BulwarkFieldEngine();

    private static final Map<ServerLevel, LevelState> LEVELS = new WeakHashMap<>();
    private static int liveFields;

    private BulwarkFieldEngine() {
    }

    public static boolean active() {
        return liveFields > 0;
    }

    public static void changed(ServerLevel level) {
        LevelState s = state(level);
        s.snapshotTick = Long.MIN_VALUE;
        s.rescan = false;
        rescan(level, s);
    }

    static boolean covers(BlockEntity be) {
        if (!(be instanceof BulwarkCoreHolder holder) || be.isRemoved() || !holder.bulwark$isActive()) {
            return false;
        }
        CoreAssembly a = holder.bulwark$assembly();
        if (a == null || !a.runsImpacts() || !a.hasPool()) {
            return false;
        }
        ShapeServer shape = a.shape();
        ShellMesh mesh = shape == null ? null : shape.collisionShell();
        return mesh != null && mesh.triangles() > 0;
    }

    @Override
    public List<FieldShell> shells(ServerLevel level) {
        return refreshed(level).view;
    }

    @Override
    public FieldShell shell(ServerLevel level, BlockPos generator) {
        for (Shell s : own(level)) {
            if (s.generator.equals(generator)) {
                return s;
            }
        }
        return null;
    }

    static List<Shell> own(ServerLevel level) {
        if (!active()) {
            return List.of();
        }
        return refreshed(level).shells;
    }

    public static boolean holds(ServerLevel level, BlockPos generator) {
        return INSTANCE.shell(level, generator) != null;
    }

    public static void clear() {
        LEVELS.clear();
        liveFields = 0;
    }

    private static LevelState state(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, k -> new LevelState());
    }

    private static LevelState refreshed(ServerLevel level) {
        LevelState s = state(level);
        long now = level.getGameTime();
        if (s.snapshotTick == now) {
            return s;
        }
        s.snapshotTick = now;
        if (s.rescan) {
            s.rescan = false;
            rescan(level, s);
        }
        List<Shell> out = new ArrayList<>(s.live.size());
        for (Iterator<BlockEntity> it = s.live.iterator(); it.hasNext(); ) {
            BlockEntity be = it.next();
            if (be.isRemoved() || be.getLevel() != level || !((BulwarkCoreHolder) be).bulwark$isActive()) {
                it.remove();
                liveFields = Math.max(0, liveFields - 1);
                continue;
            }
            if (covers(be)) {
                BlockPos pos = be.getBlockPos().immutable();
                ShellMesh mesh = ((BulwarkCoreHolder) be).bulwark$assembly().shape().collisionShell();
                SubLevelAccess ship = ShipFrame.ship(level, pos);
                out.add(new Shell(pos, mesh, ship, s));
            }
        }
        s.shells = List.copyOf(out);
        s.view = Collections.unmodifiableList(new ArrayList<>(s.shells));
        if (!s.grace.isEmpty()) {
            s.grace.values().removeIf(until -> until < now);
        }
        return s;
    }

    private static void rescan(ServerLevel level, LevelState s) {
        Set<BlockEntity> found = new LinkedHashSet<>();
        for (BlockEntity be : com.en001.bulwark.core.CoreRegistry.in(level)) {
            if (!be.isRemoved() && ((BulwarkCoreHolder) be).bulwark$isActive()) {
                found.add(be);
            }
        }
        liveFields = Math.max(0, liveFields - s.live.size() + found.size());
        s.live.clear();
        s.live.addAll(found);
    }

    static Shell detachedShell(BlockPos generator, ShellMesh mesh) {
        return detachedShell(generator, mesh, null);
    }

    static Shell detachedShell(BlockPos generator, ShellMesh mesh, SubLevelAccess ship) {
        return new Shell(generator, mesh, ship, new LevelState());
    }

    private static final class LevelState {
        final Set<BlockEntity> live = new LinkedHashSet<>();
        final Map<Grace, Long> grace = new HashMap<>();
        boolean rescan = true;
        long snapshotTick = Long.MIN_VALUE;
        List<Shell> shells = List.of();
        List<FieldShell> view = List.of();
    }

    private record Grace(BlockPos generator, int entityId) {
    }

    static final class Shell implements FieldShell {
        final BlockPos generator;
        final ShellMesh mesh;
        private final LevelState state;
        private final AABB bounds;
        private final Pose3dc pose;
        private final Pose3dc lastPose;
        private final double ox;
        private final double oy;
        private final double oz;

        Shell(BlockPos generator, ShellMesh mesh, SubLevelAccess ship, LevelState state) {
            this.generator = generator;
            this.mesh = mesh;
            this.state = state;
            ox = generator.getX();
            oy = generator.getY();
            oz = generator.getZ();
            AABB local = new AABB(mesh.minX() + ox, mesh.minY() + oy, mesh.minZ() + oz, mesh.maxX() + ox, mesh.maxY() + oy, mesh.maxZ() + oz);
            Pose3dc now = null, before = null;
            if (ship != null) {
                try {
                    now = ship.logicalPose();
                    before = ship.lastPose();
                } catch (Throwable unavailable) {
                    now = null;
                }
            }
            pose = now;
            lastPose = before != null ? before : now;
            if (pose == null) {
                bounds = local;
            } else {
                AABB a = ShipFrame.box(pose, local);
                AABB b = lastPose == pose ? a : ShipFrame.box(lastPose, local);
                bounds = a.minmax(b);
            }
        }

        @Override
        public BlockPos generator() {
            return generator;
        }

        @Override
        public AABB bounds() {
            return bounds;
        }

        public boolean onShip() {
            return pose != null;
        }

        @Override
        public Optional<ShellHit> clip(Vec3 from, Vec3 to) {
            double[] h = clipRaw(from, to);
            return h == null ? Optional.empty() : Optional.of(hit(h));
        }

        @Override
        public Optional<ShellHit> clipInstant(Vec3 from, Vec3 to) {
            double[] h = clipNow(from, to);
            return h == null ? Optional.empty() : Optional.of(hit(h));
        }

        double[] clipNow(Vec3 from, Vec3 to) {
            return clip(pose, from, to);
        }

        private double[] clip(Pose3dc start, Vec3 from, Vec3 to) {
            Vec3 a = start == null ? from : start.transformPositionInverse(from);
            Vec3 b = pose == null ? to : pose.transformPositionInverse(to);
            return mesh.clip(a.x - ox, a.y - oy, a.z - oz, b.x - ox, b.y - oy, b.z - oz);
        }

        @Override
        public void allowThrough(int entityId, long gameTime) {
            state.grace.put(new Grace(generator, entityId), gameTime + 1);
        }

        boolean passes(int entityId, long gameTime) {
            if (state.grace.isEmpty()) {
                return false;
            }
            Long until = state.grace.get(new Grace(generator, entityId));
            return until != null && until >= gameTime;
        }

        double[] clipRaw(Vec3 from, Vec3 to) {
            return clip(lastPose, from, to);
        }

        Vec3 past(Vec3 from, Vec3 to) {
            if (pose == null) {
                return to.subtract(from);
            }
            return pose.transformNormal(pose.transformPositionInverse(to).subtract(lastPose.transformPositionInverse(from)));
        }

        Vec3 along(Vec3 from, Vec3 to, double part) {
            if (pose == null) {
                return from.lerp(to, part);
            }
            return pose.transformPosition(lastPose.transformPositionInverse(from).lerp(pose.transformPositionInverse(to), part));
        }

        ShellHit hit(double[] h) {
            Vec3 local = new Vec3(h[1], h[2], h[3]);
            Vec3 localNormal = new Vec3(h[4], h[5], h[6]);
            if (pose == null) {
                return new ShellHit(local.add(ox, oy, oz), localNormal, local, localNormal);
            }
            Vec3 world = pose.transformPosition(local.add(ox, oy, oz));
            Vec3 normal = pose.transformNormal(localNormal);
            return new ShellHit(world, normal, local, localNormal);
        }

        boolean near(Vec3 p, double margin) {
            return p.x >= bounds.minX - margin && p.x <= bounds.maxX + margin && p.y >= bounds.minY - margin
                    && p.y <= bounds.maxY + margin && p.z >= bounds.minZ - margin && p.z <= bounds.maxZ + margin;
        }
    }
}
