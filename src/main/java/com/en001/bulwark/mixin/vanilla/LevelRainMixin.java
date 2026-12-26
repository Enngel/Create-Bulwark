package com.en001.bulwark.mixin.vanilla;

import com.en001.bulwark.core.WeatherCover;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelRainMixin {
    @Inject(method = "isRainingAt", at = @At("RETURN"), cancellable = true)
    private void bulwark$fieldRoof(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && WeatherCover.covered((Level) (Object) this, pos)) {
            cir.setReturnValue(false);
        }
    }
}
