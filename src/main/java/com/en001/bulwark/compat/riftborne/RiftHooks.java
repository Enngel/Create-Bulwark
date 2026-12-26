package com.en001.bulwark.compat.riftborne;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreRegistry;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Objects;

public final class RiftHooks {
    private RiftHooks() {
    }

    public static void beforeJump(ServerLevel level, BlockPos enginePos) {
        try {
            SubLevelAccess ship = SableCompanion.INSTANCE.getContaining(level, enginePos);
            if (ship == null) {
                return;
            }
            int n = 0;
            for (BlockEntity be : CoreRegistry.in(level)) {
                if (be instanceof BulwarkCoreHolder h && h.bulwark$assembly().linked()
                        && Objects.equals(SableCompanion.INSTANCE.getContaining(level, be.getBlockPos()), ship)) {
                    h.bulwark$assembly().onRiftJump(level, be, h);
                    n++;
                }
            }
            if (n > 0) {
                Bulwark.LOG.info("[Bulwark] Rift jump from {}: {} field(s) in phase transit", enginePos.toShortString(), n);
            }
        } catch (Throwable t) {
            Bulwark.LOG.warn("[Bulwark] Riftborne hook failed: {}", t.toString());
        }
    }
}
