package com.en001.bulwark.compat.jade;

import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.content.module.SmartModuleBlockEntity;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

public final class FieldJadeProvider implements IBlockComponentProvider {
    public static final FieldJadeProvider INSTANCE = new FieldJadeProvider();
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath("create_bulwark", "field");

    private static long lastAsk;

    private FieldJadeProvider() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        BlockEntity be = accessor.getBlockEntity();
        BlockPos core;
        if (be instanceof BulwarkModule m) {
            core = m.bulwark$field();
            if (core == null) {
                tooltip.add(Component.translatable("create_bulwark.jade.not_linked").withStyle(ChatFormatting.GOLD));
                return;
            }
        } else {
            BlockEntity main = be instanceof com.en001.bulwark.core.BulwarkCoreHolder ? be
                    : com.en001.bulwark.registry.GeneratorRegistry.mainEntity(accessor.getLevel(), accessor.getPosition());
            if (main == null) {
                return;
            }
            core = main.getBlockPos();
        }
        if (be instanceof BulwarkModule) {
            tooltip.add(Component.translatable("create_bulwark.jade.generator", core.getX() + ", " + core.getY() + ", " + core.getZ())
                    .withStyle(ChatFormatting.GRAY));
        }
        if (be instanceof SmartModuleBlockEntity m) {
            m.brief().forEach(c -> tooltip.add(c.copy().withStyle(ChatFormatting.AQUA)));
        }
        if (be instanceof com.en001.bulwark.content.anchor.FieldAnchorBlockEntity anchor) {
            tooltip.add(com.en001.bulwark.client.AnchorText.supply(anchor));
        }
        CoreStatusPayload p = ClientCoreCache.get(core);
        if (p == null || !p.bulwark()) {
            long now = System.currentTimeMillis();
            if (now - lastAsk > 2000) {
                lastAsk = now;
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                        new com.en001.bulwark.network.CoreStatusRequestPayload(accessor.getPosition()));
            }
            return;
        }
        CoreState state = CoreState.byId(p.state());
        MutableComponent line = Component.translatable(state.key()).withStyle(color(state));
        if (p.has(CoreStatusPayload.FLAG_POOL) && p.maxIntegrity() > 0) {
            line.append(Component.literal(String.format(Locale.ROOT, "  %.0f%%", p.integrity() / p.maxIntegrity() * 100.0))
                    .withStyle(ChatFormatting.WHITE));
        }
        tooltip.add(Component.translatable("create_bulwark.jade.field").withStyle(ChatFormatting.GRAY).append(line));
        if (p.tuning() > 0) {
            tooltip.add(Component.translatable("create_bulwark.tuning.goggles",
                    Component.translatable("create_bulwark.tuning." + com.en001.bulwark.core.Tuning.byId(p.tuning()).id()))
                    .withStyle(ChatFormatting.AQUA));
        }
        if (p.upkeepFe() > 0) {
            MutableComponent fe = Component.translatable("create_bulwark.jade.upkeep", String.format(Locale.ROOT, "%.0f", p.upkeepFe()))
                    .withStyle(ChatFormatting.GOLD);
            if (Math.abs(p.power() - 1f) > 0.01f) {
                fe.append(Component.literal("  ")).append(Component.translatable("create_bulwark.energy.goggles_power",
                        String.format(Locale.ROOT, "%.2f", p.power())).withStyle(ChatFormatting.GOLD));
            }
            tooltip.add(fe);
            if (p.energyFunded() < 0.999f) {
                tooltip.add(Component.translatable("create_bulwark.energy.starving").withStyle(ChatFormatting.RED));
            }
        }
    }

    private static ChatFormatting color(CoreState s) {
        return switch (s) {
            case ONLINE -> ChatFormatting.GREEN;
            case STRAINED, COLD_START -> ChatFormatting.YELLOW;
            case CRITICAL, LOCKOUT -> ChatFormatting.RED;
            default -> ChatFormatting.GRAY;
        };
    }
}
