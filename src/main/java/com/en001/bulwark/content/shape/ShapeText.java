package com.en001.bulwark.content.shape;

import com.en001.bulwark.shape.ShieldTypeDef;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public final class ShapeText {
    private ShapeText() {
    }

    public static MutableComponent name(String id) {
        return Component.translatable("shield_type." + id.replace(':', '.'));
    }

    public static void describe(String id, ShieldTypeDef def, List<Component> tip, boolean numbers) {
        String key = "shield_type." + id.replace(':', '.');
        if (def == null) {
            tip.add(Component.translatable("create_bulwark.shape.unknown").withStyle(ChatFormatting.RED));
            return;
        }
        if (com.en001.bulwark.shape.ShieldTypes.disabled(id) && !def.id().equals(id)) {
            tip.add(Component.translatable("create_bulwark.shape.disabled", name(def.id())).withStyle(ChatFormatting.GOLD));
        }
        tip.add(Component.translatable("create_bulwark.shape.coverage",
                Component.translatable("create_bulwark.coverage." + def.coverage())).withStyle(ChatFormatting.GRAY));
        if (!def.onlyOn().isEmpty()) {
            tip.add(Component.translatable("create_bulwark.shape.only_" + def.onlyOn()).withStyle(ChatFormatting.GOLD));
        }
        tip.add(Component.literal("+ ").append(Component.translatable(key + ".pros")).withStyle(ChatFormatting.GREEN));
        tip.add(Component.literal("- ").append(Component.translatable(key + ".cons")).withStyle(ChatFormatting.RED));
        for (ShieldTypeDef.Perk perk : def.perks()) {
            String pk = "perk." + perk.id().replace(':', '.');
            tip.add(Component.translatable("create_bulwark.shape.perk", PerkCardItem.perkName(perk.id()))
                    .withStyle(ChatFormatting.GOLD));
            if (numbers) {
                tip.add(Component.literal("  ").append(Component.translatable(pk + ".desc")).withStyle(ChatFormatting.GRAY));
            }
        }
        if (!numbers) {
            tip.add(Component.translatable("create_bulwark.shape.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        mul(tip, "integrity", def.integrity(), true);
        mul(tip, "regen", def.regen(), true);
        mul(tip, "sustain", def.sustain(), false);
        mul(tip, "heat", def.heat(), false);
        mul(tip, "spool", def.spool(), false);
        for (Map.Entry<String, Double> e : new TreeMap<>(def.resist()).entrySet()) {
            String type = e.getKey().substring(e.getKey().indexOf(':') + 1);
            double v = e.getValue();
            tip.add(Component.translatable("create_bulwark.shape.mod.resist",
                    Component.translatable("create_bulwark.damage_type." + type), fmt(v))
                    .withStyle(v < 1 ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        if (def.weakZone() != null && def.weakMul() > 1) {
            tip.add(Component.translatable("create_bulwark.shape.mod.weak_zone",
                    Component.translatable("create_bulwark.zone." + def.weakZone().name().toLowerCase(Locale.ROOT)), fmt(def.weakMul()))
                    .withStyle(ChatFormatting.RED));
        }
        if (def.porous()) {
            tip.add(Component.translatable("create_bulwark.shape.mod.porous", fmt(def.porousMaxDamage())).withStyle(ChatFormatting.YELLOW));
        }
        if (def.layered()) {
            tip.add(Component.translatable("create_bulwark.shape.mod.layers", Math.round(def.spill() * 100) + "%").withStyle(ChatFormatting.YELLOW));
        }
        if (def.maxRadius() > 0) {
            tip.add(Component.translatable("create_bulwark.shape.mod.max_radius", fmt(def.maxRadius())).withStyle(ChatFormatting.YELLOW));
        }
    }

    private static void mul(List<Component> tip, String what, double v, boolean higherIsBetter) {
        if (Math.abs(v - 1.0) < 1e-6) {
            return;
        }
        boolean good = higherIsBetter ? v > 1 : v < 1;
        tip.add(Component.translatable("create_bulwark.shape.mod." + what, fmt(v)).withStyle(good ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "");
    }
}
