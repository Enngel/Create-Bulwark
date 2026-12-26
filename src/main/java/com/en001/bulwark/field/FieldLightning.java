package com.en001.bulwark.field;

import com.en001.bulwark.field.FieldShell;
import com.en001.bulwark.field.Fields;
import com.en001.bulwark.field.ShellHit;
import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.Map;
import java.util.Optional;

@EventBusSubscriber(modid = Bulwark.MOD_ID)
public final class FieldLightning {
    private FieldLightning() {
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof LightningBolt bolt) || !(event.getLevel() instanceof ServerLevel level)
                || event.loadedFromDisk()) {
            return;
        }
        try {
            Vec3 at = bolt.position();
            BlockPos viaRod = collectorCore(level, BlockPos.containing(at.x, at.y - 0.5, at.z));
            if (viaRod != null) {
                absorb(level, bolt, viaRod, at, false);
                return;
            }
            for (FieldShell shell : Fields.in(level)) {
                BlockPos core = shell.generator();
                AABB box = shell.bounds();
                if (box == null || at.x < box.minX - 1 || at.x > box.maxX + 1 || at.z < box.minZ - 1 || at.z > box.maxZ + 1) {
                    continue;
                }
                Optional<ShellHit> hit = shell.clipInstant(new Vec3(at.x, Math.max(at.y, box.maxY) + 64, at.z), at.add(0, -0.5, 0));
                if (hit.isEmpty()) {
                    continue;
                }
                CoreAssembly a = CoreAssembly.of(level, core);
                if (a == null || !a.linked() || !a.state().projecting()) {
                    continue;
                }
                Vec3 where = hit.get().world();
                absorb(level, bolt, core, where != null ? where : at, true);
                return;
            }
        } catch (Throwable t) {
            ImpactHooks.warnOnce(t);
        }
    }

    private static void absorb(ServerLevel level, LightningBolt bolt, BlockPos core, Vec3 where, boolean shell) {
        BlockEntity be = level.getBlockEntity(core);
        if (!(be instanceof BulwarkCoreHolder holder)) {
            return;
        }
        holder.bulwark$assembly().absorbLightning(level, be, holder, where, shell);
        if (shell) {
            bolt.setVisualOnly(true);
            bolt.setPos(where.x, where.y, where.z);
        }
    }

    static BlockPos collectorCore(ServerLevel level, BlockPos struck) {
        BlockPos rod = level.getBlockState(struck).getBlock() instanceof LightningRodBlock ? struck
                : level.getBlockState(struck.below()).getBlock() instanceof LightningRodBlock ? struck.below() : null;
        if (rod == null) {
            return null;
        }
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(rod.relative(d)) instanceof BulwarkModule m && m.bulwark$type() == ModuleType.LIGHTNING_COLLECTOR
                    && m.bulwark$core() != null) {
                CoreAssembly a = CoreAssembly.of(level, m.bulwark$core());
                if (a != null && a.linked()) {
                    return m.bulwark$core();
                }
            }
        }
        return null;
    }
}
