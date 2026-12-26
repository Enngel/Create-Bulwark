package com.en001.bulwark.mixin.ntgl;

import com.en001.bulwark.compat.ntgl.NtglCompat;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.nukateam.ntgl.common.foundation.entity.ProjectileEntity")
public abstract class NtglProjectileMixin {
    @Inject(method = "rayTraceTargets", at = @At("HEAD"), cancellable = true)
    private void bulwark$shieldsFirst(CallbackInfo ci) {
        if (NtglCompat.stopBeforeRayTrace((Entity) (Object) this)) {
            ci.cancel();
        }
    }
}
