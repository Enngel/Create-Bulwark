package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.client.ClientFieldInfo;
import com.en001.bulwark.core.SectorModel;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.FieldInfoPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

import java.util.Locale;
import java.util.function.Consumer;

final class SidesPanel {
    private static final int COLS = 3;
    private static final int REFRESH_TICKS = 20;

    private final ArchitectSession session;
    private final BlockPos core;
    private int ticks;
    private int shownSaved = -1, shownLink = -1, shownDown = -1;

    SidesPanel(ArchitectSession session) {
        this.session = session;
        this.core = session.core;
    }

    void open() {
        ClientFieldInfo.remove(core);
        shownSaved = shownLink = shownDown = -1;
        ticks = 0;
        session.send(new FieldInfoPayloads.Request(session.table));
    }

    private FieldInfoPayloads.Info info() {
        ClientFieldInfo.Entry e = ClientFieldInfo.get(core);
        return e == null ? null : e.info();
    }

    boolean tick() {
        if (++ticks % REFRESH_TICKS == 0) {
            session.send(new FieldInfoPayloads.Request(session.table));
        }
        FieldInfoPayloads.Info i = info();
        if (i == null) {
            return false;
        }
        return (i.savedGates() & 0x3F) != shownSaved || (i.linkGates() & 0x3F) != shownLink || downMask() != shownDown;
    }

    private int downMask() {
        CoreStatusPayload p = ClientCoreCache.get(core);
        FieldInfoPayloads.Info i = info();
        if (p == null || !p.hasSectors()) {
            return 0;
        }
        int gates = i == null ? 0 : (i.savedGates() | i.linkGates()) & 0x3F;
        int m = 0;
        for (int s = 0; s < SectorModel.COUNT; s++) {
            if (p.sectorDown(s) && (gates & (1 << s)) == 0) {
                m |= 1 << s;
            }
        }
        return m;
    }

    void init(int x, int y, int w, Consumer<AbstractWidget> add) {
        int cell = w / COLS;
        FieldInfoPayloads.Info i = info();
        if (i == null) {
            return;
        }
        int saved = i.savedGates() & 0x3F, link = i.linkGates() & 0x3F, down = downMask();
        shownSaved = saved;
        shownLink = link;
        shownDown = down;
        CoreStatusPayload p = ClientCoreCache.get(core);
        for (int s = 0; s < SectorModel.COUNT; s++) {
            int side = s;
            boolean open = (saved & (1 << s)) != 0;
            Button b = UiTheme.button(label(s, saved, link, down, p), btn -> send(saved ^ (1 << side)))
                    .bounds(x + (s % COLS) * cell, y + (s / COLS) * 20, cell - 2, 18)
                    .tooltip(Tooltip.create(Component.translatable("create_bulwark.sides.side." + SectorModel.IDS[s] + "_tip")
                            .append("\n\n").append(Component.translatable(open ? "create_bulwark.sides.click_close" : "create_bulwark.sides.click_open"))
                            .append((link & (1 << s)) != 0 ? Component.literal("\n\n").append(Component.translatable("create_bulwark.sides.link_tip")) : Component.empty())))
                    .build();
            add.accept(b);
        }
        Button all = UiTheme.button(Component.translatable("create_bulwark.sides.close_all"), btn -> send(0))
                .bounds(x, y + 42, cell - 2, 18)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.sides.close_all_tip"))).build();
        all.active = saved != 0;
        add.accept(all);
    }

    private MutableComponent label(int s, int saved, int link, int down, CoreStatusPayload p) {
        MutableComponent l = Component.translatable("create_bulwark.sector.short." + SectorModel.IDS[s]);
        if (p != null && p.hasSectors() && (down & (1 << s)) == 0 && ((saved | link) & (1 << s)) == 0) {
            l.append(" " + Math.round(p.sectorFill(s) * 100) + "%");
        }
        l.append(": ");
        if ((saved & (1 << s)) != 0) {
            return l.append(Component.translatable("create_bulwark.sides.open").withStyle(ChatFormatting.GOLD));
        }
        if ((link & (1 << s)) != 0) {
            return l.append(Component.translatable("create_bulwark.sides.open_link").withStyle(ChatFormatting.AQUA));
        }
        if ((down & (1 << s)) != 0) {
            return l.append(Component.translatable("create_bulwark.sides.down").withStyle(ChatFormatting.RED));
        }
        return l.append(Component.translatable("create_bulwark.sides.closed").withStyle(ChatFormatting.GREEN));
    }

    private void send(int mask) {
        session.send(new FieldInfoPayloads.SetGates(session.table, (byte) (mask & 0x3F)));
    }

    int contentHeight(Font font, int width) {
        ClientFieldInfo.Entry entry = ClientFieldInfo.get(core);
        if (entry == null) {
            return 10;
        }
        int helpLines = font.split(Component.translatable("create_bulwark.sides.help"), width).size();
        return 64 + helpLines * 10 + 18 + Math.max(1, entry.info().hits().size()) * 10;
    }

    void render(GuiGraphics g, Font font, int x, int y, int w, int bottom) {
        ClientFieldInfo.Entry e = ClientFieldInfo.get(core);
        if (e == null) {
            g.drawString(font, Component.translatable("create_bulwark.passage.loading"), x, y, 0xC0C0C0);
            return;
        }
        int ty = y + 64;
        ty = wrap(g, font, Component.translatable("create_bulwark.sides.help"), x, ty, w, bottom, 0xB0B8B0) + 6;
        if (ty + 9 > bottom) {
            return;
        }
        g.drawString(font, Component.translatable("create_bulwark.sides.hits"), x, ty, UiTheme.HEADING);
        ty += 12;
        if (e.info().hits().isEmpty()) {
            g.drawString(font, Component.translatable("create_bulwark.sides.no_hits"), x, ty, 0x9AA49D);
            return;
        }
        long extra = Math.max(0, System.currentTimeMillis() - e.receivedMs()) / 50;
        for (FieldInfoPayloads.HitLine h : e.info().hits()) {
            if (ty + 9 > bottom) {
                break;
            }
            g.drawString(font, hitLine(h, h.ageTicks() + extra), x, ty, 0xFFFFFF);
            ty += 10;
        }
    }

    static MutableComponent hitLine(FieldInfoPayloads.HitLine h, long ageTicks) {
        MutableComponent c = age(ageTicks).withStyle(ChatFormatting.DARK_GRAY);
        c.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
        c.append(typeName(h.type()).withStyle(ChatFormatting.WHITE));
        if (h.damage() >= 0.05f) {
            c.append(Component.literal(" · " + String.format(Locale.ROOT, h.damage() >= 10 ? "%.0f" : "%.1f", h.damage()))
                    .withStyle(ChatFormatting.GRAY));
        }
        c.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Component.translatable(h.leaked() ? "create_bulwark.sides.hit_passed" : "create_bulwark.sides.hit_blocked")
                .withStyle(h.leaked() ? ChatFormatting.GOLD : ChatFormatting.GREEN));
        return c;
    }

    static MutableComponent typeName(String type) {
        if (type == null || type.isEmpty()) {
            return Component.literal("?");
        }
        int colon = type.indexOf(':');
        if (colon < 0) {
            return Component.translatableWithFallback("create_bulwark.hitlog." + type, type.replace('_', ' '));
        }
        String ns = type.substring(0, colon), path = type.substring(colon + 1);
        return Component.translatableWithFallback(ns + ".damage_type." + path, path.replace('_', ' '));
    }

    static MutableComponent age(long ticks) {
        long s = ticks / 20;
        if (s < 5) {
            return Component.translatable("create_bulwark.sides.age_now");
        }
        if (s < 60) {
            return Component.translatable("create_bulwark.sides.age_s", s);
        }
        if (s < 3600) {
            return Component.translatable("create_bulwark.sides.age_min", s / 60);
        }
        return Component.translatable("create_bulwark.sides.age_h", s / 3600);
    }

    private static int wrap(GuiGraphics g, Font font, Component c, int x, int y, int w, int bottom, int color) {
        for (FormattedCharSequence line : font.split(c, w)) {
            if (y + 9 > bottom) {
                break;
            }
            g.drawString(font, line, x, y, color);
            y += 10;
        }
        return y;
    }
}
