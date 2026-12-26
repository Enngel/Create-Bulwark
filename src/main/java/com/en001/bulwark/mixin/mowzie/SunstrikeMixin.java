package com.en001.bulwark.mixin.mowzie;

import com.en001.bulwark.field.Sunstrike;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "com.bobmowzie.mowziesmobs.server.entity.effects.EntitySunstrike")
public abstract class SunstrikeMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;canSeeSkyFromBelowWater(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean bulwark$shieldsAreARoof(Level level, BlockPos pos) {
        return Sunstrike.seesSky((Entity) (Object) this, level.canSeeSkyFromBelowWater(pos));
    }
}
