package com.en001.bulwark.client;

import com.en001.bulwark.Bulwark;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

public final class ItemTooltips {
    private ItemTooltips() {
    }

    static void register() {
        int n = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            var id = BuiltInRegistries.ITEM.getKey(item);
            if (Bulwark.MOD_ID.equals(id.getNamespace()) && TooltipModifier.REGISTRY.get(item) == null) {
                TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
                        .andThen(TooltipModifier.mapNull(KineticStats.create(item))));
                n++;
            }
        }
        Bulwark.LOG.debug("[Bulwark] item summaries registered for {} items", n);
    }
}
