package com.en001.bulwark.mixin.riftborne;

import com.en001.bulwark.compat.riftborne.RiftHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.hazel.create_riftborne.content.rift_engine.jump.JumpExecutor")
public abstract class RiftJumpMixin {
    @Inject(method = "performJump", at = @At("HEAD"))
    private static void bulwark$beforeJump(ServerLevel level, BlockPos enginePos, GlobalPos target, CallbackInfo ci) {
        RiftHooks.beforeJump(level, enginePos);
    }
}
