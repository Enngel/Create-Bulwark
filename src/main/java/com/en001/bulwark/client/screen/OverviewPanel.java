package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.client.ClientLang;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.HeatBand;
import com.en001.bulwark.core.ModuleDisplay;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldReport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class OverviewPanel {
    static final int LAYOUTS = 3;
    private static int layout = 1;
    private final BlockPos core;

    OverviewPanel(BlockPos core) {
        this.core = core;
    }

    static int layout() {
        return layout;
    }

    static void cycleLayout() {
        layout = (layout + 1) % LAYOUTS;
    }

    static void setLayout(int l) {
        layout = Math.floorMod(l, LAYOUTS);
    }

    static String layoutName() {
        return String.valueOf((char) ('A' + layout));
    }

    void render(GuiGraphics g, Font font, int x, int y, int w, int h) {
        CoreStatusPayload p = ClientCoreCache.get(core);
        if (p == null) {
            g.drawString(font, Component.translatable("create_bulwark.overview.waiting"), x + 4, y + 4, UiTheme.LABEL, false);
            return;
        }
        Data d = new Data(p);
        int top = header(g, font, d, x, y, w);
        int bottom = y + h;
        switch (layout) {
            case 0 -> rows(g, font, d, x, top, w, bottom);
            case 2 -> tanks(g, font, d, x, top, w, bottom);
            default -> panels(g, font, d, x, top, w, bottom);
        }
    }

    private int header(GuiGraphics g, Font font, Data d, int x, int y, int w) {
        UiTheme.lamp(g, x + 1, y + 2, d.lamp, 2, d.gameTime, d.reducedFlash);
        int cx = x + 18;
        g.drawString(font, Component.translatable(d.state.key()), cx, y + 1, UiTheme.lampColor(d.lamp), false);
        cx += font.width(Component.translatable(d.state.key())) + 6;
        if (d.p.resonance() > 0.05f) {
            g.drawString(font, Component.translatable("create_bulwark.overview.resonance",
                    String.format(d.loc, "%.0f", d.p.resonance() * 100)), cx, y + 1, UiTheme.PULSE_HI, false);
        }
        FieldReport r = d.p.report();
        if (r != null && r.moduleLimit() > 0) {
            String mods = r.moduleUsed() + " / " + r.moduleLimit();
            int mx = x + w - font.width(mods) - UiTheme.ICON - 3;
            UiTheme.icon(g, UiTheme.ICON_MODULES, mx, y);
            g.drawString(font, mods, mx + UiTheme.ICON + 3, y + 1, UiTheme.VALUE, false);
        }
        return y + 14;
    }

    private void warnings(GuiGraphics g, Font font, Data d, int x, int y, int w, int bottom) {
        for (Component c : d.warnings) {
            if (y + 9 > bottom) {
                return;
            }
            UiTheme.icon(g, UiTheme.ICON_WARNING, x, y - 1);
            for (var line : font.split(c, w - 14)) {
                if (y + 9 > bottom) {
                    return;
                }
                g.drawString(font, line, x + 13, y, d.critical ? UiTheme.CRIT : UiTheme.WARN, false);
                y += 10;
            }
        }
    }

    private static void integrityBar(GuiGraphics g, Data d, int x, int y, int w, int h) {
        UiTheme.segments(g, x, y, w, h, ModuleDisplay.MAX_BARS, d.bars, d.barColor);
    }

    private static void heatBar(GuiGraphics g, Data d, int x, int y, int w, int h) {
        UiTheme.bar(g, x, y, w, h, d.temp / d.heatScale, d.heatColor);
        UiTheme.markX(g, x, y, w, h, d.hotAt / d.heatScale, UiTheme.TICK);
        UiTheme.markX(g, x, y, w, h, d.overheatAt / d.heatScale, UiTheme.CRIT);
    }

    private static void feBalance(GuiGraphics g, Data d, int x, int y, int w, int h) {
        double[] b = OverviewModel.balance(d.draw, d.intake);
        UiTheme.bar(g, x, y, w, h, b[0], d.short_ ? UiTheme.WARN : UiTheme.FE);
        UiTheme.markX(g, x, y, w, h, b[1], UiTheme.FE_HI);
    }

    private void rows(GuiGraphics g, Font font, Data d, int x, int y, int w, int bottom) {
        int labelW = 58, valueW = 112;
        for (String key : new String[]{"integrity", "pulse", "heat", "fe_balance", "store"}) {
            labelW = Math.max(labelW, font.width(Component.translatable("create_bulwark.overview." + key)) + 5);
        }
        labelW = Math.min(labelW, w / 3);
        int barX = x + 13 + labelW, barW = w - 13 - labelW - valueW - 4;
        row(g, font, x, y, UiTheme.ICON_INTEGRITY, "create_bulwark.overview.integrity");
        integrityBar(g, d, barX, y, barW, 8);
        UiTheme.valueRight(g, font, x + w, y, d.integrityText, d.overchargeText, UiTheme.VALUE);
        y += 14;
        row(g, font, x, y, UiTheme.ICON_PULSE, "create_bulwark.overview.pulse");
        UiTheme.bar(g, barX, y, barW, 8, d.pulseFrac, UiTheme.PULSE);
        UiTheme.valueRight(g, font, x + w, y, d.pulseRate, "FC/s", d.p.fcNetPerSecond() < -0.5f ? UiTheme.WARN : UiTheme.VALUE);
        y += 14;
        row(g, font, x, y, UiTheme.ICON_HEAT, "create_bulwark.overview.heat");
        heatBar(g, d, barX, y, barW, 8);
        UiTheme.valueRight(g, font, x + w, y, d.tempText + " " + d.bandText.getString(), "", d.heatTextColor);
        y += 14;
        row(g, font, x, y, UiTheme.ICON_FE, "create_bulwark.overview.fe_balance");
        feBalance(g, d, barX, y, barW, 8);
        UiTheme.valueRight(g, font, x + w, y, d.drawText + " / " + d.intakeText, "FE/t", d.short_ ? UiTheme.WARN : UiTheme.VALUE);
        y += 14;
        row(g, font, x, y, UiTheme.ICON_TIME, "create_bulwark.overview.store");
        UiTheme.bar(g, barX, y, barW, 8, d.storeFrac, UiTheme.FE);
        UiTheme.valueRight(g, font, x + w, y, d.lastsText.getString(), "", d.short_ ? UiTheme.WARN : UiTheme.VALUE);
        y += 16;
        warnings(g, font, d, x, y, w, bottom);
    }

    private static void row(GuiGraphics g, Font font, int x, int y, ResourceLocation icon, String key) {
        UiTheme.icon(g, icon, x, y - 1);
        g.drawString(font, Component.translatable(key), x + 13, y, UiTheme.LABEL, false);
    }

    private void panels(GuiGraphics g, Font font, Data d, int x, int y, int w, int bottom) {
        int gap = 6, pw = (w - gap) / 2, ph = 77;
        int lx = x + 6, rx = x + pw + gap + 6, iw = pw - 12;
        UiTheme.well(g, x, y, pw, ph);
        UiTheme.well(g, rx - 6, y, w - pw - gap, ph);
        g.drawString(font, Component.translatable("create_bulwark.overview.field"), lx, y + 5, UiTheme.HEADING, false);
        g.drawString(font, Component.translatable("create_bulwark.overview.energy"), rx, y + 5, UiTheme.HEADING, false);

        metric(g, font, lx, y + 16, iw, UiTheme.ICON_INTEGRITY, "integrity", d.integrityText, d.overchargeText, UiTheme.VALUE);
        integrityBar(g, d, lx, y + 27, iw, 5);
        metric(g, font, lx, y + 35, iw, UiTheme.ICON_PULSE, "pulse", d.pulseRate, "FC/s",
                d.p.fcNetPerSecond() < -0.5f ? UiTheme.WARN : UiTheme.VALUE);
        UiTheme.bar(g, lx, y + 46, iw, 5, d.pulseFrac, UiTheme.PULSE);
        metric(g, font, lx, y + 54, iw, UiTheme.ICON_HEAT, "heat", d.tempText, d.bandText.getString(), d.heatTextColor);
        heatBar(g, d, lx, y + 65, iw, 5);

        int energyColor = d.short_ ? UiTheme.WARN : UiTheme.VALUE;
        metric(g, font, rx, y + 16, iw, UiTheme.ICON_FE, "draw", d.drawText, "FE/t", energyColor);
        metric(g, font, rx, y + 27, iw, null, "intake", d.intakeText, "FE/t", UiTheme.VALUE);
        feBalance(g, d, rx, y + 38, iw, 5);
        metric(g, font, rx, y + 46, iw, UiTheme.ICON_TIME, "store", d.lastsText.getString(), "",
                d.short_ ? UiTheme.WARN : UiTheme.GOOD);
        UiTheme.bar(g, rx, y + 57, iw, 5, d.storeFrac, UiTheme.FE);
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("create_bulwark.overview.store_value",
                d.storeText).getString(), iw), rx, y + 65, UiTheme.UNIT, false);
        warnings(g, font, d, x, y + ph + 5, w, bottom);
    }

    private static void metric(GuiGraphics g, Font font, int x, int y, int w, ResourceLocation icon, String key,
                               String value, String unit, int color) {
        if (icon != null) {
            UiTheme.icon(g, icon, x, y - 1);
        }
        int label = x + 13;
        String readout = unit.isEmpty() ? value : value + " " + unit;
        String name = Component.translatable("create_bulwark.overview." + key).getString();
        int labelWidth = Math.min(font.width(name), w / 2 - 12);
        g.drawString(font, font.plainSubstrByWidth(name, labelWidth), label, y, UiTheme.LABEL, false);
        if (font.width(readout) <= x + w - label - labelWidth - 4) {
            UiTheme.valueRight(g, font, x + w, y, value, unit, color);
        } else {
            readout = font.plainSubstrByWidth(readout, x + w - label - labelWidth - 4);
            g.drawString(font, readout, x + w - font.width(readout), y, color, false);
        }
    }

    private void tanks(GuiGraphics g, Font font, Data d, int x, int y, int w, int bottom) {
        int th = Math.min(54, Math.max(18, bottom - y - 42)), tw = 20, column = (w - 118) / 4;
        String[] labels = {"create_bulwark.overview.integrity", "create_bulwark.overview.pulse", "create_bulwark.overview.heat",
                "create_bulwark.overview.store"};
        ResourceLocation[] icons = {UiTheme.ICON_INTEGRITY, UiTheme.ICON_PULSE, UiTheme.ICON_HEAT, UiTheme.ICON_TIME};
        double[] fr = {d.integrityFrac, d.pulseFrac, d.temp / d.heatScale, d.storeFrac};
        int[] col = {d.barColor, UiTheme.PULSE, d.heatColor, UiTheme.FE};
        String[] val = {d.percentText, d.pulsePercent, d.tempText, d.storePercent};
        for (int i = 0; i < 4; i++) {
            int left = x + i * column;
            int tx = left + (column - tw) / 2;
            UiTheme.icon(g, icons[i], tx + (tw - UiTheme.ICON) / 2, y);
            UiTheme.tank(g, tx, y + 12, tw, th, fr[i], col[i]);
            if (i == 2) {
                markY(g, tx, y + 12, tw, th, d.hotAt / d.heatScale, UiTheme.TICK);
                markY(g, tx, y + 12, tw, th, d.overheatAt / d.heatScale, UiTheme.CRIT);
            }
            String v = val[i];
            UiTheme.centered(g, font, Component.literal(v), left, y + 15 + th, column - 2, UiTheme.VALUE);
            Component lab = Component.translatable(labels[i]);
            UiTheme.centered(g, font, lab, left, y + 25 + th, column - 2, UiTheme.LABEL);
        }
        int sx = x + 4 * column + 4, sw = x + w - sx;
        int sy = y;
        g.drawString(font, Component.translatable("create_bulwark.overview.energy"), sx, sy, UiTheme.HEADING, false);
        sy += 12;
        metric(g, font, sx, sy, sw, UiTheme.ICON_FE, "draw", d.drawText, "FE/t", d.short_ ? UiTheme.WARN : UiTheme.VALUE);
        sy += 11;
        metric(g, font, sx, sy, sw, null, "intake", d.intakeText, "FE/t", UiTheme.VALUE);
        sy += 11;
        feBalance(g, d, sx, sy, sw, 6);
        sy += 10;
        metric(g, font, sx, sy, sw, UiTheme.ICON_TIME, "store", d.lastsText.getString(), "", d.short_ ? UiTheme.WARN : UiTheme.GOOD);
        sy += 11;
        metric(g, font, sx, sy, sw, UiTheme.ICON_PULSE, "pulse", d.pulseRate, "FC/s", UiTheme.VALUE);
        warnings(g, font, d, x, y + 36 + th, w, bottom);
    }

    private static void markY(GuiGraphics g, int x, int y, int w, int h, double frac, int color) {
        int my = y + h - 1 - (int) Math.round((h - 2) * Math.max(0, Math.min(1, frac)));
        g.fill(x, my, x + w, my + 1, color);
    }

    private static final class Data {
        final CoreStatusPayload p;
        final Locale loc = ClientLang.locale();
        final CoreState state;
        final int lamp, bars, barColor, heatColor, heatTextColor;
        final long gameTime;
        final boolean reducedFlash, short_, critical;
        final double integrityFrac, pulseFrac, storeFrac, temp, hotAt, overheatAt, heatScale, draw, intake;
        final String integrityText, overchargeText, percentText, pulseRate, pulsePercent, tempText, drawText, intakeText,
                storeText, storePercent;
        final Component bandText, lastsText;
        final List<Component> warnings = new ArrayList<>();

        Data(CoreStatusPayload p) {
            this.p = p;
            var mc = Minecraft.getInstance();
            gameTime = mc.level == null ? 0 : mc.level.getGameTime();
            reducedFlash = BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_FLASHING, false);
            state = CoreState.byId(p.state());
            lamp = ModuleDisplay.lamp(state, p.bulwark());
            boolean pool = p.has(CoreStatusPayload.FLAG_POOL);
            integrityFrac = OverviewModel.integrityFraction(p.integrity(), p.maxIntegrity());
            bars = ModuleDisplay.bars(integrityFrac, pool);
            barColor = bars >= 3 ? UiTheme.INTEGRITY : (bars == 2 ? UiTheme.WARN : UiTheme.CRIT);
            double over = OverviewModel.overchargeFraction(p.integrity(), p.maxIntegrity());
            integrityText = String.format(loc, "%,.0f / %,.0f", Math.min(p.integrity(), p.maxIntegrity()), p.maxIntegrity());
            overchargeText = over > 0.001 ? String.format(loc, "+%,.0f", p.integrity() - p.maxIntegrity()) : "";
            percentText = String.format(loc, "%.0f%%", integrityFrac * 100);
            pulseFrac = p.fcCapacity() <= 0 ? 0 : Math.max(0, Math.min(1, p.fc() / p.fcCapacity()));
            pulseRate = OverviewModel.signed(loc, p.fcNetPerSecond());
            pulsePercent = String.format(loc, "%.0f%%", pulseFrac * 100);
            FieldReport r = p.report();
            FieldReport.Heat heat = r == null || r.heat() == null ? FieldReport.Heat.NONE : r.heat();
            temp = p.temperature();
            hotAt = heat.hotAt();
            overheatAt = heat.overheatAt();
            heatScale = OverviewModel.heatScale(heat.overheatAt());
            HeatBand band = HeatBand.values()[Math.max(0, Math.min(HeatBand.values().length - 1, p.band()))];
            bandText = Component.translatable("create_bulwark.heat." + band.name().toLowerCase(Locale.ROOT));
            heatColor = switch (band) {
                case NORMAL -> UiTheme.HEAT_COOL;
                case WARM -> UiTheme.HEAT_WARM;
                case HOT -> UiTheme.HEAT_HOT;
                default -> UiTheme.HEAT_MELT;
            };
            heatTextColor = band == HeatBand.OVERHEAT || band == HeatBand.MELTDOWN ? UiTheme.CRIT
                    : (band == HeatBand.HOT ? UiTheme.WARN : UiTheme.VALUE);
            tempText = String.format(loc, "%.0f °C", temp);
            FieldReport.Energy en = r == null || r.energy() == null ? FieldReport.Energy.NONE : r.energy();
            draw = en.draw();
            intake = en.intake();
            drawText = String.format(loc, "%,.0f", draw);
            intakeText = String.format(loc, "%,.0f", intake);
            storeFrac = p.feCapacity() <= 0 ? 0 : Math.max(0, Math.min(1, p.feStored() / p.feCapacity()));
            storeText = String.format(loc, "%,.0f / %,.0f FE", p.feStored(), p.feCapacity());
            storePercent = String.format(loc, "%.0f%%", storeFrac * 100);
            String lasts = OverviewModel.duration(en.reserveSeconds());
            lastsText = lasts == null ? Component.translatable("create_bulwark.overview.covered")
                    : Component.translatable("create_bulwark.overview.lasts", lasts);
            boolean starving = p.upkeepFe() > 0 && p.energyFunded() < 0.999f;
            short_ = starving || (lasts != null && draw > intake * 1.02);
            critical = lamp == ModuleDisplay.CRITICAL || lamp == ModuleDisplay.LOCKOUT;
            warnings.addAll(com.en001.bulwark.client.GoggleText.forecast(en));
            if (starving) {
                warnings.add(Component.translatable("create_bulwark.overview.warn.no_fe"));
            }
            if (en.governing()) {
                warnings.add(Component.translatable("create_bulwark.overview.warn.brownout"));
            }
            if ((en.kinetic() & FieldReport.Energy.KINETIC_OVERSTRESSED) != 0) {
                warnings.add(Component.translatable("create_bulwark.warn.overstressed"));
            }
            if ((en.kinetic() & FieldReport.Energy.KINETIC_UNDERSPEED) != 0) {
                warnings.add(Component.translatable("create_bulwark.overview.warn.underspeed"));
            }
            if (!pool && p.bulwark()) {
                warnings.add(Component.translatable("create_bulwark.overview.warn.no_matrix"));
            }
            if (p.has(CoreStatusPayload.FLAG_NO_RADIATOR) && band.ordinal() >= HeatBand.WARM.ordinal()) {
                warnings.add(Component.translatable("create_bulwark.overview.warn.no_radiator"));
            }
            if (p.hasType(CoreStatusPayload.TYPE_FIZZLE)) {
                warnings.add(Component.translatable("create_bulwark.state.fizzle"));
            }
        }
    }
}
