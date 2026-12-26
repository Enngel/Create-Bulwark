package com.en001.bulwark.content.module;

import com.en001.bulwark.registry.BulwarkRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class StyleCardItem extends Item {
    public StyleCardItem(Properties properties) {
        super(properties);
    }

    public static String style(ItemStack stack) {
        ResourceLocation rl = stack.get(BulwarkRegistry.STYLE.get());
        return rl == null ? null : com.en001.bulwark.visual.StyleIds.canonical(rl.toString());
    }

    public static ItemStack of(String styleId) {
        ItemStack s = new ItemStack(BulwarkRegistry.STYLE_CARD.get());
        ResourceLocation rl = ResourceLocation.tryParse(styleId);
        if (rl != null) {
            s.set(BulwarkRegistry.STYLE.get(), rl);
        }
        return s;
    }

    @Override
    public Component getName(ItemStack stack) {
        String id = style(stack);
        if (id == null) {
            return Component.translatable("item.create_bulwark.style_card.blank");
        }
        return Component.translatable("item.create_bulwark.style_card.named", Component.translatable("style." + id.replace(':', '.')));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        String id = style(stack);
        tooltip.add(Component.translatable(id == null ? "item.create_bulwark.style_card.blank_hint" : "item.create_bulwark.style_card.hint")
                .withStyle(ChatFormatting.GRAY));
        if (id != null && flag.isAdvanced()) {
            tooltip.add(Component.literal(id).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
