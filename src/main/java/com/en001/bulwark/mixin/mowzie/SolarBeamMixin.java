package com.en001.bulwark.mixin.mowzie;

import com.en001.bulwark.field.SolarBeam;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.bobmowzie.mowziesmobs.server.entity.effects.EntitySolarBeam")
public abstract class SolarBeamMixin {
    @Redirect(method = "raytraceEntities", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult bulwark$shieldsStopTheBeam(Level level, ClipContext ctx) {
        return SolarBeam.stopAtShields(level, ctx, level.clip(ctx));
    }
}
