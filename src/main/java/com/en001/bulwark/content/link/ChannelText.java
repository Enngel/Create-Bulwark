package com.en001.bulwark.content.link;

import com.en001.bulwark.core.Protocol;
import com.en001.bulwark.core.SectorModel;
import com.en001.bulwark.core.io.FieldIo;
import com.en001.bulwark.core.io.FieldLinks;
import com.en001.bulwark.core.io.IoChannel;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

public final class ChannelText {
    private ChannelText() {
    }

    public static void add(List<Component> tooltip, IoChannel ch, int strength) {
        tooltip.add(indent(Component.translatable(ch.input() ? "create_bulwark.link.goggles.receives" : "create_bulwark.link.goggles.sends",
                Component.translatable(ch.key())).withStyle(ChatFormatting.AQUA)));
        tooltip.add(indent(Component.translatable("create_bulwark.link.goggles.strength", strength).withStyle(ChatFormatting.GRAY)));
        Component meaning = meaning(ch, strength);
        if (meaning != null) {
            tooltip.add(indent(meaning.copy().withStyle(ChatFormatting.WHITE)));
        }
        tooltip.add(indent(Component.translatable("create_bulwark.link.range." + ch.id()).withStyle(ChatFormatting.DARK_GRAY)));
    }

    public static Component brief(IoChannel ch, int strength) {
        return Component.translatable(ch.key()).append(": " + strength);
    }

    private static Component meaning(IoChannel ch, int s) {
        return switch (ch) {
            case POWER -> s <= 0 ? Component.translatable("create_bulwark.link.value.core_power")
                    : Component.translatable("create_bulwark.link.value.power", String.format(Locale.ROOT, "%.2f", FieldIo.sizeFor(s)));
            case SIZE -> s <= 0 ? Component.translatable("create_bulwark.link.value.lens_size")
                    : Component.translatable("create_bulwark.link.value.size", String.format(Locale.ROOT, "%.2f", FieldIo.sizeFor(s)));
            case STYLE -> {
                String id = FieldIo.preset(FieldLinks.styles(), s);
                yield id == null ? Component.translatable("create_bulwark.link.value.projector_style")
                        : Component.translatable("create_bulwark.link.value.style", Component.translatable("style." + id.replace(':', '.')));
            }
            case TYPE -> {
                String id = FieldIo.preset(FieldLinks.types(), s);
                yield id == null ? Component.translatable("create_bulwark.link.value.lens_type")
                        : Component.translatable("create_bulwark.link.value.type", Component.translatable("shield_type." + id.replace(':', '.')));
            }
            case BOOST_SIDE -> s <= 0 ? null : Component.translatable("create_bulwark.link.value.boost_side",
                    Component.translatable("create_bulwark.sector." + SectorModel.IDS[Math.min(SectorModel.COUNT, s) - 1]));
            case PROTOCOL -> s <= 0 ? Component.translatable("create_bulwark.link.value.own_protocol")
                    : Component.translatable("create_bulwark.protocol.goggles",
                    Component.translatable("create_bulwark.protocol." + FieldIo.preset(List.of(Protocol.values()), s).id()));
            default -> null;
        };
    }

    static Component indent(Component c) {
        return Component.literal("    ").append(c);
    }
}
