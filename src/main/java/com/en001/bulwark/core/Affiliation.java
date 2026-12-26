package com.en001.bulwark.core;

import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.Fields;
import com.en001.bulwark.field.FieldExtras;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiPredicate;

public final class Affiliation {
    private Affiliation() {
    }

    static boolean sameSide(UUID a, UUID b, Set<UUID> trustedByA, Set<UUID> trustedByB, BiPredicate<UUID, UUID> teams) {
        if (a == null || b == null) {
            return false;
        }
        if (a.equals(b)) {
            return true;
        }
        if ((trustedByA != null && trustedByA.contains(b)) || (trustedByB != null && trustedByB.contains(a))) {
            return true;
        }
        return teams != null && teams.test(a, b);
    }

    public static boolean shares(ServerLevel level, BlockEntity giver, BlockEntity taker) {
        return admits(PassageStore.owner(giver), PassageStore.owner(taker), FieldAccessService.trusted(giver),
                (x, y) -> com.en001.bulwark.compat.teams.Allies.sameSide(level, x, y));
    }

    static boolean admits(UUID defender, UUID visitor, Set<UUID> trustedByDefender, BiPredicate<UUID, UUID> teams) {
        return sameSide(defender, visitor, trustedByDefender, null, teams);
    }

    public static boolean alliedRule(String key, String otherKey, boolean sameSide, boolean sameField, boolean inside) {
        return key != null && !key.isEmpty() && key.equals(otherKey) && sameSide && !sameField && inside;
    }

    public static boolean alliedOrigin(ServerLevel level, BlockEntity hitBe, CoreAssembly hit, Entity projectile) {
        Vec3 origin = ProjectileOrigins.origin(projectile);
        if (origin == null && projectile instanceof net.minecraft.world.entity.projectile.Projectile p && p.getOwner() != null) {
            origin = WorldPos.of(level, p.getOwner().position());
        }
        return alliedShot(shooterOnSide(level, hitBe, projectile), alliedPoint(level, hitBe, hit, origin));
    }

    static boolean alliedShot(Boolean shooterOnSide, boolean alliedPlace) {
        return alliedPlace && !Boolean.FALSE.equals(shooterOnSide);
    }

    private static Boolean shooterOnSide(ServerLevel level, BlockEntity hitBe, Entity projectile) {
        UUID launchOwner = ProjectileOrigins.launchOwner(projectile);
        if (launchOwner != null) {
            return playerOnSide(level, hitBe, launchOwner);
        }
        return projectile instanceof net.minecraft.world.entity.projectile.Projectile p
                && p.getOwner() instanceof net.minecraft.world.entity.LivingEntity shooter ? entityOnSide(level, hitBe, shooter) : null;
    }

    public static boolean hostileOutboundOrigin(ServerLevel level, BlockEntity hitBe, CoreAssembly hit, Entity projectile) {
        Vec3 origin = ProjectileOrigins.origin(projectile);
        if (origin == null && projectile instanceof net.minecraft.world.entity.projectile.Projectile p && p.getOwner() != null) {
            origin = WorldPos.of(level, p.getOwner().position());
        }
        if (origin == null || ProjectileOrigins.fromMachine(projectile)) {
            return false;
        }
        FieldShell shell = Fields.at(level, hitBe.getBlockPos());
        if (shell == null) {
            return false;
        }
        boolean inside = FieldExtras.inside(shell, origin);
        if (!inside) {
            return false;
        }
        UUID launchOwner = ProjectileOrigins.launchOwner(projectile);
        boolean ownerOnSide = launchOwner != null ? playerOnSide(level, hitBe, launchOwner)
                : projectile instanceof net.minecraft.world.entity.projectile.Projectile p && p.getOwner() != null
                        && entityOnSide(level, hitBe, p.getOwner());
        if (ownerOnSide) {
            return false;
        }
        return hostileOutboundRule(inside, ownerOnSide, alliedOrigin(level, hitBe, hit, projectile));
    }

    public static boolean hostileOutboundRule(boolean inside, boolean ownerOnSide, boolean alliedOrigin) {
        return inside && !ownerOnSide && !alliedOrigin;
    }

    public static boolean alliedPoint(ServerLevel level, BlockEntity hitBe, CoreAssembly hit, Vec3 origin) {
        String key = hit.frequencyKey();
        if (key == null || key.isEmpty() || origin == null) {
            return false;
        }
        for (BlockEntity be : CoreRegistry.in(level)) {
            if (be == hitBe || !(be instanceof BulwarkCoreHolder h) || !key.equals(h.bulwark$assembly().frequencyKey())) {
                continue;
            }
            if (!playerOnSide(level, hitBe, PassageStore.owner(be))) {
                continue;
            }
            FieldShell shell = Fields.at(level, be.getBlockPos());
            if (shell != null && FieldExtras.inside(shell, origin)) {
                return true;
            }
        }
        return false;
    }

    public static boolean entityOnSide(ServerLevel level, BlockEntity core, Entity e) {
        return playerOnSide(level, core, com.en001.bulwark.compat.teams.Allies.playerOf(e));
    }

    private static boolean playerOnSide(ServerLevel level, BlockEntity core, UUID who) {
        UUID owner = PassageStore.owner(core);
        if (owner == null || who == null) {
            return false;
        }
        return admits(owner, who, FieldAccessService.trusted(core),
                (x, y) -> com.en001.bulwark.compat.teams.Allies.sameSide(level, x, y));
    }
}
