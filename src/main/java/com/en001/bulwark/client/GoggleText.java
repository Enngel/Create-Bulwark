package com.en001.bulwark.client;

import com.en001.bulwark.compat.SelfCheck;
import com.en001.bulwark.content.module.ModuleType;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.HeatBand;
import com.en001.bulwark.network.CoreStatusPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.Locale;

public final class GoggleText {
    private static final String IND = "    ";

    private GoggleText() {
    }

    public static boolean core(BlockPos pos, List<Component> tip, boolean sneaking) {
        CoreStatusPayload p = ClientCoreCache.get(pos);
        if (p == null || !p.bulwark()) {
            if (!SelfCheck.allOk() && sneaking) {
                tip.add(line(Component.translatable("create_bulwark.goggles.selfcheck_failed").withStyle(ChatFormatting.RED)));
                return true;
            }
            return false;
        }
        Locale loc = ClientLang.locale();
        tip.add(line(Component.translatable("create_bulwark.goggles.header").withStyle(ChatFormatting.GRAY)));
        CoreState state = CoreState.byId(p.state());
        net.minecraft.network.chat.MutableComponent stateLine = Component.translatable("create_bulwark.goggles.state").withStyle(ChatFormatting.GRAY)
                .append(Component.translatable(state.key()).withStyle(stateColor(state)));
        int kinetic = p.report().energy().kinetic();
        if ((kinetic & com.en001.bulwark.network.FieldReport.Energy.KINETIC_OVERSTRESSED) != 0) {
            stateLine.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("create_bulwark.state.starving").withStyle(ChatFormatting.RED));
        }
        if ((p.typeFlags() & CoreStatusPayload.TYPE_FIZZLE) != 0) {
            stateLine.append(Component.literal(" · ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("create_bulwark.state.fizzle").withStyle(ChatFormatting.GOLD));
        }
        tip.add(line(stateLine));
        if (p.has(CoreStatusPayload.FLAG_POOL) && p.maxIntegrity() > 0) {
            double pct = p.integrity() / p.maxIntegrity() * 100.0;
            tip.add(line(Component.translatable("create_bulwark.goggles.integrity",
                    fmt(loc, "%,.0f", p.integrity()), fmt(loc, "%,.0f", p.maxIntegrity()), fmt(loc, "%.0f", pct))
                    .withStyle(ChatFormatting.WHITE)));
        }
        classLines(p, loc, tip);
        tip.add(line(Component.translatable("create_bulwark.goggles.fc",
                fmt(loc, "%,.0f", p.fc()), fmt(loc, "%,.0f", p.fcCapacity()), signed(loc, p.fcNetPerSecond()))
                .withStyle(ChatFormatting.AQUA)));
        int payableShots = p.report().payableShots();
        if (payableShots == com.en001.bulwark.network.FieldReport.PAYABLE_SHOTS_FREE) {
            tip.add(line(Component.translatable("create_bulwark.goggles.pulse_shots_free").withStyle(ChatFormatting.GRAY)));
        } else if (payableShots >= 0) {
            tip.add(line(Component.translatable("create_bulwark.goggles.pulse_shots", String.format(loc, "%,d", payableShots))
                    .withStyle(payableShots == 0 ? ChatFormatting.RED : ChatFormatting.GRAY)));
        }
        HeatBand band = HeatBand.values()[Math.max(0, Math.min(HeatBand.values().length - 1, p.band()))];
        tip.add(line(Component.translatable("create_bulwark.goggles.temperature", fmt(loc, "%.1f", p.temperature()))
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(" ("))
                .append(Component.translatable(band.key()).withStyle(bandColor(band)))
                .append(Component.literal(")"))));
        if (p.resonance() > 0.01f) {
            tip.add(line(Component.translatable("create_bulwark.goggles.resonance",
                    fmt(loc, "%.0f", p.resonance() * 100.0)).withStyle(ChatFormatting.LIGHT_PURPLE)));
        }
        if (!p.shapeInUse().isEmpty()) {
            tip.add(line(Component.translatable("create_bulwark.shape.goggles_type",
                    com.en001.bulwark.content.shape.ShapeText.name(p.shapeInUse())).withStyle(ChatFormatting.AQUA)));
            if (Math.abs(p.shapeSize() - 1.0f) > 0.01f) {
                tip.add(line(Component.translatable("create_bulwark.shape.goggles_size", fmt(loc, "%.2f", p.shapeSize()))
                        .withStyle(ChatFormatting.GRAY)));
            }
        }
        if (p.perk() != com.en001.bulwark.shape.PerkAbility.NONE) {
            com.en001.bulwark.shape.ShieldTypeDef type = com.en001.bulwark.shape.ShieldTypes.get(p.shapeInUse());
            for (com.en001.bulwark.shape.ShieldTypeDef.Perk k : type == null ? java.util.List.<com.en001.bulwark.shape.ShieldTypeDef.Perk>of() : type.perks()) {
                if (k.ability() == p.perk()) {
                    tip.add(line(Component.translatable("create_bulwark.shape.goggles_perk",
                            com.en001.bulwark.content.shape.PerkCardItem.perkName(k.id()), fmt(loc, "%.0f", p.classInfo().perkCharge() * 100.0))
                            .withStyle(ChatFormatting.AQUA)));
                }
            }
        }
        com.en001.bulwark.network.FieldReport.Energy en = p.report().energy();
        if (p.upkeepFe() <= 0 && p.feCapacity() > 0) {
            tip.add(line(Component.translatable("create_bulwark.energy.goggles_store", fmt(loc, "%,.0f", p.feStored()),
                    fmt(loc, "%,.0f", p.feCapacity())).withStyle(ChatFormatting.AQUA)));
        }
        if (p.upkeepFe() > 0) {
            float draw = p.upkeepFe() + Math.max(0f, en.burn());
            float balance = en.intake() - draw;
            boolean short_ = balance < -0.5f;
            tip.add(line(Component.translatable("create_bulwark.economy.goggles_draw", fmt(loc, "%,.0f", draw),
                            fmt(loc, "%,.0f", en.intake()), signed(loc, balance))
                    .withStyle(short_ ? ChatFormatting.RED : ChatFormatting.GOLD)));
            Component lasts = en.reserveSeconds() < 0
                    ? Component.translatable(p.feStored() >= p.feCapacity() * 0.98f ? "create_bulwark.economy.store_full" : "create_bulwark.economy.store_filling")
                    : Component.translatable("create_bulwark.economy.store_lasts", fmt(loc, "%,.0f", en.reserveSeconds()));
            tip.add(line(Component.translatable("create_bulwark.economy.goggles_store", fmt(loc, "%,.0f", p.feStored()),
                            fmt(loc, "%,.0f", p.feCapacity()), lasts)
                    .withStyle(en.reserveSeconds() >= 0 && en.reserveSeconds() < 30 ? ChatFormatting.RED : ChatFormatting.AQUA)));
            if (en.governing()) {
                Component what;
                if (en.droppedSides() != 0) {
                    what = Component.translatable("create_bulwark.economy.goggles_brownout_sectors", Integer.bitCount(en.droppedSides() & 0x3F));
                } else if (en.sizeFactor() < 0.999f) {
                    what = Component.translatable("create_bulwark.economy.goggles_brownout_shrink", fmt(loc, "%.0f", en.sizeFactor() * 100.0));
                } else {
                    what = Component.translatable("create_bulwark.economy.goggles_brownout_weaken", fmt(loc, "%.2f", en.runningPower()),
                            fmt(loc, "%.2f", p.power()));
                }
                tip.add(line(what.copy().withStyle(ChatFormatting.YELLOW)));
            } else if (Math.abs(p.power() - 1f) > 0.01f) {
                tip.add(line(Component.translatable("create_bulwark.energy.goggles_power", fmt(loc, "%.2f", en.runningPower()))
                        .withStyle(ChatFormatting.GOLD)));
            }
            if (p.energyFunded() < 0.999f) {
                tip.add(line(Component.translatable("create_bulwark.energy.starving").withStyle(ChatFormatting.RED)));
            }
        }
        if (state == CoreState.LOCKOUT && p.report().collapseReason() != com.en001.bulwark.network.FieldReport.COLLAPSE_NONE) {
            tip.add(line(Component.translatable("create_bulwark.goggles.collapse_reason",
                    Component.translatable(collapseReasonKey(p.report().collapseReason()))).withStyle(ChatFormatting.RED)));
        }
        if (p.tuning() > 0) {
            tip.add(line(Component.translatable("create_bulwark.tuning.goggles",
                    Component.translatable("create_bulwark.tuning." + com.en001.bulwark.core.Tuning.byId(p.tuning()).id()))
                    .withStyle(ChatFormatting.AQUA)));
        }
        if (p.hasSectors()) {
            for (int row = 0; row < 2; row++) {
                net.minecraft.network.chat.MutableComponent l = Component.empty();
                for (int k = 0; k < 3; k++) {
                    int i = row * 3 + k;
                    if (k > 0) {
                        l.append(Component.literal("  "));
                    }
                    l.append(Component.translatable("create_bulwark.sector.short." + com.en001.bulwark.core.SectorModel.IDS[i])
                            .withStyle(ChatFormatting.GRAY));
                    l.append(Component.literal(" "));
                    if (p.sectorDown(i)) {
                        l.append(Component.translatable("create_bulwark.sector.open").withStyle(ChatFormatting.RED));
                    } else {
                        float f = p.sectorFill(i);
                        l.append(Component.literal(Math.round(f * 100) + "%")
                                .withStyle(f < 0.25f ? ChatFormatting.GOLD : f < 0.6f ? ChatFormatting.YELLOW : ChatFormatting.GREEN));
                    }
                }
                tip.add(line(l));
            }
        }
        if (p.coverage() >= 0) {
            boolean full = p.coverage() >= 0.9995;
            tip.add(line(Component.translatable("create_bulwark.shape.goggles_coverage", fmt(loc, "%.1f", p.coverage() * 100.0) + " %")
                    .withStyle(full ? ChatFormatting.GREEN : ChatFormatting.YELLOW)));
        }
        if (state == CoreState.LOCKOUT || state == CoreState.COLD_START) {
            tip.add(line(Component.translatable(state == CoreState.LOCKOUT ? "create_bulwark.goggles.lockout" : "create_bulwark.goggles.cold_start",
                    fmt(loc, "%.1f", p.timer() / 20.0)).withStyle(ChatFormatting.GOLD)));
        }
        if (sneaking) {
            tip.add(line(Component.translatable("create_bulwark.goggles.modules", p.modules()).withStyle(ChatFormatting.GRAY)));
            if (p.upkeepFe() > 0 || p.feCapacity() > 0) {
                com.en001.bulwark.network.FieldReport.Energy e2 = p.report().energy();
                float draw = p.upkeepFe() + Math.max(0f, e2.burn());
                tip.add(line(Component.translatable("create_bulwark.economy.goggles_split", fmt(loc, "%,.0f", p.upkeepFe()),
                        fmt(loc, "%,.0f", e2.burn()), fmt(loc, "%,.0f", e2.fullDraw())).withStyle(ChatFormatting.GRAY)));
                tip.add(line(Component.translatable("create_bulwark.energy.goggles_total_rate",
                                fmt(loc, "%,.0f", draw), fmt(loc, "%,.0f", draw * 20.0), fmt(loc, "%,.0f", draw * 1200.0))
                        .withStyle(ChatFormatting.GRAY)));
                if (e2.protocol() != 0 || e2.protocolNow() != 0) {
                    Component now = Component.translatable("create_bulwark.protocol." + com.en001.bulwark.core.Protocol.byOrdinal(e2.protocolNow()).id());
                    Component text = e2.protocol() == com.en001.bulwark.core.Protocol.AUTOMATIC.ordinal()
                            ? Component.translatable("create_bulwark.protocol.goggles_auto", now) : now;
                    tip.add(line(Component.translatable(e2.protocolChanging() ? "create_bulwark.protocol.goggles_changing"
                            : "create_bulwark.protocol.goggles", text).withStyle(ChatFormatting.AQUA)));
                }
                tip.add(line(Component.translatable("create_bulwark.economy.goggles_policy",
                        Component.translatable("create_bulwark.economy.brownout." + com.en001.bulwark.core.EnergyBudget.Brownout.values()[
                                Math.max(0, Math.min(3, e2.brownout()))].id()),
                        Component.translatable("create_bulwark.economy.priority." + com.en001.bulwark.core.EnergyBudget.PulsePriority.values()[
                                Math.max(0, Math.min(2, e2.pulsePriority()))].id())).withStyle(ChatFormatting.GRAY)));
            }
            if (p.has(CoreStatusPayload.FLAG_POOL)) {
                var report = p.report();
                tip.add(line(Component.translatable("create_bulwark.goggles.integrity_factors",
                        fmt(loc, "%,.0f", report.matrixIntegrity()), fmt(loc, "%.2f", report.resonanceMultiplier()),
                        fmt(loc, "%.2f", report.crystalMultiplier()), fmt(loc, "%.2f", report.heatMultiplier()),
                        fmt(loc, "%.2f", report.typeMultiplier()), fmt(loc, "%.2f", report.powerMultiplier()))
                        .withStyle(ChatFormatting.GRAY)));
            }
            tip.add(line(Component.translatable("create_bulwark.goggles.feeds",
                    Component.translatable(p.has(CoreStatusPayload.FLAG_FEED_FC) ? "create_bulwark.yes" : "create_bulwark.no"),
                    Component.translatable(p.has(CoreStatusPayload.FLAG_FEED_FUEL) ? "create_bulwark.yes" : "create_bulwark.no"))
                    .withStyle(ChatFormatting.GRAY)));
        }
        boolean anchor = p.generatorClassOrNull() == com.en001.bulwark.core.GeneratorClass.ANCHOR;
        if (!p.has(CoreStatusPayload.FLAG_POOL)) {
            warn(tip, Component.translatable("create_bulwark.warn.no_matrix"));
        }
        if (!anchor && p.has(CoreStatusPayload.FLAG_NO_SOURCE) && p.fc() < 1) {
            warn(tip, Component.translatable("create_bulwark.warn.no_source"));
        } else if (p.fcNetPerSecond() < -1 && p.fc() < p.fcCapacity() * 0.1) {
            warn(tip, Component.translatable("create_bulwark.warn.fc_deficit", fmt(loc, "%,.0f", p.fcNetPerSecond())));
        }
        if ((kinetic & com.en001.bulwark.network.FieldReport.Energy.KINETIC_OVERSTRESSED) != 0) {
            warn(tip, Component.translatable("create_bulwark.warn.starving_kinetic"));
        } else if ((kinetic & com.en001.bulwark.network.FieldReport.Energy.KINETIC_UNDERSPEED) != 0) {
            warn(tip, Component.translatable("create_bulwark.warn.dynamo_slow",
                    fmt(loc, "%.0f", com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.DYNAMO_MIN_RPM))));
        }
        if (band.ordinal() >= HeatBand.HOT.ordinal()) {
            warn(tip, Component.translatable("create_bulwark.warn.hot", fmt(loc, "%.0f", p.temperature())));
        } else if (!anchor && p.has(CoreStatusPayload.FLAG_NO_RADIATOR) && band == HeatBand.WARM) {
            warn(tip, Component.translatable("create_bulwark.warn.no_radiator"));
        }
        if (p.has(CoreStatusPayload.FLAG_SHAPE_INACTIVE)) {
            warn(tip, Component.translatable("create_bulwark.shape.inactive_here"));
        }
        com.en001.bulwark.network.FieldReport.Energy ew = p.report().energy();
        for (MutableComponent soon : forecast(ew)) {
            warn(tip, soon);
        }
        if (!anchor && p.upkeepFe() > 0 && ew.fullDraw() > 0 && ew.intake() < ew.fullDraw() * 0.98f
                && (ew.governing() || ew.reserveSeconds() >= 0)) {
            warn(tip, Component.translatable("create_bulwark.economy.warn_unsustainable", fmt(loc, "%,.0f", ew.fullDraw()),
                    fmt(loc, "%,.0f", ew.intake())));
        }
        if (p.has(CoreStatusPayload.FLAG_OVER_CAPACITY)) {
            warn(tip, Component.translatable("create_bulwark.warn.over_capacity"));
        }
        if (!SelfCheck.allOk()) {
            warn(tip, Component.translatable("create_bulwark.goggles.selfcheck_failed"));
        }
        return true;
    }

    private static String collapseReasonKey(byte reason) {
        return switch (reason) {
            case com.en001.bulwark.network.FieldReport.COLLAPSE_DEPLETED -> "create_bulwark.collapse.reason.depleted";
            case com.en001.bulwark.network.FieldReport.COLLAPSE_UNPOWERED -> "create_bulwark.collapse.reason.unpowered";
            case com.en001.bulwark.network.FieldReport.COLLAPSE_OVERHEAT -> "create_bulwark.collapse.reason.overheat";
            case com.en001.bulwark.network.FieldReport.COLLAPSE_PULSE -> "create_bulwark.collapse.reason.pulse";
            case com.en001.bulwark.network.FieldReport.COLLAPSE_RESERVE -> "create_bulwark.collapse.reason.reserve";
            default -> "create_bulwark.collapse.reason.unknown";
        };
    }

    public static boolean module(ModuleType type, BlockPos core, List<Component> tip, boolean sneaking) {
        tip.add(line(Component.translatable(type.key()).withStyle(ChatFormatting.GRAY)));
        CoreStatusPayload p = ClientCoreCache.get(core);
        if (core == null || p == null) {
            warn(tip, Component.translatable("create_bulwark.warn.not_connected"));
            return true;
        }
        coreSummary(p, tip);
        return true;
    }

    public static void dynamo(float rpm, boolean overstressed, BlockPos core, List<Component> tip) {
        dynamo(rpm, overstressed, false, core, tip);
    }

    public static void dynamo(float rpm, boolean overstressed, boolean isolated, BlockPos core, List<Component> tip) {
        Locale loc = ClientLang.locale();
        tip.add(line(Component.translatable(ModuleType.FIELD_DYNAMO.key()).withStyle(ChatFormatting.GRAY)));
        double min = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.DYNAMO_MIN_RPM);
        double perRpm = com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.DYNAMO_FC_PER_RPM);
        if (isolated) {
            tip.add(line(Component.translatable("create_bulwark.goggles.dynamo_isolated").withStyle(ChatFormatting.GOLD)));
        } else if (overstressed) {
            warn(tip, Component.translatable("create_bulwark.warn.overstressed"));
        } else if (rpm < min) {
            warn(tip, Component.translatable("create_bulwark.warn.low_rpm", fmt(loc, "%.0f", min)));
        } else {
            tip.add(line(Component.translatable("create_bulwark.goggles.dynamo_output", fmt(loc, "%,.0f", rpm * perRpm * 20.0))
                    .withStyle(ChatFormatting.AQUA)));
        }
        CoreStatusPayload p = ClientCoreCache.get(core);
        if (core == null || p == null) {
            warn(tip, Component.translatable("create_bulwark.warn.not_connected"));
        } else {
            coreSummary(p, tip);
        }
    }

    public static void moduleDamage(int damage, List<Component> tip) {
        if (damage <= 0) {
            return;
        }
        int lost = (int) Math.round((1.0 - com.en001.bulwark.content.module.ModuleDamage.health(damage)) * 100);
        warn(tip, Component.translatable("create_bulwark.module.damaged", damage, com.en001.bulwark.content.module.ModuleDamage.MAX, lost));
    }

    public static void style(String styleId, int color, float opacity, float speed, float scale, List<Component> tip) {
        Locale loc = ClientLang.locale();
        Component name = styleId == null || styleId.isEmpty() ? Component.translatable("create_bulwark.style.default")
                : Component.translatable("style." + styleId.replace(':', '.'));
        tip.add(line(Component.translatable("create_bulwark.goggles.style", name).withStyle(ChatFormatting.LIGHT_PURPLE)));
        if (color >= 0 || opacity != 1f || speed != 1f || scale != 1f) {
            tip.add(line(Component.translatable("create_bulwark.goggles.style_tweaks",
                    color < 0 ? "-" : String.format("#%06X", color), fmt(loc, "%.2f", opacity), fmt(loc, "%.2f", speed),
                    fmt(loc, "%.2f", scale)).withStyle(ChatFormatting.GRAY)));
        }
        tip.add(line(Component.translatable("create_bulwark.goggles.style_hint").withStyle(ChatFormatting.GRAY)));
    }

    public static void frequency(net.minecraft.world.item.ItemStack a, net.minecraft.world.item.ItemStack b, List<Component> tip) {
        if (a.isEmpty() && b.isEmpty()) {
            warn(tip, Component.translatable("create_bulwark.warn.no_frequency"));
            return;
        }
        tip.add(line(Component.translatable("create_bulwark.goggles.frequency",
                a.isEmpty() ? Component.literal("-") : a.getHoverName(),
                b.isEmpty() ? Component.literal("-") : b.getHoverName()).withStyle(ChatFormatting.AQUA)));
    }

    public static void threatRelay(boolean network, int hostiles, int friendlies, double nearest, List<Component> tip) {
        Locale loc = ClientLang.locale();
        if (!network) {
            warn(tip, Component.translatable("create_bulwark.warn.no_radar"));
            return;
        }
        tip.add(line(Component.translatable("create_bulwark.goggles.contacts", hostiles, friendlies)
                .withStyle(hostiles > 0 ? ChatFormatting.RED : ChatFormatting.GREEN)));
        if (hostiles > 0 && nearest >= 0) {
            tip.add(line(Component.translatable("create_bulwark.goggles.nearest_hostile", fmt(loc, "%.0f", nearest))
                    .withStyle(ChatFormatting.GOLD)));
        }
    }

    private static void classLines(CoreStatusPayload p, Locale loc, List<Component> tip) {
        com.en001.bulwark.core.GeneratorClass cls = p.generatorClassOrNull();
        if (cls == null) {
            return;
        }
        CoreStatusPayload.ClassInfo info = p.classInfo() == null ? CoreStatusPayload.ClassInfo.EMPTY : p.classInfo();
        tip.add(line(Component.translatable("create_bulwark.generator_class.label",
                Component.translatable("create_bulwark.generator_class." + cls.id())).withStyle(ChatFormatting.GRAY)));
        float cap = Float.isFinite(info.strengthCap()) ? info.strengthCap() : (float) cls.maxStrength();
        tip.add(line(Component.translatable("create_bulwark.goggles.class_strength", fmt(loc, "%.2f", Math.min(p.power(), cap)),
                fmt(loc, "%.2f", cap)).withStyle(p.power() > cap + 1e-3 ? ChatFormatting.GOLD : ChatFormatting.GRAY)));
        if (cls != com.en001.bulwark.core.GeneratorClass.ANCHOR) {
            tip.add(line(Component.translatable("create_bulwark.goggles.body_intake", String.format(loc, "%,d", cls.bodyFeInput()))
                    .withStyle(ChatFormatting.GRAY)));
        }
        if (cls.vehicle()) {
            tip.add(line(Component.translatable("create_bulwark.goggles.hull_hardware", fmt(loc, "%.0f", info.hardware()),
                    fmt(loc, "%.2f", p.power()), String.format(loc, "%,d", info.hardwareForSet()),
                    fmt(loc, "%.0f", cls.maxStrength()), String.format(loc, "%,d", info.hardwareForMax())).withStyle(ChatFormatting.GRAY)));
            if (info.vehicleBlocks() >= 0) {
                tip.add(line(Component.translatable("create_bulwark.goggles.vehicle", String.format(loc, "%,d", info.vehicleBlocks()),
                        fmt(loc, "%.0f", info.sizeX()), fmt(loc, "%.0f", info.sizeY()), fmt(loc, "%.0f", info.sizeZ()),
                        fmt(loc, "%,.0f", info.surface())).withStyle(ChatFormatting.GRAY)));
            }
        }
    }

    private static void coreSummary(CoreStatusPayload p, List<Component> tip) {
        Locale loc = ClientLang.locale();
        CoreState state = CoreState.byId(p.state());
        MutableComponent c = Component.translatable("create_bulwark.goggles.core_link").withStyle(ChatFormatting.GRAY)
                .append(Component.translatable(state.key()).withStyle(stateColor(state)));
        if (p.has(CoreStatusPayload.FLAG_POOL) && p.maxIntegrity() > 0) {
            c.append(Component.literal(" · " + fmt(loc, "%.0f", p.integrity() / p.maxIntegrity() * 100.0) + " %").withStyle(ChatFormatting.WHITE));
        }
        tip.add(line(c));
    }

    private static void warn(List<Component> tip, MutableComponent msg) {
        tip.add(line(Component.literal("⚠ ").withStyle(ChatFormatting.GOLD).append(msg.withStyle(ChatFormatting.GOLD))));
    }

    public static void anchorsServed(List<Component> tip, com.en001.bulwark.content.anchor.AnchorSeats seats, com.en001.bulwark.core.GeneratorClass cls) {
        Locale loc = ClientLang.locale();
        tip.add(line(Component.translatable("create_bulwark.anchor.goggles_served", seats.count(), com.en001.bulwark.content.anchor.AnchorRules.seats(cls,
                com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.content.anchor.AnchorConfig.SEATS)), fmt(loc, "%,.0f", seats.fePerTick()))
                .withStyle(ChatFormatting.AQUA)));
        if (seats.asking() > seats.count()) {
            tip.add(line(Component.translatable("create_bulwark.anchor.goggles_waiting", seats.asking() - seats.count()).withStyle(ChatFormatting.GOLD)));
        }
    }

    public static void anchor(com.en001.bulwark.content.anchor.FieldAnchorBlockEntity be, List<Component> tip) {
        for (MutableComponent c : com.en001.bulwark.client.AnchorText.lines(be)) {
            tip.add(line(c));
        }
    }

    private static MutableComponent line(MutableComponent c) {
        return Component.literal(IND).append(c);
    }

    private static String fmt(Locale loc, String pattern, double v) {
        return String.format(loc, pattern, v);
    }

    private static String signed(Locale loc, double v) {
        return (v >= 0 ? "+" : "") + String.format(loc, "%,.0f", v);
    }

    private static ChatFormatting stateColor(CoreState s) {
        return switch (s) {
            case ONLINE -> ChatFormatting.AQUA;
            case STRAINED -> ChatFormatting.YELLOW;
            case CRITICAL, LOCKOUT -> ChatFormatting.RED;
            case COLD_START -> ChatFormatting.GOLD;
            case STANDBY -> ChatFormatting.BLUE;
            default -> ChatFormatting.GRAY;
        };
    }

    private static ChatFormatting bandColor(HeatBand b) {
        return switch (b) {
            case NORMAL -> ChatFormatting.GREEN;
            case WARM -> ChatFormatting.YELLOW;
            case HOT -> ChatFormatting.GOLD;
            default -> ChatFormatting.RED;
        };
    }

    public static java.util.List<MutableComponent> forecast(com.en001.bulwark.network.FieldReport.Energy e) {
        java.util.List<MutableComponent> out = new java.util.ArrayList<>(2);
        if (e.fallSeconds() >= 0 && e.fallSeconds() <= 600) {
            out.add(Component.translatable("create_bulwark.forecast.fall",
                    com.en001.bulwark.client.screen.OverviewModel.duration(e.fallSeconds())));
        }
        if (e.overheatSeconds() > 0 && e.overheatSeconds() <= 600) {
            out.add(Component.translatable("create_bulwark.forecast.overheat",
                    com.en001.bulwark.client.screen.OverviewModel.duration(e.overheatSeconds())));
        }
        return out;
    }
}
