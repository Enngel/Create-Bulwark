package com.en001.bulwark.client;

import com.en001.bulwark.Bulwark;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.util.TriState;

@EventBusSubscriber(modid = Bulwark.MOD_ID, value = Dist.CLIENT)
final class ModuleLighting {
    private ModuleLighting() {
    }

    @SubscribeEvent
    static void onModelsBaked(ModelEvent.ModifyBakingResult event) {
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(Bulwark.MOD_ID)) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (isDarkInside(state)) {
                    event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state), (id, model) -> new Smooth(model));
                }
            }
        }
    }

    private static boolean isDarkInside(BlockState state) {
        EmptyBlockGetter nowhere = EmptyBlockGetter.INSTANCE;
        return state.getLightEmission(nowhere, BlockPos.ZERO) > 0
                && state.getLightBlock(nowhere, BlockPos.ZERO) >= nowhere.getMaxLightLevel();
    }

    private static final class Smooth extends BakedModelWrapper<BakedModel> {
        private Smooth(BakedModel model) {
            super(model);
        }

        @Override
        public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType renderType) {
            return TriState.TRUE;
        }
    }
}
