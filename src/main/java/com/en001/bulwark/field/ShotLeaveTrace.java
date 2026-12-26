package com.en001.bulwark.field;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.damage.ProfileManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

@EventBusSubscriber(modid = Bulwark.MOD_ID)
public final class ShotLeaveTrace {
    private ShotLeaveTrace() {
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        Entity e = event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel level) || !BulwarkConfig.get(BulwarkConfig.DEBUG_MIRROR_TRACE)
                || !(e instanceof net.minecraft.world.entity.projectile.Projectile)) {
            return;
        }
        ProfileManager.Profile p = ProfileManager.resolve(e);
        boolean explosive = p != null && ProfileManager.EXPLOSIVE.equals(p.type());
        if (!explosive && !CannonShells.isCannon(e)) {
            return;
        }
        com.en001.bulwark.core.FieldMetrics.inc("shot:left");
        StringBuilder who = new StringBuilder();
        int n = 0;
        for (StackTraceElement f : new Throwable().getStackTrace()) {
            String c = f.getClassName();
            if (c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("net.neoforged.bus") || c.contains("ShotLeaveTrace")
                    || c.startsWith("net.minecraft.world.level.entity.") || c.startsWith("net.neoforged.neoforge.common.NeoForge")) {
                continue;
            }
            who.append(n == 0 ? "" : " < ").append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(f.getMethodName());
            if (++n >= 8) {
                break;
            }
        }
        Bulwark.LOG.info("[Bulwark shell-trace] tick={} entity={} type={} step=left-world reason={} pos={} vel={} by={}",
                level.getGameTime(), e.getId(), net.minecraft.world.entity.EntityType.getKey(e.getType()), e.getRemovalReason(),
                e.position(), e.getDeltaMovement(), who);
    }
}
