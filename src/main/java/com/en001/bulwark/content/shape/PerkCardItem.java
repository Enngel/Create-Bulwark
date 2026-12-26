package com.en001.bulwark.content.shape;

import com.en001.bulwark.registry.ShapeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public final class PerkCardItem extends Item {
    public PerkCardItem(Properties properties) {
        super(properties);
    }

    public static String perkId(ItemStack stack) {
        ResourceLocation id = stack.get(ShapeRegistry.SHIELD_PERK.get());
        return stack.getItem() instanceof PerkCardItem && id != null ? id.toString() : "";
    }

    public static ItemStack of(String perkId) {
        ItemStack stack = new ItemStack(ShapeRegistry.PERK_CARD.get());
        stack.set(ShapeRegistry.SHIELD_PERK.get(), ResourceLocation.parse(perkId));
        return stack;
    }

    public static Component perkName(String id) {
        return Component.translatableWithFallback(langKey(id), id);
    }

    private static String langKey(String id) {
        return "perk." + id.replace(':', '.');
    }

    @Override
    public Component getName(ItemStack stack) {
        String id = perkId(stack);
        return id.isEmpty() ? super.getName(stack)
                : Component.translatable("item.create_bulwark.perk_card.named", perkName(id));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String id = perkId(stack);
        if (!id.isEmpty()) {
            Component description = Component.translatableWithFallback(langKey(id) + ".desc", "");
            if (!description.getString().isBlank()) {
                tooltip.add(description.copy().withStyle(ChatFormatting.GRAY));
            }
            tooltip.add(Component.translatable("item.create_bulwark.perk_card.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
