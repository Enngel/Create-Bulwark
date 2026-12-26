package com.en001.bulwark.field;

import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class BlastFilter {
    private BlastFilter() {
    }

    public static void onDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            apply(level, event.getExplosion(), event.getAffectedBlocks(), event.getAffectedEntities());
        }
    }

    public static void apply(ServerLevel level, Explosion explosion, List<BlockPos> blocks, List<Entity> entities) {
        if (!BulwarkFieldEngine.active()) {
            return;
        }
        List<BulwarkFieldEngine.Shell> shells = BulwarkFieldEngine.own(level);
        if (shells.isEmpty()) {
            return;
        }
        Vec3 centre = explosion.center();
        dev.ryanhcode.sable.companion.SubLevelAccess centreShip = ShipFrame.ship(level, BlockPos.containing(centre));
        if (centreShip != null) {
            centre = centreShip.logicalPose().transformPosition(centre);
        }
        double reach = 2.0 * explosion.radius() + 2.0;
        BlastCost cost = null;
        java.util.Map<BlockPos, Vec3> points = null;
        for (BulwarkFieldEngine.Shell shell : shells) {
            if (!shell.near(centre, reach)) {
                continue;
            }
            if (points == null) {
                cost = BlastCost.begin(level, blocks, entities);
                points = worldPoints(level, blocks);
            }
            filter(level, explosion, centre, shell, blocks, entities, points);
        }
        if (cost != null) {
            cost.end(level, explosion, blocks, entities);
        }
    }

    static java.util.Map<BlockPos, Vec3> worldPoints(ServerLevel level, List<BlockPos> blocks) {
        java.util.Map<BlockPos, Vec3> out = new java.util.HashMap<>(blocks.size() * 2);
        java.util.Map<Long, dev.ryanhcode.sable.companion.SubLevelAccess> ships = new java.util.HashMap<>();
        for (BlockPos p : blocks) {
            long section = net.minecraft.core.SectionPos.asLong(p);
            dev.ryanhcode.sable.companion.SubLevelAccess ship = ships.computeIfAbsent(section, k -> ShipFrame.ship(level, p));
            Vec3 c = Vec3.atCenterOf(p);
            out.put(p, ship == null ? c : ship.logicalPose().transformPosition(c));
        }
        return out;
    }

    private static void filter(ServerLevel level, Explosion explosion, Vec3 centre, BulwarkFieldEngine.Shell shell,
                               List<BlockPos> blocks, List<Entity> entities, java.util.Map<BlockPos, Vec3> points) {
        if (!(level.getBlockEntity(shell.generator) instanceof BulwarkCoreHolder holder)) {
            return;
        }
        CoreAssembly assembly = holder.bulwark$assembly();
        boolean inside = shell.contains(centre);
        InternalBlast contained = inside ? InternalBlast.at(level, explosion, shell.generator) : null;
        if (inside ? contained == null : assembly.fizzling()) {
            return;
        }
        Nearest nearest = new Nearest();
        Skirt skirt = inside ? null : Skirt.of(level, shell.generator, assembly, centre);
        Set<BlockPos> keptOut = new HashSet<>();
        for (BlockPos p : blocks) {
            Vec3 at = points.get(p);
            if (stops(level, shell, centre, at != null ? at : Vec3.atCenterOf(p), contained, nearest)
                    || skirt != null && skirt.stops(at != null ? at : Vec3.atCenterOf(p))) {
                keptOut.add(p);
            }
        }
        Set<Entity> spared = new HashSet<>();
        for (Entity e : entities) {
            if (stops(level, shell, centre, e.getBoundingBox().getCenter(), contained, nearest)
                    || skirt != null && skirt.stops(e.getBoundingBox().getCenter())) {
                spared.add(e);
            }
        }
        if (!keptOut.isEmpty()) {
            blocks.removeAll(keptOut);
        }
        if (!spared.isEmpty()) {
            entities.removeAll(spared);
        }
        if (skirt != null && skirt.used) {
            if (skirt.depth > Skirt.FLOOR) {
                assembly.perkUsed(level.getGameTime());
                level.playSound(null, centre.x, centre.y, centre.z,
                        com.en001.bulwark.registry.BulwarkSounds.perk(com.en001.bulwark.shape.PerkAbility.DEEP_SKIRT),
                        net.minecraft.sounds.SoundSource.BLOCKS, 1.6f, 1.0f);
            }
            if (nearest.hit == null) {
                skirt.charge(level, explosion, shell.generator);
            }
        }
        if (!inside && nearest.hit != null) {
            ImpactHooks.onExplosion(level, explosion, shell.generator, nearest.hit.local(), nearest.hit.localNormal(), nearest.hit.world());
        }
    }

    private static boolean stops(ServerLevel level, BulwarkFieldEngine.Shell shell, Vec3 centre, Vec3 target, InternalBlast contained,
                                 Nearest nearest) {
        double[] h = shell.clipNow(centre, target);
        Line line = line(h, centre, target);
        if (contained != null) {
            return line == Line.LEAVES && !contained.letsThrough(level, shell.hit(h), centre, target);
        }
        if (line != Line.ENTERS) {
            return false;
        }
        if (nearest.hit == null || h[0] * centre.distanceTo(target) < nearest.distance) {
            nearest.distance = h[0] * centre.distanceTo(target);
            nearest.hit = shell.hit(h);
        }
        return true;
    }

    static final class Skirt {
        private static final double FLOOR = 0.51;
        private final double cx, cy, cz, radius, depth;
        private final Vec3 centre;
        boolean used;

        Skirt(double cx, double cy, double cz, double radius, double depth, Vec3 centre) {
            this.cx = cx;
            this.cy = cy;
            this.cz = cz;
            this.radius = radius;
            this.depth = depth;
            this.centre = centre;
        }

        static Skirt of(ServerLevel level, BlockPos core, CoreAssembly assembly, Vec3 centre) {
            com.en001.bulwark.shape.ShapeSpec spec = assembly.shape().fitted();
            if (spec == null || spec.kind() != com.en001.bulwark.shape.ShapeKind.DOME || assembly.shape().onShip()) {
                return null;
            }
            var perk = assembly.shape().perk();
            double deeper = perk != null && perk.ability() == com.en001.bulwark.shape.PerkAbility.DEEP_SKIRT
                    && assembly.hasFieldCharge() ? Math.min(16, perk.param("depth", 3)) : 0;
            double[] b = spec.bounds();
            Skirt s = new Skirt(core.getX() + (b[0] + b[3]) / 2, core.getY() + b[1], core.getZ() + (b[2] + b[5]) / 2,
                    (b[3] - b[0]) / 2, FLOOR + deeper, centre);
            double x = centre.x - s.cx, z = centre.z - s.cz;
            return x * x + z * z < s.radius * s.radius ? null : s;
        }

        boolean stops(Vec3 target) {
            double x = centre.x - cx, z = centre.z - cz, dx = target.x - centre.x, dz = target.z - centre.z;
            double a = dx * dx + dz * dz, half = x * dx + z * dz, disc = half * half - a * (x * x + z * z - radius * radius);
            if (a < 1.0e-9 || disc < 0) {
                return false;
            }
            double t = (-half - Math.sqrt(disc)) / a;
            double y = centre.y + (target.y - centre.y) * t;
            if (t < 0 || t > 1 || y > cy + 1.0e-6 || y < cy - depth) {
                return false;
            }
            used = true;
            return true;
        }

        void charge(ServerLevel level, Explosion explosion, BlockPos core) {
            double x = centre.x - cx, z = centre.z - cz, d = Math.max(1.0e-6, Math.sqrt(x * x + z * z));
            Vec3 n = new Vec3(x / d, 0, z / d), rim = new Vec3(cx + n.x * radius, cy, cz + n.z * radius);
            ImpactHooks.onExplosion(level, explosion, core, rim.subtract(core.getX(), core.getY(), core.getZ()), n, rim);
        }
    }

    enum Line {
        CLEAR,
        ENTERS,
        LEAVES
    }

    static Line line(double[] h, Vec3 centre, Vec3 target) {
        if (h == null) {
            return Line.CLEAR;
        }
        double along = (target.x - centre.x) * h[4] + (target.y - centre.y) * h[5] + (target.z - centre.z) * h[6];
        return along > 0 ? Line.LEAVES : along < 0 ? Line.ENTERS : Line.CLEAR;
    }

    private static final class Nearest {
        double distance = Double.POSITIVE_INFINITY;
        ShellHit hit;
    }
}
