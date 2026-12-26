package com.en001.bulwark.client;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.shape.PerkCardItem;
import com.en001.bulwark.content.shape.ShapeCardItem;
import com.en001.bulwark.core.CardIcons;
import com.en001.bulwark.registry.ShapeRegistry;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Bulwark.MOD_ID, value = Dist.CLIENT)
final class CardModels {
    private CardModels() {
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemProperties.register(ShapeRegistry.PERK_CARD.get(), ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "perk"),
                    (stack, level, entity, seed) -> CardIcons.property(CardIcons.PERKS, PerkCardItem.perkId(stack)));
            ItemProperties.register(ShapeRegistry.SHAPE_CARD.get(), ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "shape"),
                    (stack, level, entity, seed) -> CardIcons.property(CardIcons.SHAPES, ShapeCardItem.type(stack)));
        });
    }
}
