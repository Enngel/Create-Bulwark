package com.en001.bulwark.content.display;

import com.en001.bulwark.content.energy.EmergencyRacks;
import com.en001.bulwark.content.sensor.ImpactSensorBlockEntity;
import com.en001.bulwark.content.shape.PerkCardItem;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.HeatBand;
import com.en001.bulwark.core.SectorModel;
import com.en001.bulwark.core.io.DisplayLayout;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class FieldReportSources {
    private static final String NONE = "--";

    private FieldReportSources() {
    }

    private abstract static class Line extends SingleLineDisplaySource {
        abstract MutableComponent text(CoreAssembly a, DisplayLinkContext ctx, ServerLevel level);

        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = FieldDisplaySources.assembly(ctx);
            return a == null || !(ctx.level() instanceof ServerLevel level) ? Component.literal(NONE) : text(a, ctx, level);
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class Energy extends Line {
        @Override
        MutableComponent text(CoreAssembly a, DisplayLinkContext ctx, ServerLevel level) {
            return Component.literal(energy(a));
        }
    }

    public static final class Perk extends Line {
        @Override
        MutableComponent text(CoreAssembly a, DisplayLinkContext ctx, ServerLevel level) {
            return perk(a, level);
        }
    }

    public static final class Alarm extends Line {
        @Override
        MutableComponent text(CoreAssembly a, DisplayLinkContext ctx, ServerLevel level) {
            return alarm(a, level);
        }
    }

    public static final class LastHit extends Line {
        @Override
        MutableComponent text(CoreAssembly a, DisplayLinkContext ctx, ServerLevel level) {
            long now = level.getGameTime();
            if (ctx.getSourceBlockEntity() instanceof ImpactSensorBlockEntity sensor) {
                return sensor.last() == null ? Component.literal(NONE) : ImpactSensorBlockEntity.describe(sensor.last(), now);
            }
            List<CoreAssembly.LogEntry> log = a.log();
            if (log.isEmpty()) {
                return Component.literal(NONE);
            }
            CoreAssembly.LogEntry e = log.get(log.size() - 1);
            return ImpactSensorBlockEntity.describe(new ImpactSensorBlockEntity.Heard(e.tick(), e.type(), e.damage(), 0, null, e.sector()), now);
        }
    }

    public static final class Report extends DisplaySource {
        @Override
        public List<MutableComponent> provideText(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = FieldDisplaySources.assembly(ctx);
            if (a == null || !(ctx.level() instanceof ServerLevel level)) {
                return List.of(Component.literal(NONE));
            }
            List<MutableComponent> items = new ArrayList<>();
            MutableComponent state = Component.translatable(a.state().key());
            items.add(a.hasPool() ? state.append(" " + percent(a.integrityFraction())) : state);
            items.add(alarm(a, level));
            items.add(row("energy", Component.literal(energy(a))));
            items.add(row("pulse", Component.literal(percent(a.fcCapacity() > 0 ? a.fcStored() / a.fcCapacity() : 0))));
            items.add(row("coils", Component.literal(String.format(Locale.ROOT, "%.0f°C ", a.temperature())).append(Component.translatable(a.band().key()))));
            if (a.shape().perk() != null) {
                items.add(row("perk", perk(a, level)));
            }
            int[] cells = EmergencyRacks.cells(level, FieldMapSources.core(ctx).getBlockPos(), level.getGameTime());
            if (cells[1] > 0) {
                items.add(row("cells", Component.literal(cells[0] + "/" + cells[1])));
            }
            return FieldMapSources.layout(items, stats, " | ");
        }

        private static MutableComponent row(String what, MutableComponent value) {
            return Component.translatable("create_bulwark.display.report." + what, value);
        }
    }

    public static final class Modules extends DisplaySource {
        @Override
        public List<MutableComponent> provideText(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = FieldDisplaySources.assembly(ctx);
            if (a == null || a.moduleCounts().isEmpty()) {
                return List.of(Component.literal(NONE));
            }
            List<MutableComponent> items = new ArrayList<>();
            a.moduleCounts().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey())
                    .forEach(e -> items.add(Component.literal(e.getValue() + " x ").append(Component.translatable(e.getKey().key()))));
            return FieldMapSources.layout(items, stats, ", ");
        }
    }

    private static String percent(double share) {
        return DisplayLayout.percent(share) + "%";
    }

    private static String energy(CoreAssembly a) {
        String s = percent(a.feCapacity() > 0 ? a.feStored() / a.feCapacity() : 0);
        double left = a.reserveSeconds();
        return Double.isFinite(left) && left < 36000 ? s + String.format(Locale.ROOT, " (%d:%02d)", (int) left / 60, (int) left % 60) : s;
    }

    private static MutableComponent perk(CoreAssembly a, ServerLevel level) {
        var perk = a.shape().perk();
        if (perk == null) {
            return Component.literal(NONE);
        }
        double now = a.perkShown(level.getGameTime());
        MutableComponent name = PerkCardItem.perkName(perk.id()).copy();
        return now > 0 ? name.append(" " + percent(now)) : name;
    }

    static MutableComponent alarm(CoreAssembly a, ServerLevel level) {
        CoreState s = a.state();
        if (s == CoreState.LOCKOUT) {
            return say("down", (a.lockoutRemaining() + 19) / 20);
        }
        if (!s.projecting()) {
            return Component.translatable(s.key());
        }
        double fall = a.secondsToFall();
        if (fall >= 0 && fall < 60) {
            return say("falling", (int) Math.ceil(fall));
        }
        if (s == CoreState.CRITICAL) {
            return say("critical");
        }
        if (a.energyRule() && a.energyActualPaid() < 0.999) {
            return say("starved");
        }
        if (a.band().ordinal() >= HeatBand.HOT.ordinal()) {
            return say("hot");
        }
        if (a.energyRule() && a.feCapacity() > 0 && a.feStored() / a.feCapacity() < 0.2) {
            return say("low_energy");
        }
        int open = a.gateMask() | (a.sectorMode() ? a.sectors().downMask() : 0);
        if (open != 0) {
            return say("open", Component.translatable("create_bulwark.sector." + SectorModel.IDS[Integer.numberOfTrailingZeros(open)]));
        }
        return a.hostileDetected(level) ? say("hostile") : say("clear");
    }

    private static MutableComponent say(String what, Object... args) {
        return Component.translatable("create_bulwark.display.alarm." + what, args);
    }
}
