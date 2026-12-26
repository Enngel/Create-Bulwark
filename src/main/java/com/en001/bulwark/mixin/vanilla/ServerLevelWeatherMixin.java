package com.en001.bulwark.mixin.vanilla;

import com.en001.bulwark.field.FieldExtras;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
public abstract class ServerLevelWeatherMixin {
    @Inject(method = "tickPrecipitation", at = @At("HEAD"), cancellable = true)
    private void bulwark$noSnowInside(BlockPos pos, CallbackInfo ci) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (self.isRaining() && FieldExtras.covered(self, self.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos))) {
            ci.cancel();
        }
    }

    @Inject(method = "findLightningTargetAround", at = @At("RETURN"), cancellable = true)
    private void bulwark$strikeTheField(BlockPos around, CallbackInfoReturnable<BlockPos> cir) {
        BlockPos moved = FieldExtras.lightning((ServerLevel) (Object) this, cir.getReturnValue());
        if (moved != null) {
            cir.setReturnValue(moved);
        }
    }
}
