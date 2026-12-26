package com.en001.bulwark.mixin.cbc;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Position;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.he_shell.HEShellProjectile", remap = false)
public abstract class HeShellDetonationMixin {
    @Unique
    private boolean bulwark$detonationStarted;

    @WrapMethod(method = "detonate(Lnet/minecraft/core/Position;)V")
    private void bulwark$detonateOnce(Position impact, Operation<Void> original) {
        Entity shell = (Entity) (Object) this;
        if (!(shell.level() instanceof ServerLevel)) {
            original.call(impact);
            return;
        }
        if (bulwark$detonationStarted) {
            return;
        }
        bulwark$detonationStarted = true;
        original.call(impact);
        if (!shell.isRemoved()) {
            shell.discard();
        }
    }
}
