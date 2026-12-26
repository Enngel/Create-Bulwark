package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.visual.VisualRegistry;
import com.en001.bulwark.core.SectorModel;
import com.en001.bulwark.network.SectorDistributorPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class SectorDistributorScreen extends Screen {
    private static final int HELP_LINES = 2;
    private final BlockPos pos;
    private final int[] shares;
    private final String[] styles;
    private final List<ResourceLocation> styleIds = VisualRegistry.INSTANCE.styleIds();
    private final List<ShareSlider> sliders = new ArrayList<>();
    private Component status = Component.empty();

    public SectorDistributorScreen(BlockPos pos, int[] shares, String[] styles) {
        super(Component.translatable("block.create_bulwark.sector_distributor"));
        this.pos = pos;
        this.shares = Arrays.copyOf(shares, SectorModel.COUNT);
        boolean any = false;
        for (int s : this.shares) {
            any |= s > 0;
        }
        if (!any) {
            Arrays.fill(this.shares, 50);
        }
        this.styles = Arrays.copyOf(styles, SectorModel.COUNT);
        for (int i = 0; i < this.styles.length; i++) {
            if (this.styles[i] == null) {
                this.styles[i] = "";
            }
        }
    }

    @Override
    protected void init() {
        sliders.clear();
        int w = panelWidth(), x = (width - w) / 2 + 8, y = panelTop();
        int inner = w - 16, column = (inner - 6) / 2;
        for (int i = 0; i < SectorModel.COUNT; i++) {
            int sector = i;
            int sx = x + i % 2 * (column + 6), sy = y + 42 + i / 2 * 47;
            ShareSlider slider = new ShareSlider(sx + 3, sy + 3, column - 6, sector);
            sliders.add(slider);
            addRenderableWidget(slider);
            addRenderableWidget(UiTheme.button(styleLabel(sector), b -> {
                        styles[sector] = nextStyle(styles[sector]);
                        b.setMessage(styleLabel(sector));
                    })
                    .bounds(sx + 3, sy + 24, column - 6, 16)
                    .tooltip(Tooltip.create(Component.translatable("create_bulwark.distributor.style_tip"))).build());
        }
        int by = y + 205, action = (inner - 8) / 3;
        addRenderableWidget(UiTheme.button(Component.translatable("create_bulwark.distributor.equal"), b -> {
                    Arrays.fill(shares, 50);
                    Arrays.fill(styles, "");
                    rebuildWidgets();
                })
                .bounds(x, by, action, 20)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.distributor.equal_tip"))).build());
        addRenderableWidget(UiTheme.button(Component.translatable("create_bulwark.tuner.apply"), b -> apply())
                .bounds(x + action + 4, by, action, 20).build());
        addRenderableWidget(UiTheme.button(Component.translatable("gui.done"), b -> {
            apply();
            onClose();
        }).bounds(x + inner - action, by, action, 20).build());
    }

    private int panelWidth() {
        return Math.min(356, width - 16);
    }

    private int panelTop() {
        return Math.max(2, (height - 230) / 2);
    }

    private void apply() {
        boolean equal = true;
        for (int s : shares) {
            equal &= s == shares[0];
        }
        int[] send = equal ? new int[SectorModel.COUNT] : shares.clone();
        PacketDistributor.sendToServer(new SectorDistributorPayload(pos, send, Arrays.asList(styles)));
        status = Component.translatable("create_bulwark.tuner.applied");
    }

    private String nextStyle(String cur) {
        if (styleIds.isEmpty()) {
            return "";
        }
        int i = cur.isEmpty() ? -1 : styleIds.indexOf(ResourceLocation.tryParse(cur));
        return i + 1 >= styleIds.size() ? "" : styleIds.get(i + 1).toString();
    }

    private Component styleLabel(int s) {
        String id = styles[s];
        MutableComponent name;
        if (id.isEmpty()) {
            name = Component.translatable("create_bulwark.distributor.field_style").withStyle(ChatFormatting.GRAY);
        } else {
            var def = VisualRegistry.INSTANCE.styleDef(ResourceLocation.tryParse(id));
            name = Component.translatable(def != null ? def.name() : "style." + id.replace(':', '.')).withStyle(ChatFormatting.LIGHT_PURPLE);
        }
        return Component.translatable("create_bulwark.distributor.look").append(": ").append(name);
    }

    private double percent(int s) {
        double[] w = new double[SectorModel.COUNT];
        for (int i = 0; i < w.length; i++) {
            w[i] = shares[i];
        }
        return SectorModel.normalized(w)[s] * 100;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int w = panelWidth(), x = (width - w) / 2, y = panelTop();
        UiTheme.frame(g, x, y, w, 230);
        UiTheme.titlePlate(g, font, x + 8, y + 6, w - 16, title);
        int column = (w - 22) / 2;
        for (int i = 0; i < SectorModel.COUNT; i++) {
            UiTheme.well(g, x + 8 + i % 2 * (column + 6), y + 42 + i / 2 * 47, column, 43);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int w = panelWidth(), x = (width - w) / 2 + 8, y = panelTop();
        UiTheme.centered(g, font, Component.translatable("create_bulwark.distributor.subtitle"), x, y + 28, w - 16, UiTheme.LABEL);
        int ty = y + 185;
        if (status.getString().isEmpty()) {
            Component help = Component.translatable("create_bulwark.distributor.help");
            List<FormattedText> lines = font.getSplitter().splitLines(help, w - 16, Style.EMPTY);
            for (int i = 0; i < Math.min(HELP_LINES, lines.size()); i++) {
                String line = lines.get(i).getString();
                if (i == HELP_LINES - 1 && lines.size() > HELP_LINES) {
                    line = font.plainSubstrByWidth(line, w - 16 - font.width("…")).stripTrailing() + "…";
                }
                g.drawString(font, line, x, ty + i * 10, UiTheme.LABEL, false);
            }
            if (lines.size() > HELP_LINES && mouseX >= x && mouseX < x + w - 16 && mouseY >= ty && mouseY < ty + HELP_LINES * 10) {
                g.renderTooltip(font, font.split(help, 220), mouseX, mouseY);
            }
        } else {
            UiTheme.centered(g, font, status, x, ty + 5, w - 16, UiTheme.GOOD);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class ShareSlider extends AbstractSliderButton {
        private final int sector;

        ShareSlider(int x, int y, int w, int sector) {
            super(x, y, w, 20, Component.empty(), shares[sector] / 100.0);
            this.sector = sector;
            setTooltip(Tooltip.create(Component.translatable("create_bulwark.distributor.share_tip")));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("create_bulwark.sector." + SectorModel.IDS[sector])
                    .append(String.format(Locale.ROOT, ": %.0f %%", percent(sector))));
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiTheme.slider(g, getX(), getY(), getWidth(), getHeight(), value, active, isHoveredOrFocused(), getMessage());
        }

        @Override
        protected void applyValue() {
            shares[sector] = (int) Math.round(value * 100);
            for (ShareSlider s : sliders) {
                s.updateMessage();
            }
        }
    }
}
