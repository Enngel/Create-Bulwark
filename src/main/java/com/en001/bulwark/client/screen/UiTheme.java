package com.en001.bulwark.client.screen;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.core.ModuleDisplay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class UiTheme {
    public static final int HEADING = 0xFFE4B763;
    public static final int LABEL = 0xFF8B97A3;
    public static final int VALUE = 0xFFE6EDF3;
    public static final int UNIT = 0xFF6C757D;
    public static final int GOOD = 0xFF9BF5A0;
    public static final int WARN = 0xFFFFB347;
    public static final int CRIT = 0xFFFF6A4A;
    public static final int PULSE = 0xFF47B3D9;
    public static final int PULSE_HI = 0xFF7FD8F5;
    public static final int FE = 0xFF3D6FE0;
    public static final int FE_HI = 0xFF7EA4FF;
    public static final int INTEGRITY = 0xFF7FD8F5;
    public static final int OVERCHARGE = 0xFFF2FCFF;
    public static final int HEAT_COOL = 0xFFB26247;
    public static final int HEAT_WARM = 0xFFE2501A;
    public static final int HEAT_HOT = 0xFFFF8C2A;
    public static final int HEAT_MELT = 0xFFFFE59A;
    public static final int TRACK = 0xFF16191C;
    public static final int TICK = 0xFF4B5259;

    public static final ResourceLocation FRAME = sprite("frame");
    public static final ResourceLocation PANEL = sprite("panel");
    public static final ResourceLocation WELL = sprite("well");
    public static final ResourceLocation ICON_INTEGRITY = sprite("icon_integrity");
    public static final ResourceLocation ICON_PULSE = sprite("icon_pulse");
    public static final ResourceLocation ICON_FE = sprite("icon_fe");
    public static final ResourceLocation ICON_HEAT = sprite("icon_heat");
    public static final ResourceLocation ICON_MODULES = sprite("icon_modules");
    public static final ResourceLocation ICON_WARNING = sprite("icon_warning");
    public static final ResourceLocation ICON_TIME = sprite("icon_time");
    public static final int ICON = 9;

    private UiTheme() {
    }

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "s4/" + name);
    }

    public static void frame(GuiGraphics g, int x, int y, int w, int h) {
        g.blitSprite(FRAME, x, y, w, h);
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.blitSprite(PANEL, x, y, w, h);
    }

    static void well(GuiGraphics g, int x, int y, int w, int h) {
        g.blitSprite(WELL, x, y, w, h);
    }

    static void titlePlate(GuiGraphics g, Font font, int x, int y, int w, Component title) {
        g.fill(x, y, x + w, y + 18, 0xFF282420);
        g.fill(x, y + 17, x + w, y + 18, 0xFF765638);
        g.fill(x + 3, y + 7, x + 6, y + 10, HEADING);
        g.fill(x + w - 6, y + 7, x + w - 3, y + 10, HEADING);
        centered(g, font, title, x + 10, y + 5, w - 20, HEADING);
    }

    static void centered(GuiGraphics g, Font font, Component label, int x, int y, int w, int color) {
        if (w < 10) {
            return;
        }
        if (font.width(label) <= w) {
            g.drawString(font, label, x + (w - font.width(label)) / 2, y, color, false);
        } else {
            String clipped = font.plainSubstrByWidth(label.getString(), w - font.width("…")) + "…";
            g.drawString(font, clipped, x + (w - font.width(clipped)) / 2, y, color, false);
        }
    }

    static Button.Builder button(Component label, Button.OnPress action) {
        return new Button.Builder(label, action) {
            @Override
            public Button build() {
                return new ConsoleButton(this);
            }
        };
    }

    static void tab(Button button, boolean selected) {
        ((ConsoleButton) button).selected = selected;
        button.active = !selected;
    }

    static class ConsoleButton extends Button {
        private boolean selected;

        ConsoleButton(Builder builder) {
            super(builder);
        }

        ConsoleButton(int x, int y, int w, int h, Component message, OnPress onPress) {
            super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
        }

        void selected(boolean selected) {
            this.selected = selected;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY();
            control(g, x, y, getWidth(), getHeight(), active && isHoveredOrFocused(), selected);
            int colour = selected ? HEADING : active ? VALUE : UNIT;
            centered(g, Minecraft.getInstance().font, getMessage(), x + 5, y + (getHeight() - 8) / 2,
                    getWidth() - 10, colour);
        }
    }

    private static void control(GuiGraphics g, int x, int y, int w, int h, boolean focused, boolean selected) {
        g.fill(x, y, x + w, y + h, focused ? HEADING : selected ? 0xFFAF8752 : 0xFF151719);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1,
                selected ? 0xFF3A3024 : focused ? 0xFF30343A : 0xFF25292F);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, selected ? 0xFF765638 : 0xFF41454B);
        if (selected) {
            g.fill(x + 2, y + h - 3, x + w - 2, y + h - 1, HEADING);
        }
    }

    static void slider(GuiGraphics g, int x, int y, int w, int h, double value, boolean active, boolean focused, Component label) {
        control(g, x, y, w, h, active && focused, false);
        centered(g, Minecraft.getInstance().font, label, x + 4, y + 4, w - 8, active ? VALUE : UNIT);
        int rail = w - 8, end = (int) Math.round(rail * Math.max(0, Math.min(1, value)));
        g.fill(x + 4, y + h - 6, x + w - 4, y + h - 3, TRACK);
        if (end > 0) {
            g.fill(x + 4, y + h - 6, x + 4 + end, y + h - 3, active ? HEADING : TICK);
        }
        int needle = Math.min(x + w - 6, x + 4 + end);
        g.fill(needle, y + h - 7, needle + 2, y + h - 2, active ? VALUE : UNIT);
    }

    public static void icon(GuiGraphics g, ResourceLocation icon, int x, int y) {
        g.blitSprite(icon, x, y, ICON, ICON);
    }

    public static void bar(GuiGraphics g, int x, int y, int w, int h, double frac, int color) {
        g.blitSprite(WELL, x, y, w, h);
        int iw = w - 2, fw = (int) Math.round(iw * Math.max(0, Math.min(1, frac)));
        if (fw > 0) {
            g.fill(x + 1, y + 1, x + 1 + fw, y + h - 1, color);
            g.fill(x + 1, y + 1, x + 1 + fw, y + 2, lighten(color));
        }
    }

    public static void tank(GuiGraphics g, int x, int y, int w, int h, double frac, int color) {
        g.blitSprite(WELL, x, y, w, h);
        int ih = h - 2, fh = (int) Math.round(ih * Math.max(0, Math.min(1, frac)));
        if (fh > 0) {
            g.fill(x + 1, y + h - 1 - fh, x + w - 1, y + h - 1, color);
            g.fill(x + 1, y + h - 1 - fh, x + w - 1, y + h - fh, lighten(color));
        }
    }

    public static void markX(GuiGraphics g, int x, int y, int w, int h, double frac, int color) {
        int mx = x + 1 + (int) Math.round((w - 2) * Math.max(0, Math.min(1, frac)));
        g.fill(mx, y, mx + 1, y + h, color);
    }

    public static void segments(GuiGraphics g, int x, int y, int w, int h, int n, int lit, int color) {
        g.blitSprite(WELL, x, y, w, h);
        int inner = w - 2 - (n - 1);
        for (int i = 0; i < n; i++) {
            int sx = x + 1 + i * (inner / n + 1);
            int sw = inner / n;
            g.fill(sx, y + 1, sx + sw, y + h - 1, i < lit ? color : 0xFF1B3340);
            if (i < lit) {
                g.fill(sx, y + 1, sx + sw, y + 2, lighten(color));
            }
        }
    }

    public static void lamp(GuiGraphics g, int x, int y, int lamp, int s, long gameTime, boolean reducedFlash) {
        g.fill(x - 1, y - 1, x + 6 * s + 1, y + 2 * s + 1, 0xFF0B0C0E);
        g.fill(x, y, x + 6 * s, y + 2 * s, 0xFF1B3340);
        switch (lamp) {
            case ModuleDisplay.STANDBY -> g.fill(x + 2 * s, y, x + 4 * s, y + 2 * s, 0xFF7EA4FF);
            case ModuleDisplay.ACTIVE -> g.fill(x, y, x + 6 * s, y + 2 * s, 0xFF4FBF5F);
            case ModuleDisplay.STRAINED -> g.fill(x, y, x + 4 * s, y + 2 * s, 0xFFFFD35A);
            case ModuleDisplay.CRITICAL -> {
                boolean phase = !reducedFlash && (gameTime / 10) % 2 == 1;
                for (int i = 0; i < 6; i++) {
                    for (int j = 0; j < 2; j++) {
                        if (((i + j) % 2 == 0) != phase) {
                            g.fill(x + i * s, y + j * s, x + (i + 1) * s, y + (j + 1) * s, 0xFFFF6A4A);
                        }
                    }
                }
            }
            case ModuleDisplay.LOCKOUT -> {
                g.fill(x, y, x + s, y + 2 * s, 0xFFB3261E);
                g.fill(x + 5 * s, y, x + 6 * s, y + 2 * s, 0xFFB3261E);
            }
            default -> {
            }
        }
    }

    public static int lampColor(int lamp) {
        return switch (lamp) {
            case ModuleDisplay.ACTIVE -> GOOD;
            case ModuleDisplay.STANDBY -> FE_HI;
            case ModuleDisplay.STRAINED -> WARN;
            case ModuleDisplay.CRITICAL, ModuleDisplay.LOCKOUT -> CRIT;
            default -> LABEL;
        };
    }

    public static int labelValue(GuiGraphics g, Font font, int x, int y, Component label, String value, String unit, int valueColor) {
        int cx = x;
        if (label != null) {
            g.drawString(font, label, cx, y, LABEL, false);
            cx += font.width(label) + 4;
        }
        g.drawString(font, value, cx, y, valueColor, false);
        cx += font.width(value);
        if (unit != null && !unit.isEmpty()) {
            g.drawString(font, " " + unit, cx, y, UNIT, false);
            cx += font.width(" " + unit);
        }
        return cx;
    }

    public static void valueRight(GuiGraphics g, Font font, int right, int y, String value, String unit, int valueColor) {
        String u = unit == null || unit.isEmpty() ? "" : " " + unit;
        int x = right - font.width(value) - font.width(u);
        g.drawString(font, value, x, y, valueColor, false);
        if (!u.isEmpty()) {
            g.drawString(font, u, x + font.width(value), y, UNIT, false);
        }
    }

    static int lighten(int argb) {
        int r = Math.min(255, ((argb >> 16) & 255) + 48), gg = Math.min(255, ((argb >> 8) & 255) + 48), b = Math.min(255, (argb & 255) + 48);
        return (argb & 0xFF000000) | (r << 16) | (gg << 8) | b;
    }
}
