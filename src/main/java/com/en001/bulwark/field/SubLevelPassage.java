package com.en001.bulwark.field;

import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.ShellHit;
import com.en001.bulwark.Bulwark;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.PassageConfig;
import com.en001.bulwark.core.PassageRules;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.Optional;

public final class SubLevelPassage {
    private static boolean failed;

    private SubLevelPassage() {
    }

    static void watch(ServerLevel level, BlockPos core, FieldShell shell, PassageRules rules, CoreAssembly a) {
        if (failed) {
            return;
        }
        PassageRules.Gate gate = rules.effectiveGate(PassageRules.Category.CONTRAPTIONS);
        if (gate == PassageRules.Gate.PASS) {
            return;
        }
        try {
            AABB box = shell.bounds();
            ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
            if (box == null || container == null) {
                return;
            }
            Vec3 centre = box.getCenter();
            double reach = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize()));
            for (ServerSubLevel s : container.getAllSubLevels()) {
                if (s.isRemoved() || (s.getPlot() != null && s.getPlot().contains(core.getX() + 0.5, core.getZ() + 0.5))) {
                    continue;
                }
                BoundingBox3dc sb = s.boundingBox();
                if (sb == null || !sb.intersects(box)) {
                    continue;
                }
                Vector3d c3 = sb.center();
                Vec3 sc = new Vec3(c3.x, c3.y, c3.z);
                Optional<ShellHit> in = shell.clipInstant(sc, centre);
                boolean outside = in.isPresent();
                Optional<ShellHit> hit = in;
                if (!outside) {
                    Vec3 dir = sc.subtract(centre);
                    if (dir.lengthSqr() < 1.0e-6) {
                        continue;
                    }
                    hit = shell.clipInstant(sc, sc.add(dir.normalize().scale(reach * 2)));
                    if (hit.isEmpty()) {
                        continue;
                    }
                }
                if (outside ? gate.allowsIn() : gate.allowsOut()) {
                    continue;
                }
                ShellHit h = hit.get();
                Vec3 at = h.world(), n = h.normal();
                if (at == null || n == null || !sb.toMojang().inflate(0.75).contains(at)) {
                    continue;
                }
                Vector3d v = s.latestLinearVelocity;
                double vn = v.x * n.x + v.y * n.y + v.z * n.z;
                if (outside ? vn >= -0.05 : vn <= 0.05) {
                    continue;
                }
                RigidBodyHandle body = RigidBodyHandle.of(s);
                if (body == null || !body.isValid()) {
                    continue;
                }
                double repel = rules.repel(PassageConfig.defaultRepel()) * a.repelPower();
                double k = -(1.0 + repel) * vn;
                body.addLinearAndAngularVelocity(new Vector3d(n.x * k, n.y * k, n.z * k), new Vector3d());
                double size = Math.cbrt(Math.max(1.0, sb.toMojang().getXsize() * sb.toMojang().getYsize() * sb.toMojang().getZsize()));
                a.chargeRepel(PassageConfig.repelFc() * repel * Math.abs(vn) / 20.0 * size);
                if (outside) {
                    BlockPos local = core;
                    a.onBeamHit(level, level.getBlockEntity(local), (com.en001.bulwark.core.BulwarkCoreHolder) level.getBlockEntity(local),
                            "create_bulwark:impact", PassageConfig.shipRamDamage() * Math.abs(vn) * size,
                            h.local(), h.localNormal());
                }
            }
        } catch (LinkageError e) {
            failed = true;
            Bulwark.LOG.warn("[Bulwark] Sable physics objects cannot be checked against passage rules ({})", e.toString());
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
    }
}
