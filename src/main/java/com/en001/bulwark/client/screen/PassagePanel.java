package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.ClientPassageCache;
import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageRules.Category;
import com.en001.bulwark.core.PassageRules.Gate;
import com.en001.bulwark.network.PassagePayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

final class PassagePanel {
    private static final int COLS = 3;

    private final ArchitectSession session;
    private final BlockPos core;
    private PassageRules edit;
    private PassageRules base;
    private boolean asBase;
    private boolean dirty;
    private long lastSent;
    private boolean built;
    private int page;
    private Button filterButton;

    PassagePanel(ArchitectSession session) {
        this.session = session;
        this.core = session.core;
    }

    void open() {
        built = false;
        if (!dirty) {
            edit = null;
            ClientPassageCache.remove(core);
        }
        session.send(new PassagePayloads.Request(session.table));
    }

    boolean justLoaded() {
        return !built && loaded();
    }

    boolean dirty() {
        return dirty;
    }

    private boolean loaded() {
        if (edit == null) {
            ClientPassageCache.Entry e = ClientPassageCache.get(core);
            if (e != null) {
                base = e.base();
                edit = e.effective().copy();
                asBase = e.own() == null;
            }
        }
        return edit != null;
    }

    void init(int x, int y, int w, Consumer<AbstractWidget> add, Runnable rebuild) {
        built = loaded();
        if (!built) {
            return;
        }
        if (page == 1) {
            initOptions(x, y, w, add, rebuild);
            return;
        }
        int cell = w / COLS;
        int half = (w - 4) / 2;
        int right = x + w - half;
        Category[] cats = Category.values();
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            Button b = UiTheme.button(label(c), btn -> {
                        edit.setGate(c, edit.gate(c).next());
                        changed();
                        rebuild.run();
                    })
                    .bounds(x + (i % COLS) * cell, y + (i / COLS) * 20, cell - 2, 18)
                    .tooltip(Tooltip.create(Component.translatable("create_bulwark.passage.cat." + c.id() + "_tip")
                            .append("\n\n").append(Component.translatable("create_bulwark.passage.gate." + edit.gate(c).id() + "_tip"))))
                    .build();
            add.accept(b);
        }
        int slot = cats.length;
        Button reset = UiTheme.button(Component.translatable("create_bulwark.passage.reset"), btn -> {
                    edit = (base != null ? base : edit).copy();
                    asBase = true;
                    dirty = true;
                    rebuild.run();
                })
                .bounds(x + (slot % COLS) * cell, y + (slot / COLS) * 20, cell - 2, 18)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.passage.reset_tip"))).build();
        reset.active = !asBase;
        add.accept(reset);

        int sy = y + ((cats.length + COLS) / COLS) * 20 + 4;
        add.accept(new Slider(x, sy, half, "walk", edit.walkSpeed(), v -> {
            edit.setWalkSpeed(v);
            changed();
        }));
        boolean allies = edit.alliesPass();
        add.accept(UiTheme.button(Component.translatable("create_bulwark.passage.allies").append(": ")
                                .append(Component.translatable(allies ? "create_bulwark.passage.allies.pass" : "create_bulwark.passage.allies.rules")
                                        .withStyle(allies ? ChatFormatting.GREEN : ChatFormatting.GRAY)), btn -> {
                    edit.setAlliesPass(!edit.alliesPass());
                    changed();
                    rebuild.run();
                })
                .bounds(right, sy, half, 20)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.passage.allies_tip"))).build());
        add.accept(new RepelSlider(x, sy + 24, half, edit.repel(defaultRepel()), v -> {
            edit.setRepel(v);
            changed();
        }));
        int on = Integer.bitCount(edit.extrasMask()) + (filter().isEmpty() ? 0 : 1);
        MutableComponent more = Component.translatable("create_bulwark.passage.options");
        if (on > 0) {
            more.append(Component.literal(" (" + on + ")").withStyle(ChatFormatting.AQUA));
        }
        add.accept(UiTheme.button(more.append(" \u203a"), btn -> {
                    page = 1;
                    rebuild.run();
                })
                .bounds(right, sy + 24, half, 20)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.passage.options_tip"))).build());
    }

    private void initOptions(int x, int y, int w, Consumer<AbstractWidget> add, Runnable rebuild) {
        int cell = w / COLS;
        PassageRules.Extra[] toggles = {PassageRules.Extra.SOLID, PassageRules.Extra.REPULSE, PassageRules.Extra.TELEPORT,
                PassageRules.Extra.SANCTUARY, null, PassageRules.Extra.WEATHER, PassageRules.Extra.MUFFLE};
        for (int i = 0; i < toggles.length; i++) {
            PassageRules.Extra e = toggles[i];
            int bx = x + (i % COLS) * cell, by = y + (i / COLS) * 20;
            if (e == null) {
                add.accept(UiTheme.button(fluidsLabel(), btn -> {
                            boolean pocket = edit.has(PassageRules.Extra.POCKET), fluids = edit.has(PassageRules.Extra.FLUIDS);
                            edit.set(PassageRules.Extra.FLUIDS, !pocket && !fluids);
                            edit.set(PassageRules.Extra.POCKET, fluids && !pocket);
                            changed();
                            rebuild.run();
                        })
                        .bounds(bx, by, cell - 2, 18)
                        .tooltip(Tooltip.create(Component.translatable("create_bulwark.passage.extra.fluids_tip"))).build());
                continue;
            }
            boolean v = edit.has(e);
            add.accept(UiTheme.button(Component.translatable("create_bulwark.passage.extra." + e.id()).append(": ")
                                    .append(Component.translatable(v ? "create_bulwark.passage.on" : "create_bulwark.passage.off")
                                            .withStyle(v ? ChatFormatting.GREEN : ChatFormatting.GRAY)), btn -> {
                        edit.set(e, !edit.has(e));
                        changed();
                        rebuild.run();
                    })
                    .bounds(bx, by, cell - 2, 18)
                    .tooltip(Tooltip.create(Component.translatable("create_bulwark.passage.extra." + e.id() + "_tip"))).build());
        }
        int filterWidth = 2 * w / 3 - 2;
        int fy = y + 3 * 20 + 4;
        filterButton = UiTheme.button(filterLabel(), btn -> session.send(new PassagePayloads.Filter(session.table, false)))
                .bounds(x, fy, filterWidth, 20)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.passage.filter_tip"))).build();
        add.accept(filterButton);
        add.accept(UiTheme.button(Component.translatable("create_bulwark.passage.filter_clear"),
                        btn -> session.send(new PassagePayloads.Filter(session.table, true)))
                .bounds(x + filterWidth + 4, fy, w - filterWidth - 4, 20)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.passage.filter_clear_tip"))).build());
        add.accept(UiTheme.button(Component.literal("\u2039 ").append(Component.translatable("create_bulwark.passage.back")), btn -> {
                    page = 0;
                    filterButton = null;
                    rebuild.run();
                })
                .bounds(x, fy + 24, (w - 4) / 2, 20).build());
    }

    private MutableComponent fluidsLabel() {
        String mode = edit.has(PassageRules.Extra.POCKET) ? "pocket" : edit.has(PassageRules.Extra.FLUIDS) ? "block" : "off";
        ChatFormatting c = "off".equals(mode) ? ChatFormatting.GRAY : "pocket".equals(mode) ? ChatFormatting.AQUA : ChatFormatting.GREEN;
        return Component.translatable("create_bulwark.passage.extra.fluids").append(": ")
                .append(Component.translatable("create_bulwark.passage.fluids." + mode).withStyle(c));
    }

    private net.minecraft.world.item.ItemStack filter() {
        ClientPassageCache.Entry e = ClientPassageCache.get(core);
        return e == null || e.filter() == null ? net.minecraft.world.item.ItemStack.EMPTY : e.filter();
    }

    private Component filterLabel() {
        net.minecraft.world.item.ItemStack f = filter();
        return Component.translatable("create_bulwark.passage.filter").append(": ").append(f.isEmpty()
                ? Component.translatable("create_bulwark.passage.filter_none").withStyle(ChatFormatting.GRAY)
                : f.getHoverName().copy().withStyle(ChatFormatting.AQUA));
    }

    private static double defaultRepel() {
        return com.en001.bulwark.core.PassageConfig.defaultRepel();
    }

    private MutableComponent label(Category c) {
        Gate g = edit.gate(c);
        ChatFormatting colour = switch (g) {
            case PASS -> ChatFormatting.GREEN;
            case BLOCK -> ChatFormatting.RED;
            default -> ChatFormatting.GOLD;
        };
        return Component.translatable("create_bulwark.passage.cat." + c.id()).append(": ")
                .append(Component.translatable("create_bulwark.passage.gate." + g.id()).withStyle(colour));
    }

    private void changed() {
        asBase = false;
        dirty = true;
    }

    void apply() {
        if (!dirty || edit == null) {
            return;
        }
        if (session.send(new PassagePayloads.Apply(session.table, asBase ? "" : edit.encode()))) {
            dirty = false;
            lastSent = System.currentTimeMillis();
        }
    }

    void tickLive() {
        if (dirty && System.currentTimeMillis() - lastSent > 250) {
            apply();
        }
    }

    private int lastControlTop() {
        return (page == 1 ? 3 : (Category.values().length + COLS) / COLS) * 20
                + (page == 1 ? 28 : 52);
    }

    private Component helpText() {
        return Component.translatable(page == 1 ? "create_bulwark.passage.options_help" : "create_bulwark.passage.help");
    }

    int contentHeight(Font font, int width) {
        return loaded() ? lastControlTop() + 38 + font.split(helpText(), width).size() * 10 : 10;
    }

    void render(GuiGraphics g, Font font, int x, int y, int w, int bottom) {
        if (!loaded()) {
            g.drawString(font, Component.translatable("create_bulwark.passage.loading"), x, y, UiTheme.LABEL);
            return;
        }
        if (page == 1 && filterButton != null) {
            filterButton.setMessage(filterLabel());
        }
        Component who = Component.translatable(asBase ? "create_bulwark.passage.is_base" : "create_bulwark.passage.is_own");
        int ty = y + lastControlTop() + 26;
        g.drawString(font, who, x, ty, asBase ? UiTheme.LABEL : UiTheme.PULSE_HI, false);
        ty += 12;
        for (FormattedCharSequence line : font.split(helpText(), w)) {
            if (ty + 9 > bottom) {
                break;
            }
            g.drawString(font, line, x, ty, UiTheme.LABEL, false);
            ty += 10;
        }
    }

    private static final class RepelSlider extends AbstractSliderButton {
        private final DoubleConsumer sink;

        RepelSlider(int x, int y, int w, double value, DoubleConsumer sink) {
            super(x, y, w, 20, Component.empty(), Math.max(0, Math.min(1, value)));
            this.sink = sink;
            setTooltip(Tooltip.create(Component.translatable("create_bulwark.passage.repel_tip")));
            updateMessage();
        }

        private double real() {
            return Math.round(value * 20.0) / 20.0;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("create_bulwark.passage.repel", String.format(Locale.ROOT, "%.0f %%", real() * 100)));
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiTheme.slider(g, getX(), getY(), getWidth(), getHeight(), value, active, isHoveredOrFocused(), getMessage());
        }

        @Override
        protected void applyValue() {
            sink.accept(real());
        }
    }

    private static final class Slider extends AbstractSliderButton {
        private static final double MAX = PassageRules.MAX_SPEED;
        private final String key;
        private final DoubleConsumer sink;

        Slider(int x, int y, int w, String key, double value, DoubleConsumer sink) {
            super(x, y, w, 20, Component.empty(), Math.max(0, Math.min(MAX, value)) / MAX);
            this.key = key;
            this.sink = sink;
            setTooltip(Tooltip.create(Component.translatable("create_bulwark.passage." + key + "_tip")));
            updateMessage();
        }

        private double real() {
            return Math.round(value * MAX * 20.0) / 20.0;
        }

        @Override
        protected void updateMessage() {
            double v = real();
            setMessage("walk".equals(key) && v <= 0 ? Component.translatable("create_bulwark.passage.walk_off")
                    : Component.translatable("create_bulwark.passage." + key, String.format(Locale.ROOT, "%.2f", v)));
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            UiTheme.slider(g, getX(), getY(), getWidth(), getHeight(), value, active, isHoveredOrFocused(), getMessage());
        }

        @Override
        protected void applyValue() {
            sink.accept(real());
        }
    }
}
