package com.en001.bulwark.content.module;

import com.en001.bulwark.Bulwark;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

@EventBusSubscriber(modid = Bulwark.MOD_ID)
public final class ModuleDamage {
    public static final int MAX = 3;
    private static final Map<ResourceKey<Level>, Set<BlockPos>> CRACKED = new HashMap<>();

    private ModuleDamage() {
    }

    public static boolean damageable(ModuleType t) {
        return t == ModuleType.INTEGRITY_MATRIX || t == ModuleType.REGENERATOR_COIL || t == ModuleType.RADIATOR_FINS
                || t == ModuleType.FLYWHEEL_CAPACITOR || t == ModuleType.FIELD_DYNAMO || t == ModuleType.LIGHTNING_COLLECTOR
                || t == ModuleType.OVERCHARGE_COIL;
    }

    public static double health(int damage) {
        return 1.0 - 0.25 * Math.max(0, Math.min(MAX, damage));
    }

    static int crackStage(int damage) {
        return damage <= 0 ? -1 : Math.min(9, damage * 3);
    }

    private static int crackId(BlockPos p) {
        return -(int) ((p.asLong() * 0x9E3779B97F4A7C15L) >>> 33) - 1;
    }

    public static void showCracks(ServerLevel level, BlockPos pos, int damage) {
        level.destroyBlockProgress(crackId(pos), pos, crackStage(damage));
        Set<BlockPos> set = CRACKED.computeIfAbsent(level.dimension(), k -> new HashSet<>());
        if (damage > 0) {
            set.add(pos.immutable());
        } else {
            set.remove(pos);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Iterator<BlockPos> it = event.getAffectedBlocks().iterator();
        while (it.hasNext()) {
            BlockPos p = it.next();
            if (!(level.getBlockEntity(p) instanceof BulwarkModule m) || !damageable(m.bulwark$type())) {
                continue;
            }
            int d = m.bulwark$damage();
            if (d >= MAX) {
                continue;
            }
            m.bulwark$setDamage(d + 1);
            it.remove();
            showCracks(level, p, d + 1);
            com.en001.bulwark.core.FieldMetrics.inc("module:damaged");
            if (m.bulwark$core() != null && level.getBlockEntity(m.bulwark$core()) instanceof com.en001.bulwark.core.BulwarkCoreHolder h) {
                h.bulwark$assembly().forceSync();
            }
        }
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 300 != 0) {
            return;
        }
        Set<BlockPos> set = CRACKED.get(level.dimension());
        if (set == null || set.isEmpty()) {
            return;
        }
        for (Iterator<BlockPos> it = set.iterator(); it.hasNext(); ) {
            BlockPos p = it.next();
            if (!level.isLoaded(p)) {
                continue;
            }
            if (level.getBlockEntity(p) instanceof BulwarkModule m && m.bulwark$damage() > 0) {
                level.destroyBlockProgress(crackId(p), p, crackStage(m.bulwark$damage()));
            } else {
                level.destroyBlockProgress(crackId(p), p, -1);
                it.remove();
            }
        }
    }
}
