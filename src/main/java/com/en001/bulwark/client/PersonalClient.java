package com.en001.bulwark.client;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.content.personal.PersonalFieldUnitItem;
import com.en001.bulwark.registry.PersonalRegistry;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;

final class PersonalClient {
    private PersonalClient() {
    }

    static void register() {
        ItemProperties.register(PersonalRegistry.UNIT.get(), ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "charged"),
                (stack, level, entity, seed) -> PersonalFieldUnitItem.state(stack).charge() > 0 ? 1f : 0f);
    }
}
