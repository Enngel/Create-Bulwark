package com.en001.bulwark.field;

import com.en001.bulwark.compat.teams.Allies;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.shape.PerkAbility;
import com.en001.bulwark.shape.ShieldTypeDef.Perk;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PerkAuras {
    private static final int MOST = 64;
    private static final int FRESH = 25;

    private static final Map<ResourceKey<Level>, Map<BlockPos, Long>> FEATHER = new HashMap<>(), SILENT = new HashMap<>();

    private PerkAuras() {
    }

    public static void clear() {
        FEATHER.clear();
        SILENT.clear();
    }

    public static void tick(ServerLevel level, BlockEntity be, CoreAssembly core, Perk perk, long now) {
        try {
            switch (perk.ability()) {
                case SENTRY -> sentry(level, be, core, perk, now);
                case HEARTH -> hearth(level, be, core, perk, now);
                case FEATHER -> mark(FEATHER, level, be.getBlockPos(), now);
                case SILENT -> {
                    if (core.payAura(perk.param("upkeep", 40), now)) {
                        core.perkOnUntil(now + FRESH);
                        mark(SILENT, level, be.getBlockPos(), now);
                    }
                }
                default -> {
                }
            }
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
    }

    private static void mark(Map<ResourceKey<Level>, Map<BlockPos, Long>> map, ServerLevel level, BlockPos pos, long now) {
        map.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(pos.immutable(), now);
    }

    static boolean friend(ServerLevel level, UUID owner, LivingEntity e) {
        if (e instanceof AbstractVillager) {
            return true;
        }
        boolean person = e instanceof Player || e instanceof OwnableEntity o && o.getOwnerUUID() != null;
        return person && (owner == null || Allies.isAlly(level, owner, e));
    }

    private static void sentry(ServerLevel level, BlockEntity be, CoreAssembly core, Perk perk, long now) {
        FieldShell shell = Fields.at(level, be.getBlockPos());
        AABB box = shell == null ? null : shell.bounds();
        if (box == null) {
            return;
        }
        double range = Math.min(48, perk.param("range", 12));
        UUID owner = PassageStore.owner(be);
        List<LivingEntity> found = level.getEntitiesOfClass(LivingEntity.class, box.inflate(range), e -> e.isAlive() && !e.isSpectator()
                && (e instanceof Enemy || owner != null && e instanceof Player p && !p.isCreative() && !Allies.isAlly(level, owner, p)
                && shell.contains(p.getBoundingBox().getCenter())));
        if (found.isEmpty() || !core.payAura(perk.param("upkeep", 40), now)) {
            return;
        }
        core.perkOnUntil(now + FRESH);
        for (int i = 0; i < Math.min(MOST, found.size()); i++) {
            found.get(i).addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
        }
    }

    private static void hearth(ServerLevel level, BlockEntity be, CoreAssembly core, Perk perk, long now) {
        if (core.ticksSinceHit(now) < perk.param("calm", 10) * 20) {
            return;
        }
        FieldShell shell = Fields.at(level, be.getBlockPos());
        AABB box = shell == null ? null : shell.bounds();
        if (box == null) {
            return;
        }
        UUID owner = PassageStore.owner(be);
        List<LivingEntity> hurt = level.getEntitiesOfClass(LivingEntity.class, box, e -> e.isAlive() && !e.isSpectator()
                && e.getHealth() < e.getMaxHealth() && friend(level, owner, e) && shell.contains(e.getBoundingBox().getCenter()));
        hurt.sort(java.util.Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth()));
        for (int i = 0; i < Math.min(MOST, hurt.size()); i++) {
            LivingEntity e = hurt.get(i);
            if (!core.payAura(perk.param("pulse", 60), now)) {
                return;
            }
            core.perkOnUntil(now + FRESH);
            e.heal((float) perk.param("heal", 1));
            level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.2, e.getZ(), 1, 0.2, 0.1, 0.2, 0);
        }
    }

    public static void onFall(LivingFallEvent event) {
        LivingEntity e = event.getEntity();
        if (!(e.level() instanceof ServerLevel level) || event.getDistance() * event.getDamageMultiplier() <= 3.0f) {
            return;
        }
        Map<BlockPos, Long> fields = FEATHER.get(level.dimension());
        if (fields == null || fields.isEmpty()) {
            return;
        }
        try {
            long now = level.getGameTime();
            fields.values().removeIf(t -> now - t > FRESH || t > now);
            Vec3 at = e.getBoundingBox().getCenter();
            for (BlockPos pos : fields.keySet()) {
                CoreAssembly core = at(level, pos, PerkAbility.FEATHER);
                FieldShell shell = core == null ? null : Fields.at(level, pos);
                if (shell == null || !shell.contains(at) || !friend(level, PassageStore.owner(level.getBlockEntity(pos)), e)) {
                    continue;
                }
                double blocks = Math.min(100, event.getDistance() - 3.0);
                if (core.payAura(core.shape().perk().param("pulse", 40) * blocks, now)) {
                    core.perkUsed(now);
                    event.setCanceled(true);
                    level.sendParticles(ParticleTypes.CLOUD, e.getX(), e.getY() + 0.1, e.getZ(), 12, 0.5, 0.05, 0.5, 0.02);
                    level.playSound(null, e.getX(), e.getY(), e.getZ(), com.en001.bulwark.registry.BulwarkSounds.perk(PerkAbility.FEATHER),
                            net.minecraft.sounds.SoundSource.BLOCKS, 0.9f, 0.95f + level.getRandom().nextFloat() * 0.1f);
                    return;
                }
            }
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
    }

    public static void onVisibility(LivingEvent.LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof Player p) || !(p.level() instanceof ServerLevel level)) {
            return;
        }
        Map<BlockPos, Long> fields = SILENT.get(level.dimension());
        if (fields == null || fields.isEmpty()) {
            return;
        }
        try {
            long now = level.getGameTime();
            fields.values().removeIf(t -> now - t > FRESH || t > now);
            for (BlockPos pos : fields.keySet()) {
                CoreAssembly core = at(level, pos, PerkAbility.SILENT);
                FieldShell shell = core == null || !core.perkHides(now) ? null : Fields.at(level, pos);
                AABB box = shell == null ? null : shell.bounds();
                if (box != null && box.inflate(1.0).contains(p.position())) {
                    event.modifyVisibility(core.shape().perk().param("notice", 0.5));
                    return;
                }
            }
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
    }

    private static CoreAssembly at(ServerLevel level, BlockPos pos, PerkAbility ability) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof BulwarkCoreHolder h)) {
            return null;
        }
        CoreAssembly a = h.bulwark$assembly();
        return a.shape().perk() != null && a.shape().perk().ability() == ability && a.state().projecting() ? a : null;
    }
}
