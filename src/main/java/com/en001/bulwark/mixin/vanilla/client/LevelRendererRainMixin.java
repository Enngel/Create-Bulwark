package com.en001.bulwark.mixin.vanilla.client;

import com.en001.bulwark.client.ClientWeather;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererRainMixin {
    @WrapOperation(method = "renderSnowAndRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
    private int bulwark$rainStopsAtField(Level level, Heightmap.Types type, int x, int z, Operation<Integer> original) {
        int h = original.call(level, type, x, z);
        return Math.max(h, ClientWeather.roof(level, x, z));
    }

    @WrapOperation(method = "tickRain", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/LevelReader;getHeightmapPos(Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"))
    private BlockPos bulwark$splashOnField(LevelReader reader, Heightmap.Types type, BlockPos pos, Operation<BlockPos> original) {
        BlockPos p = original.call(reader, type, pos);
        if (reader instanceof Level level) {
            int roof = ClientWeather.roof(level, p.getX(), p.getZ());
            if (roof > p.getY()) {
                return new BlockPos(p.getX(), roof, p.getZ());
            }
        }
        return p;
    }
}
