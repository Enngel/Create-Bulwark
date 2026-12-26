package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.ClientAnalyzer;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.PanelStress;
import com.en001.bulwark.core.SectorModel;
import com.en001.bulwark.network.AnalyzerPayloads;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldReport;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

public class AnalyzerScreen extends Screen {
    private static final int W = 380, H = 252;
    private static final int TEXT = UiTheme.VALUE, DIM = UiTheme.LABEL;
    private static final int C_INTEGRITY = 0xFF59D98E, C_PULSE = 0xFF52C7F2, C_TEMP = 0xFFFF8A3D;
    private final BlockPos analyzer;
    private int ticks;
    private boolean advanced;
    private Button simpleTab, advancedTab;

    public AnalyzerScreen(BlockPos analyzer) {
        super(Component.translatable("create_bulwark.analyzer.title"));
        this.analyzer = analyzer.immutable();
    }

    @Override
    protected void init() {
        int y = (height - Math.min(H, height - 12)) / 2 + 28;
        simpleTab = addRenderableWidget(UiTheme.button(label("simple"), b -> select(false))
                .bounds(width / 2 - 80, y, 78, 16).build());
        advancedTab = addRenderableWidget(UiTheme.button(label("advanced"), b -> select(true))
                .bounds(width / 2 + 2, y, 78, 16).build());
        select(advanced);
        request();
    }

    private void select(boolean detailed) {
        advanced = detailed;
        UiTheme.tab(simpleTab, !advanced);
        UiTheme.tab(advancedTab, advanced);
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("create_bulwark.analyzer." + key, args);
    }

    private void request() {
        PacketDistributor.sendToServer(new AnalyzerPayloads.Request(analyzer));
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0) {
            request();
        }
        if (minecraft != null && minecraft.player != null
                && minecraft.player.distanceToSqr(WorldPos.of(minecraft.player.level(), Vec3.atCenterOf(analyzer))) > 8 * 8) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        int w = Math.min(W, width - 16), h = Math.min(H, height - 12);
        int x = (width - w) / 2, y = (height - h) / 2;
        UiTheme.frame(g, x, y, w, h);
        UiTheme.titlePlate(g, font, x + 8, y + 6, w - 16, title);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        int w = Math.min(W, width - 16), h = Math.min(H, height - 12);
        int x = (width - w) / 2, y = (height - h) / 2;
        super.render(g, mouseX, mouseY, partial);
        AnalyzerPayloads.Data d = ClientAnalyzer.get(analyzer);
        if (d == null) {
            UiTheme.centered(g, font, label("waiting"), x + 8, y + 55, w - 16, DIM);
            return;
        }
        if (!d.connected()) {
            UiTheme.centered(g, font, label("not_connected"), x + 8, y + 55, w - 16, UiTheme.WARN);
            return;
        }
        CoreStatusPayload status = ClientCoreCache.get(d.core());
        if (!advanced) {
            renderSimple(g, d, status, x + 8, y + 52, w - 16, h - 60);
            return;
        }
        header(g, d, x + 8, y + 50, w - 16);
        Component power = status == null ? label("waiting") : powerLine(status.report().energy());
        UiTheme.centered(g, font, power, x + 8, y + 62, w - 16, TEXT);
        UiTheme.centered(g, font, status == null ? verdictLine(d) : shotCapacity(status.report().payableShots()),
                x + 8, y + 74, w - 16, DIM);
        AnalyzerPayloads.Outbound stats = ClientAnalyzer.outbound(analyzer, d.core());
        if (stats != null) {
            UiTheme.centered(g, font, label("outbound_totals", stats.paid(), stats.denied(), Math.round(stats.pulseSpent())),
                    x + 8, y + 86, w - 16, DIM);
        }
        int detailTop = stats == null ? 86 : 98;
        int left = (w - 22) * 57 / 100, right = w - 22 - left;
        graphs(g, d, x + 8, y + detailTop, left, 79);
        breachMap(g, d, x + 14 + left, y + detailTop, right, 43);
        sectorMap(g, d, x + 14 + left, y + detailTop + 48, right, 31);
        if (h >= detailTop + 122) {
            damageLog(g, d, x + 8, y + detailTop + 85, w - 16, h - detailTop - 103);
            UiTheme.centered(g, font, verdictLine(d), x + 8, y + h - 15, w - 16,
                    d.verdict() != null && d.verdict().startsWith("PASS") ? UiTheme.GOOD : DIM);
        }
    }

    private void renderSimple(GuiGraphics g, AnalyzerPayloads.Data d, CoreStatusPayload s, int x, int y, int w, int h) {
        if (s == null) {
            UiTheme.centered(g, font, label("waiting"), x, y, w, DIM);
            return;
        }
        CoreState state = CoreState.byId(s.state());
        String power = powerStatus(s, state);
        int hot = com.en001.bulwark.core.HeatBand.HOT.ordinal();
        int shots = s.report().payableShots();
        UiTheme.centered(g, font, Component.translatable(d.fizzle() ? "create_bulwark.state.fizzle" : state.key()),
                x, y + 3, w, state == CoreState.ONLINE && !d.fizzle() ? UiTheme.GOOD : UiTheme.WARN);
        int step = Math.max(26, Math.min(30, (h - 22) / 4));
        gauge(g, x, y + 21, w, label("integrity"), label("percent", Math.round(fraction(s.integrity(), s.maxIntegrity()) * 100)),
                fraction(s.integrity(), s.maxIntegrity()), C_INTEGRITY);
        gauge(g, x, y + 21 + step, w, label("power"), label(power), fraction(s.feStored(), s.feCapacity()), UiTheme.FE);
        gauge(g, x, y + 21 + step * 2, w, label("pulse"), s.fcCapacity() <= 0 ? label("pulse_wait")
                : label(shots == 0 ? "pulse_empty" : "pulse_ready"), fraction(s.fc(), s.fcCapacity()), C_PULSE);
        gauge(g, x, y + 21 + step * 3, w, label("cooling"), label(s.band() >= hot ? "heat_high"
                : s.band() > 0 ? "heat_warm" : "heat_ok"), fraction(s.temperature(), s.report().heat().overheatAt()), C_TEMP);
        if (h >= 157) {
            for (AnalyzerPayloads.Hit hit : d.hits()) {
                if (hit.ageTicks() < 200 && outward(hit)) {
                    UiTheme.centered(g, font, label(hit.leaked() ? "last_paid" : "last_blocked"),
                            x, y + 145, w, hit.leaked() ? UiTheme.GOOD : UiTheme.WARN);
                    break;
                }
            }
        }
        AnalyzerPayloads.Outbound stats = ClientAnalyzer.outbound(analyzer, d.core());
        if (stats != null && h >= 177) {
            UiTheme.centered(g, font, label("outbound_simple", stats.paid()), x, y + 159, w, DIM);
        }
    }

    private void gauge(GuiGraphics g, int x, int y, int w, Component name, Component value, float fill, int color) {
        UiTheme.well(g, x, y, w, 26);
        g.drawString(font, name, x + 5, y + 5, UiTheme.HEADING, false);
        int valueRoom = Math.max(0, w - font.width(name) - 16);
        String text = font.plainSubstrByWidth(value.getString(), valueRoom);
        g.drawString(font, text, x + w - font.width(text) - 5, y + 5, TEXT, false);
        g.fill(x + 5, y + 17, x + w - 5, y + 22, UiTheme.TRACK);
        int filled = Math.round((w - 10) * fill);
        if (filled > 0) {
            g.fill(x + 5, y + 17, x + 5 + filled, y + 22, color);
        }
    }

    private static float fraction(float amount, float capacity) {
        return capacity > 0 ? Math.max(0, Math.min(1, amount / capacity)) : 0;
    }

    private static String powerStatus(CoreStatusPayload status, CoreState state) {
        if (!state.projecting()) {
            return state == CoreState.LOCKOUT ? "power_restart" : "power_idle";
        }
        FieldReport.Energy energy = status.report().energy();
        if (status.energyFunded() < 0.999f) {
            return "power_failing";
        }
        if (energy.governing()) {
            return "power_limited";
        }
        return energy.reserveSeconds() >= 0 ? "power_reserve" : "power_steady";
    }

    private static Component powerLine(FieldReport.Energy e) {
        return label("power_detail", decimal(e.intake()), decimal(e.draw()), e.reserveSeconds() >= 0
                ? label("reserve", Math.round(e.reserveSeconds())) : label("covered"));
    }

    private static Component shotCapacity(int shots) {
        return shots == FieldReport.PAYABLE_SHOTS_FREE ? label("shots_free")
                : shots == FieldReport.PAYABLE_SHOTS_UNKNOWN ? label("waiting") : label("shots", shots);
    }

    private static String decimal(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static boolean outward(AnalyzerPayloads.Hit hit) {
        return "outward_paid".equals(hit.type()) || "outward_unpaid".equals(hit.type());
    }

    private Component verdictLine(AnalyzerPayloads.Data d) {
        return Component.translatable("create_bulwark.analyzer.selfcheck", d.verdict() == null ? "" : d.verdict());
    }

    private void header(GuiGraphics g, AnalyzerPayloads.Data d, int x, int y, int w) {
        CoreStatusPayload s = ClientCoreCache.get(d.core());
        String line;
        if (s != null) {
            CoreState st = CoreState.byId(s.state());
            int pct = s.maxIntegrity() > 0 ? Math.round(s.integrity() / s.maxIntegrity() * 100f) : 0;
            int fc = s.fcCapacity() > 0 ? Math.round(s.fc() / s.fcCapacity() * 100f) : 0;
            line = Component.translatable(st.key()).getString() + "  ·  " + pct + " %  ·  "
                    + Component.translatable("create_bulwark.analyzer.pulse").getString() + " " + fc + " %  ·  "
                    + String.format(Locale.ROOT, "%.0f °C", s.temperature());
        } else {
            line = "—";
        }
        if (d.fizzle()) {
            line += "  ·  " + Component.translatable("create_bulwark.state.fizzle").getString();
        }
        if (d.breaches() > 0) {
            line += "  ·  " + Component.translatable("create_bulwark.analyzer.breaches", d.breaches()).getString();
        }
        UiTheme.centered(g, font, Component.literal(line), x, y, w, TEXT);
    }

    private void box(GuiGraphics g, int x, int y, int w, int h, String label) {
        UiTheme.well(g, x, y, w, h);
        g.drawString(font, label, x + 4, y + 3, UiTheme.HEADING, false);
    }

    private void graphs(GuiGraphics g, AnalyzerPayloads.Data d, int x, int y, int w, int h) {
        box(g, x, y, w, h, Component.translatable("create_bulwark.analyzer.history").getString());
        int gx = x + 4, gy = y + 14, gw = w - 8, gh = h - 38;
        for (int i = 1; i < 4; i++) {
            g.fill(gx, gy + gh * i / 4, gx + gw, gy + gh * i / 4 + 1, 0xFF262D35);
        }
        plot(g, d.integrity(), gx, gy, gw, gh, 1f, C_INTEGRITY);
        plot(g, d.pulse(), gx, gy, gw, gh, 1f, C_PULSE);
        plot(g, d.fe(), gx, gy, gw, gh, 1f, UiTheme.FE);
        plot(g, d.temperature(), gx, gy, gw, gh, 200f, C_TEMP);
        int lx = x + 4, ly = y + h - 21, rx = x + w / 2;
        legend(g, lx, ly, C_INTEGRITY, "create_bulwark.analyzer.integrity");
        legend(g, rx, ly, C_PULSE, "create_bulwark.analyzer.pulse");
        legend(g, lx, ly + 10, UiTheme.FE, "create_bulwark.analyzer.fe");
        legend(g, rx, ly + 10, C_TEMP, "create_bulwark.analyzer.temperature");
    }

    private void legend(GuiGraphics g, int x, int y, int color, String key) {
        g.fill(x, y + 3, x + 6, y + 5, color);
        String s = Component.translatable(key).getString();
        g.drawString(font, s, x + 8, y, DIM, false);
    }

    private static void plot(GuiGraphics g, float[] s, int x, int y, int w, int h, float full, int color) {
        if (s.length == 0) {
            return;
        }
        int off = 60 - s.length;
        int prevY = -1;
        for (int i = 0; i < s.length; i++) {
            int px = x + (int) ((off + i) / 59f * (w - 2));
            float v = Math.max(0f, Math.min(1f, s[i] / full));
            int py = y + h - 2 - (int) (v * (h - 2));
            if (prevY >= 0) {
                g.fill(px, Math.min(prevY, py), px + 1, Math.max(prevY, py) + 1, color);
            }
            g.fill(px, py, px + 2, py + 2, color);
            prevY = py;
        }
    }

    private void breachMap(GuiGraphics g, AnalyzerPayloads.Data d, int x, int y, int w, int h) {
        box(g, x, y, w, h, Component.translatable("create_bulwark.analyzer.breach_map").getString());
        int cw = (w - 8) / PanelStress.AZIMUTH, ch = (h - 16) / PanelStress.ELEVATION;
        for (int e = 0; e < PanelStress.ELEVATION; e++) {
            for (int a = 0; a < PanelStress.AZIMUTH; a++) {
                int p = e * PanelStress.AZIMUTH + a;
                int cx = x + 4 + a * cw, cy = y + h - 4 - (e + 1) * ch;
                boolean open = (d.openPanels() & (1L << p)) != 0;
                float st = p < d.panels().length ? d.panels()[p] : 0f;
                g.fill(cx, cy, cx + cw - 1, cy + ch - 1, open ? 0xFFFF3030 : stressColor(st));
                if (open) {
                    g.drawString(font, "×", cx + (cw - font.width("×")) / 2, cy + (ch - 8) / 2, 0xFFFFFFFF, false);
                }
            }
        }
    }

    static int stressColor(float s) {
        float t = Math.max(0f, Math.min(1f, s));
        int r, gr, b;
        if (t < 0.5f) {
            float k = t / 0.5f;
            r = (int) (0x2A + (0xE8 - 0x2A) * k);
            gr = (int) (0x33 + (0xC8 - 0x33) * k);
            b = (int) (0x3D + (0x3A - 0x3D) * k);
        } else {
            float k = (t - 0.5f) / 0.5f;
            r = (int) (0xE8 + (0xFF - 0xE8) * k);
            gr = (int) (0xC8 + (0x4A - 0xC8) * k);
            b = 0x3A;
        }
        return 0xFF000000 | (r << 16) | (gr << 8) | b;
    }

    private void sectorMap(GuiGraphics g, AnalyzerPayloads.Data d, int x, int y, int w, int h) {
        box(g, x, y, w, h, Component.translatable("create_bulwark.analyzer.sectors").getString());
        int cw = (w - 8) / SectorModel.COUNT;
        for (int i = 0; i < SectorModel.COUNT; i++) {
            float f = i < d.sectors().length ? d.sectors()[i] : -1f;
            int cx = x + 4 + i * cw, cy = y + 13;
            String id = SectorModel.IDS[i].substring(0, 1).toUpperCase(Locale.ROOT);
            int col = f < 0 ? 0xFF2A333D : f <= 0.001f ? 0xFFFF3030 : f < 0.35f ? 0xFFE8A23A : 0xFF4FBF6F;
            g.fill(cx, cy, cx + cw - 2, cy + h - 16, col);
            String label = f < 0 ? id : id + Math.round(f * 100);
            g.drawString(font, label, cx + 2, cy + 2, 0xFF0D1014, false);
        }
    }

    private void damageLog(GuiGraphics g, AnalyzerPayloads.Data d, int x, int y, int w, int h) {
        box(g, x, y, w, h, Component.translatable("create_bulwark.analyzer.log").getString());
        int ly = y + 14;
        if (d.hits().isEmpty()) {
            g.drawString(font, Component.translatable("create_bulwark.analyzer.no_hits"), x + 4, ly, DIM, false);
            return;
        }
        for (AnalyzerPayloads.Hit hit : d.hits()) {
            if (ly > y + h - 10) {
                break;
            }
            String type = hit.type().contains(":") ? hit.type().substring(hit.type().indexOf(':') + 1) : hit.type();
            String typeText = Component.translatableWithFallback("create_bulwark.hitlog." + type, type).getString();
            String side = hit.sector() >= 0 && hit.sector() < SectorModel.COUNT ? SectorModel.IDS[hit.sector()] : "—";
            String source = hit.source().contains(":") ? hit.source().substring(hit.source().indexOf(':') + 1) : hit.source();
            if (outward(hit)) {
                Component row = hit.leaked() ? label("outward_log_paid", hit.ageTicks() / 20, source, decimal(hit.damage()))
                        : label("outward_log_blocked", hit.ageTicks() / 20, source);
                g.drawString(font, font.plainSubstrByWidth(row.getString(), w - 8), x + 4, ly, hit.leaked() ? TEXT : UiTheme.WARN, false);
                ly += 9;
                continue;
            }
            String outcome = Component.translatable(hit.leaked() ? "create_bulwark.analyzer.leaked" : "create_bulwark.analyzer.held").getString();
            String row = String.format(Locale.ROOT, "%4ds  %-18s %7.1f  %-9s %-16s %s", hit.ageTicks() / 20,
                    clip(typeText, 18), hit.damage(), side, clip(source, 16), outcome);
            g.drawString(font, row, x + 4, ly, hit.leaked() ? 0xFFFF8A6A : TEXT, false);
            ly += 9;
        }
    }

    private static String clip(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n - 1) + "…";
    }
}
