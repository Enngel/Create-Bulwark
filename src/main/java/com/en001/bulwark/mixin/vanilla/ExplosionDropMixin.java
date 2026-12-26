package com.en001.bulwark.mixin.vanilla;

import com.en001.bulwark.compat.cbc.CannonBlasts;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockBehaviour.class)
public abstract class ExplosionDropMixin {
    @WrapOperation(method = "onExplosionHit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;canDropFromExplosion(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/Explosion;)Z"))
    private boolean bulwark$noDropsFromCannons(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion,
                                               Operation<Boolean> original) {
        if (level instanceof ServerLevel && CannonBlasts.dropsNothing(explosion)) {
            return false;
        }
        return original.call(state, level, pos, explosion);
    }
}
