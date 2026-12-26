package com.en001.bulwark.mixin.cec;

import com.en001.bulwark.field.CecLaser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.arsenalists.createenergycannons.content.cannons.laser.MountedLaserCannonContraption")
public abstract class CecLaserMixin {
    @Redirect(method = "fireShot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult bulwark$shieldsStopTheLaser(ServerLevel level, ClipContext ctx) {
        return CecLaser.stopAtShields(level, ctx, level.clip(ctx), System.identityHashCode(this));
    }
}
