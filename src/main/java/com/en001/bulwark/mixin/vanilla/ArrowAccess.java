package com.en001.bulwark.mixin.vanilla;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractArrow.class)
public interface ArrowAccess {
    @Accessor("inGround")
    boolean bulwark$inGround();
}
