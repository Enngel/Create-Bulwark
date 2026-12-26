package com.en001.bulwark.content.shape;

import com.en001.bulwark.registry.ShapeRegistry;
import com.en001.bulwark.shape.ShieldTypeDef;
import com.en001.bulwark.shape.ShieldTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class ShapeCardItem extends Item {
    public ShapeCardItem(Properties properties) {
        super(properties);
    }

    public static String type(ItemStack stack) {
        ResourceLocation rl = stack.get(ShapeRegistry.SHAPE_TYPE.get());
        return rl == null ? null : rl.toString();
    }

    public static ItemStack of(String typeId) {
        ItemStack s = new ItemStack(ShapeRegistry.SHAPE_CARD.get());
        ResourceLocation rl = ResourceLocation.tryParse(typeId);
        if (rl != null) {
            s.set(ShapeRegistry.SHAPE_TYPE.get(), rl);
        }
        return s;
    }

    @Override
    public Component getName(ItemStack stack) {
        String id = type(stack);
        if (id == null) {
            return Component.translatable("item.create_bulwark.shape_card.blank");
        }
        return Component.translatable("item.create_bulwark.shape_card.named", Component.translatable("shield_type." + id.replace(':', '.')));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        String id = type(stack);
        if (id == null) {
            tooltip.add(Component.translatable("item.create_bulwark.shape_card.blank_hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        ShieldTypeDef def = ShieldTypes.get(id);
        ShapeText.describe(id, def, tooltip, flag.hasShiftDown());
        if (flag.isAdvanced()) {
            tooltip.add(Component.literal(id).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
