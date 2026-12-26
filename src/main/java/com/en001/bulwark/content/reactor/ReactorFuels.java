package com.en001.bulwark.content.reactor;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.registry.ReactorRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

public final class ReactorFuels {
    private static final Map<FuelGrade, TagKey<Item>> TAGS = new EnumMap<>(FuelGrade.class);

    static {
        for (FuelGrade g : FuelGrade.values()) {
            TAGS.put(g, TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "reactor_fuel/" + g.id())));
        }
    }

    private ReactorFuels() {
    }

    public static TagKey<Item> tag(FuelGrade grade) {
        return TAGS.get(grade);
    }

    public static FuelGrade grade(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (FuelGrade g : FuelGrade.values()) {
            if (stack.is(TAGS.get(g))) {
                return g;
            }
        }
        return null;
    }

    public static ItemStack spent(FuelGrade grade) {
        return switch (grade) {
            case CRUDE -> ReactorRegistry.CLINKER.asStack();
            case CLAD -> ReactorRegistry.SPENT_FUEL_ROD.asStack();
            case RESONANT -> ReactorRegistry.SPENT_RESONANT_ROD.asStack();
        };
    }
}
