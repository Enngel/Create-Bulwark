package com.en001.bulwark.mixin.optical;

import com.en001.bulwark.compat.create.CreateAddons;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.lpcamors.optical.blocks.optical_source.GenericOpticalSourceBlockEntity")
public abstract class OpticalBeamMixin {
    @WrapOperation(method = "propagate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/BlockPos;relative(Lnet/minecraft/core/Direction;)Lnet/minecraft/core/BlockPos;"))
    private BlockPos bulwark$step(BlockPos from, Direction dir, Operation<BlockPos> original) {
        BlockPos to = original.call(from, dir);
        CreateAddons.opticalStep(((BlockEntity) (Object) this).getLevel(), from, to);
        return to;
    }

    @WrapOperation(method = "propagate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState bulwark$shieldWall(Level level, BlockPos pos, Operation<BlockState> original) {
        return CreateAddons.opticalBlocked(pos) ? Blocks.TINTED_GLASS.defaultBlockState() : original.call(level, pos);
    }
}
