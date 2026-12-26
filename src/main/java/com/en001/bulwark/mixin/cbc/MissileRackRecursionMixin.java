package com.en001.bulwark.mixin.cbc;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

@Mixin(targets = "com.example.cbcenhancedshells.rack.MissileRackHeadBlock", remap = false)
public abstract class MissileRackRecursionMixin {
    private static final ReentryGuard<Alignment> BULWARK$ACTIVE = new ReentryGuard<>();
    private static final AtomicBoolean BULWARK$WARNED = new AtomicBoolean();

    @WrapMethod(method = "alignTubes(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)V")
    private static void bulwark$guardRecursiveAlignment(Level level, BlockPos pos, Direction direction, Operation<Void> original) {
        Alignment key = new Alignment(level, pos.immutable(), direction);
        if (!BULWARK$ACTIVE.enter(key)) {
            if (BULWARK$WARNED.compareAndSet(false, true)) {
                LoggerFactory.getLogger("create_bulwark").warn(
                        "[Bulwark] Prevented recursive CBC Enhanced Shells missile-rack alignment at {}", pos);
            }
            return;
        }
        try {
            original.call(level, pos, direction);
        } finally {
            BULWARK$ACTIVE.exit(key);
        }
    }

    private record Alignment(Level level, BlockPos pos, Direction direction) {
    }

    static final class ReentryGuard<K> {
        private final ThreadLocal<Set<K>> active = ThreadLocal.withInitial(HashSet::new);

        boolean enter(K key) {
            return active.get().add(key);
        }

        void exit(K key) {
            Set<K> current = active.get();
            current.remove(key);
            if (current.isEmpty()) {
                active.remove();
            }
        }
    }
}
