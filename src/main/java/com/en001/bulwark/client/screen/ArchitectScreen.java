package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.client.visual.VisualRegistry;
import com.en001.bulwark.content.shape.ShapeText;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.ArchitectApplyPayload;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.shape.ShieldTypeDef;
import com.en001.bulwark.shape.ShieldTypes;
import com.en001.bulwark.visual.Colors;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ArchitectScreen extends Screen {
    private static final int[] PALETTE = {0x5FD3FF, 0xF7CB6C, 0xCEA05A, 0xE3826C, 0x9AA49D, 0x7FD8F5, 0xFF6A4A, 0xA766CC,
            0x9BF5A0, 0xFFFFFF};
    private static final int W = 360;
    private static final int LOOKS_PER_PAGE = 8;

    private final ArchitectSession session;
    private final BlockPos core;
    private boolean overviewTab = true;
    private final OverviewPanel overview;
    private boolean shapeTab;
    private boolean passTab;
    private final PassagePanel passage;
    private boolean sidesTab;
    private final SidesPanel sides;
    private int coverageY = -1;
    private int stylePage = -1;
    private int stylePages = 1;
    private int galleryY = -1;
    private int scroll;
    private final List<PlacedWidget> bodyWidgets = new ArrayList<>();
    private record PlacedWidget(AbstractWidget widget, int y) {}

    record Layout(int x, int top, int width, int bottom) {
        static Layout fit(int width, int height) {
            int bodyWidth = Math.min(W, width - 24);
            int frameHeight = Math.min(310, height - 12);
            int top = (height - frameHeight) / 2;
            return new Layout((width - bodyWidth) / 2, top, bodyWidth, top + frameHeight);
        }

        int overviewTop() { return top + 50; }
        int contentTop() { return top + 61; }
        int contentBottom() { return bottom - 38; }
        int footer() { return bottom - 26; }
    }
    private String style;
    private int color;
    private double opacity, speed, scale;
    private String shapeType;
    private double shapeSize = 1.0;
    private float baseSize = Float.NaN;
    private boolean baseSizeOnShip;
    private double fieldPower = 1.0;
    private com.en001.bulwark.core.Tuning fieldTuning = com.en001.bulwark.core.Tuning.BALANCED;
    private com.en001.bulwark.core.EnergyBudget.Brownout fieldBrownout;
    private com.en001.bulwark.core.EnergyBudget.PulsePriority fieldPriority;
    private com.en001.bulwark.core.Protocol fieldProtocol;
    private String hovered;
    private boolean live;
    private long lastSent;
    private EditBox hex;
    private Component status = Component.empty();

    public ArchitectScreen(BlockPos table, BlockPos core, CoreStatusPayload p) {
        super(Component.translatable("create_bulwark.architect.title"));
        this.session = ArchitectSession.open(table.immutable(), core);
        this.core = session.core;
        this.style = p.style();
        this.color = p.styleColor();
        this.opacity = p.opacityMul();
        this.speed = p.speedMul();
        this.scale = p.scaleMul();
        this.shapeType = p.shapeType();
        this.shapeSize = p.shapeSize() > 0 ? p.shapeSize() : 1.0;
        this.fieldPower = p.power() > 0 ? p.power() : 1.0;
        this.fieldTuning = com.en001.bulwark.core.Tuning.byId(p.tuning());
        var en = p.report() == null ? null : p.report().energy();
        if (en != null) {
            var bs = com.en001.bulwark.core.EnergyBudget.Brownout.values();
            var ps = com.en001.bulwark.core.EnergyBudget.PulsePriority.values();
            this.fieldBrownout = bs[Math.max(0, Math.min(bs.length - 1, en.brownout()))];
            this.fieldPriority = ps[Math.max(0, Math.min(ps.length - 1, en.pulsePriority()))];
            this.fieldProtocol = com.en001.bulwark.core.Protocol.byOrdinal(en.protocol());
        }
        this.passage = new PassagePanel(session);
        this.sides = new SidesPanel(session);
        this.overview = new OverviewPanel(core);
    }

    private Layout layout() {
        return Layout.fit(width, height);
    }

    private <T extends AbstractWidget> T body(T widget) {
        bodyWidgets.add(new PlacedWidget(widget, widget.getY()));
        return addRenderableWidget(widget);
    }

    private int scrollRange(Layout layout) {
        int bottom = coverageY < 0 ? layout.contentBottom() : coverageY + 68;
        if (sidesTab) {
            bottom = Math.max(bottom, layout.contentTop() + sides.contentHeight(font, layout.width()));
        } else if (passTab) {
            bottom = Math.max(bottom, layout.contentTop() + passage.contentHeight(font, layout.width()));
        }
        for (PlacedWidget entry : bodyWidgets) {
            bottom = Math.max(bottom, entry.y() + entry.widget().getHeight());
        }
        return Math.max(0, bottom - layout.contentBottom());
    }

    private void placeBody(Layout layout) {
        scroll = Math.min(scroll, scrollRange(layout));
        for (PlacedWidget entry : bodyWidgets) {
            AbstractWidget widget = entry.widget();
            int y = entry.y() - scroll;
            widget.setY(y);
            widget.visible = y >= layout.contentTop() && y + widget.getHeight() <= layout.contentBottom();
            if (!widget.visible && getFocused() == widget) {
                setFocused(null);
                setDragging(false);
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        Layout l = layout();
        if (mouseX >= l.x() && mouseX < l.x() + l.width() && mouseY >= l.contentTop()
                && mouseY < l.contentBottom() && vertical != 0 && scrollRange(l) > 0) {
            scroll = net.minecraft.util.Mth.clamp(scroll - (int) Math.copySign(20, vertical), 0, scrollRange(l));
            placeBody(l);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        Layout l = layout();
        if (scrollRange(l) > 0 && (key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP || key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN)) {
            int step = Math.max(20, l.contentBottom() - l.contentTop() - 20);
            scroll = net.minecraft.util.Mth.clamp(scroll + (key == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN ? step : -step),
                    0, scrollRange(l));
            placeBody(l);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    protected void init() {
        Layout l = layout();
        int x = l.x(), w = l.width(), y = l.contentTop();
        bodyWidgets.clear();
        String[] keys = {"overview", "look", "shape", "passage", "sides"};
        int[] tabs = {4, 0, 1, 2, 3};
        boolean[] selected = {overviewTab, !overviewTab && !shapeTab && !passTab && !sidesTab, shapeTab, passTab, sidesTab};
        for (int i = 0; i < keys.length; i++) {
            int index = tabs[i];
            int start = w * i / keys.length, end = w * (i + 1) / keys.length;
            String key = "create_bulwark.architect.tab_" + keys[i];
            Component label = Component.translatable(key);
            Component hint = i == 0 || i >= 3 ? Component.translatable(key + "_tip") : label;
            Button button = addRenderableWidget(UiTheme.button(label, b -> tab(index))
                    .bounds(x + start, l.top() + 26, end - start - (i == 4 ? 0 : 3), 20)
                    .tooltip(Tooltip.create(hint)).build());
            UiTheme.tab(button, selected[i]);
        }
        coverageY = -1;
        galleryY = -1;
        int by = l.footer(), action = (w - 8) / 3;
        if (overviewTab) {
            addRenderableWidget(UiTheme.button(Component.translatable("create_bulwark.overview.layout", OverviewPanel.layoutName()), b -> {
                OverviewPanel.cycleLayout();
                rebuildWidgets();
            }).bounds(x, by, action, 20).tooltip(Tooltip.create(Component.translatable("create_bulwark.overview.layout_tip"))).build());
            addRenderableWidget(UiTheme.button(Component.translatable("create_bulwark.trust.title"),
                    b -> minecraft.setScreen(new TrustScreen(this, session)))
                    .bounds(x + action + 4, by, action, 20)
                    .tooltip(Tooltip.create(Component.translatable("create_bulwark.trust.tip"))).build());
            addRenderableWidget(UiTheme.button(Component.translatable("gui.done"), b -> onClose()).bounds(x + w - action, by, action, 20).build());
            return;
        }
        if (sidesTab) {
            sides.init(x, y, w, this::body);
        } else if (passTab) {
            passage.init(x, y, w, this::body, this::rebuildWidgets);
        } else if (shapeTab) {
            initShape(x, y);
        } else {
            initLook(x, y, w);
        }
        placeBody(l);
        addRenderableWidget(UiTheme.button(Component.translatable("create_bulwark.tuner.apply"), b -> {
                    sendChanges();
                    passage.apply();
                })
                .bounds(x, by, action, 20).tooltip(Tooltip.create(Component.translatable("create_bulwark.architect.apply_tip"))).build());
        addRenderableWidget(UiTheme.button(Component.translatable(live ? "create_bulwark.architect.live_on" : "create_bulwark.architect.live_off"), b -> {
            live = !live;
            rebuildWidgets();
        }).bounds(x + action + 4, by, action, 20).tooltip(Tooltip.create(Component.translatable("create_bulwark.architect.live_tip"))).build());
        addRenderableWidget(UiTheme.button(Component.translatable("gui.done"), b -> onClose()).bounds(x + w - action, by, action, 20).build());
    }

    void tab(int t) {
        scroll = 0;
        overviewTab = t == 4;
        shapeTab = t == 1;
        passTab = t == 2;
        sidesTab = t == 3;
        if (passTab) {
            passage.open();
        }
        if (sidesTab) {
            sides.open();
        }
        rebuildWidgets();
    }

    private void initLook(int x, int y, int w) {
        List<ResourceLocation> styles = VisualRegistry.INSTANCE.styleIds();
        CoreStatusPayload st = ClientCoreCache.get(core);
        boolean styleLocked = st != null && st.locked(CoreStatusPayload.LOCK_STYLE);
        boolean styleByCard = st != null && st.locked(CoreStatusPayload.CARD_STYLE);
        stylePages = Math.max(1, (styles.size() + LOOKS_PER_PAGE - 1) / LOOKS_PER_PAGE);
        if (stylePage < 0) {
            stylePage = Math.max(0, style == null || style.isEmpty() ? 0 : styles.indexOf(ResourceLocation.tryParse(style))) / LOOKS_PER_PAGE;
        }
        stylePage = Math.min(stylePage, stylePages - 1);
        int from = stylePage * LOOKS_PER_PAGE;
        for (int index = from; index < Math.min(from + LOOKS_PER_PAGE, styles.size()); index++) {
            ResourceLocation id = styles.get(index);
            int tile = index - from, col = tile % 4, row = tile / 4;
            String sid = id.toString();
            var def = VisualRegistry.INSTANCE.styleDef(id);
            Component name = Component.translatable(def != null ? def.name() : "style." + sid.replace(':', '.'));
            var b = (UiTheme.ConsoleButton) UiTheme.button(name, btn -> {
                style = sid;
                lookChanged();
                rebuildWidgets();
            }).bounds(x + w * col / 4, y + row * 22, w * (col + 1) / 4 - w * col / 4 - 3, 20).build();
            b.selected(sid.equals(style));
            b.active = !sid.equals(style) && !styleLocked && !styleByCard;
            if (styleLocked) {
                b.setTooltip(Tooltip.create(Component.translatable("create_bulwark.architect.locked")));
            } else if (styleByCard) {
                b.setTooltip(Tooltip.create(Component.translatable("create_bulwark.architect.style_by_card")));
            } else {
                b.setTooltip(Tooltip.create(name));
            }
            body(b);
        }
        y += 44;
        if (stylePages > 1) {
            galleryY = y + 5;
            Button previous = body(UiTheme.button(Component.literal("‹"), b -> {
                stylePage--;
                rebuildWidgets();
            }).bounds(x + w / 2 - 74, y, 21, 18).tooltip(Tooltip.create(Component.translatable("create_bulwark.tuner.previous"))).build());
            Button next = body(UiTheme.button(Component.literal("›"), b -> {
                stylePage++;
                rebuildWidgets();
            }).bounds(x + w / 2 + 53, y, 21, 18).tooltip(Tooltip.create(Component.translatable("create_bulwark.tuner.next"))).build());
            previous.active = stylePage > 0;
            next.active = stylePage + 1 < stylePages;
            y += 23;
        } else {
            y += 4;
        }
        for (int i = 0; i < PALETTE.length; i++) {
            int c = PALETTE[i];
            body(new Swatch(x + i * 16, y, c, () -> setColor(c)));
        }
        body(UiTheme.button(Component.translatable("create_bulwark.tuner.style_color"), b -> setColor(-1))
                .bounds(x + w - 128, y, 62, 18).tooltip(Tooltip.create(Component.translatable("create_bulwark.architect.style_color_tip"))).build());
        hex = new EditBox(font, x + w - 62, y, 62, 18, Component.translatable("create_bulwark.tuner.hex_hint"));
        hex.setMaxLength(7);
        hex.setValue(color < 0 ? "" : String.format("#%06X", color));
        hex.setTooltip(Tooltip.create(Component.translatable("create_bulwark.tuner.hex_hint")));
        hex.setResponder(s -> {
            if (s.matches("#?[0-9a-fA-F]{6}")) {
                color = Colors.parse(s, -1);
                lookChanged();
            }
        });
        body(hex);
        y += 24;
        int half = (w - 4) / 2;
        body(new Slider(x, y, half, "intensity", com.en001.bulwark.core.StyleLimits.OPACITY_MIN, com.en001.bulwark.core.StyleLimits.OPACITY_MAX, opacity, v -> {
            opacity = v;
            lookChanged();
        }));
        body(new Slider(x + half + 4, y, half, "speed", com.en001.bulwark.core.StyleLimits.SPEED_MIN, com.en001.bulwark.core.StyleLimits.SPEED_MAX, speed, v -> {
            speed = v;
            lookChanged();
        }));
        y += 24;
        int actionWidth = (w - half - 12) / 3;
        body(new Slider(x, y, half, "size", com.en001.bulwark.core.StyleLimits.SCALE_MIN, com.en001.bulwark.core.StyleLimits.SCALE_MAX, scale, v -> {
            scale = v;
            lookChanged();
        }));
        body(UiTheme.button(Component.translatable("create_bulwark.tuner.reset"), b -> {
            color = -1;
            opacity = speed = scale = 1;
            lookChanged();
            rebuildWidgets();
        }).bounds(x + half + 4, y, actionWidth, 20).build());
        body(UiTheme.button(Component.translatable("create_bulwark.tuner.copy"), b -> {
            String c = LookCode.encode(new LookCode.Look(style, color, opacity, speed, scale));
            minecraft.keyboardHandler.setClipboard(c);
            status = Component.translatable("create_bulwark.tuner.copied");
        }).bounds(x + half + actionWidth + 8, y, actionWidth, 20).tooltip(Tooltip.create(Component.translatable("create_bulwark.architect.code_copy_tip"))).build());
        body(UiTheme.button(Component.translatable("create_bulwark.tuner.paste"), b -> {
            LookCode.Look l = LookCode.decode(minecraft.keyboardHandler.getClipboard());
            if (l == null) {
                status = Component.translatable("create_bulwark.tuner.bad_code");
                return;
            }
            CoreStatusPayload cs = ClientCoreCache.get(core);
            if (cs == null || !cs.locked(CoreStatusPayload.CARD_STYLE)) {
                style = l.style();
            }
            color = l.color();
            opacity = l.opacity();
            speed = l.speed();
            scale = l.scale();
            lookChanged();
            rebuildWidgets();
            status = Component.translatable("create_bulwark.tuner.imported");
        }).bounds(x + w - actionWidth, y, actionWidth, 20).tooltip(Tooltip.create(Component.translatable("create_bulwark.architect.code_paste_tip"))).build());
    }

    private void setColor(int c) {
        color = c;
        if (hex != null) {
            hex.setValue(c < 0 ? "" : String.format("#%06X", c));
        }
        lookChanged();
    }

    private void lookChanged() {
        session.dirtyLook = true;
        status = Component.translatable("create_bulwark.architect.unsaved");
    }

    private static int shapeColumn(int width) {
        return Math.max(170, Math.min(216, width - 124));
    }

    private void initShape(int x, int y) {
        CoreStatusPayload p = ClientCoreCache.get(core);
        boolean onShip = p != null && p.has(CoreStatusPayload.FLAG_ON_SHIP);
        List<ShieldTypeDef> all = ShieldTypes.all();
        int column = shapeColumn(layout().width()), half = (column - 2) / 2, second = x + half + 2;
        var none = (UiTheme.ConsoleButton) UiTheme.button(Component.translatable("create_bulwark.architect.no_type"), b -> pickShape(""))
                .bounds(x, y, column, 18).tooltip(Tooltip.create(Component.translatable("create_bulwark.architect.no_type_tip"))).build();
        boolean typeLocked = p != null && (p.locked(CoreStatusPayload.LOCK_TYPE) || p.locked(CoreStatusPayload.CARD_TYPE)
                || p.locked(CoreStatusPayload.TYPE_NEEDS_LENS));
        boolean typeByCard = p != null && p.locked(CoreStatusPayload.CARD_TYPE);
        boolean sizeLocked = p != null && p.locked(CoreStatusPayload.LOCK_SIZE);
        boolean powerLocked = p != null && p.locked(CoreStatusPayload.LOCK_POWER);
        Tooltip lockedTip = Tooltip.create(Component.translatable("create_bulwark.architect.locked"));
        Tooltip typeTip = typeByCard ? Tooltip.create(Component.translatable("create_bulwark.architect.type_by_card"))
                : p != null && p.locked(CoreStatusPayload.TYPE_NEEDS_LENS) ? Tooltip.create(Component.translatable("create_bulwark.architect.type_needs_lens"))
                : lockedTip;
        none.active = !shapeType.isEmpty() && !typeLocked;
        none.selected(shapeType.isEmpty());
        body(none);
        y += 20;
        for (int i = 0; i < all.size(); i++) {
            ShieldTypeDef def = all.get(i);
            boolean usable = def.kind(onShip) != null;
            Component name = ShapeText.name(def.id()).withStyle(usable ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY);
            TypeButton b = new TypeButton(i % 2 == 0 ? x : second, y + (i / 2) * 20, half, 18, name, def.id(), () -> pickShape(def.id()));
            b.selected(def.id().equals(shapeType));
            b.active = usable && !def.id().equals(shapeType) && !typeLocked;
            if (typeLocked) {
                b.setTooltip(typeTip);
            } else if (!usable) {
                b.setTooltip(Tooltip.create(Component.translatable("create_bulwark.shape.only_" + def.onlyOn())));
            }
            body(b);
        }
        int sy = y + ((all.size() + 1) / 2) * 20 + 6;
        Slider size = body(new Slider(x, sy, half, "shield_size", 0.5, 3.0, shapeSize, v -> {
            shapeSize = Math.round(v * 20.0) / 20.0;
            session.dirtyShape = true;
            status = Component.translatable("create_bulwark.architect.unsaved");
        }));
        if (sizeLocked) {
            size.active = false;
            size.setTooltip(lockedTip);
        }
        com.en001.bulwark.core.GeneratorClass cls = p == null ? null : p.generatorClassOrNull();
        Slider strength = body(new Slider(second, sy, half, "field_power", 0.5, cls == null ? 3.0 : cls.maxStrength(), fieldPower, v -> {
            fieldPower = Math.round(v * 20.0) / 20.0;
            session.dirtyShape = true;
            status = Component.translatable("create_bulwark.architect.unsaved");
        }));
        if (powerLocked) {
            strength.active = false;
            strength.setTooltip(lockedTip);
        }
        body(UiTheme.button(Component.translatable("create_bulwark.architect.tuning",
                                Component.translatable("create_bulwark.tuning_short." + fieldTuning.id())), b -> {
                    fieldTuning = fieldTuning.next();
                    session.dirtyShape = true;
                    status = Component.translatable("create_bulwark.architect.unsaved");
                    rebuildWidgets();
                })
                .bounds(x, sy + 22, half, 18)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.tuning." + fieldTuning.id() + "_tip")
                        .append("\n\n").append(Component.translatable("create_bulwark.architect.tuning_tip")))).build());
        var protocolNow = fieldProtocol == null ? com.en001.bulwark.core.Protocol.BALANCED : fieldProtocol;
        body(UiTheme.button(Component.translatable("create_bulwark.architect.protocol",
                                Component.translatable("create_bulwark.protocol." + protocolNow.id())), b -> {
                    fieldProtocol = com.en001.bulwark.core.Protocol.byOrdinal(
                            (protocolNow.ordinal() + 1) % com.en001.bulwark.core.Protocol.values().length);
                    session.dirtyShape = true;
                    status = Component.translatable("create_bulwark.architect.unsaved");
                    rebuildWidgets();
                })
                .bounds(second, sy + 22, half, 18)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.protocol.title").append("\n")
                        .append(Component.translatable("create_bulwark.protocol." + protocolNow.id() + ".desc")))).build());
        var bNow = fieldBrownout == null ? com.en001.bulwark.core.EnergyBudget.Brownout.WEAKEN : fieldBrownout;
        var pNow = fieldPriority == null ? com.en001.bulwark.core.EnergyBudget.PulsePriority.BALANCED : fieldPriority;
        body(UiTheme.button(Component.translatable("create_bulwark.architect.brownout",
                                Component.translatable("create_bulwark.economy.brownout_short." + bNow.id())), b -> {
                    var all2 = com.en001.bulwark.core.EnergyBudget.Brownout.values();
                    fieldBrownout = all2[(bNow.ordinal() + 1) % all2.length];
                    session.dirtyShape = true;
                    status = Component.translatable("create_bulwark.architect.unsaved");
                    rebuildWidgets();
                })
                .bounds(x, sy + 44, half, 18)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.economy.brownout." + bNow.id())
                        .append("\n\n").append(Component.translatable("create_bulwark.architect.brownout_tip")))).build());
        body(UiTheme.button(Component.translatable("create_bulwark.architect.priority",
                                Component.translatable("create_bulwark.economy.priority_short." + pNow.id())), b -> {
                    var all3 = com.en001.bulwark.core.EnergyBudget.PulsePriority.values();
                    fieldPriority = all3[(pNow.ordinal() + 1) % all3.length];
                    session.dirtyShape = true;
                    status = Component.translatable("create_bulwark.architect.unsaved");
                    rebuildWidgets();
                })
                .bounds(second, sy + 44, half, 18)
                .tooltip(Tooltip.create(Component.translatable("create_bulwark.economy.priority." + pNow.id())
                        .append("\n\n").append(Component.translatable("create_bulwark.architect.priority_tip")))).build());
        double baseMin = onShip ? 0.0 : cls != null ? cls.clampRadius(0) : 1.0;
        if (p != null && p.maxBaseSize() > baseMin) {
            double shown = Float.isFinite(baseSize) && baseSizeOnShip == onShip ? baseSize : p.baseSize();
            Slider base = body(new Slider(x, sy + 66, column, onShip ? "hull_clearance" : "ground_radius", baseMin, p.maxBaseSize(), shown, v -> {
                baseSize = (float) halfBlock(v);
                baseSizeOnShip = onShip;
                session.dirtyShape = true;
                status = Component.translatable("create_bulwark.architect.unsaved");
            }));
            if (onShip) {
                base.labelled(v -> Component.translatable("create_bulwark.architect.hull_clearance",
                        String.format(Locale.ROOT, "%.1f", halfBlock(v))));
            } else {
                base.labelled(v -> Component.translatable("create_bulwark.architect.ground_radius",
                        String.format(Locale.ROOT, "%.1f", cls != null ? cls.clampRadius(halfBlock(v) * shapeSize)
                                : Math.min(com.en001.bulwark.shape.ShapeServer.MAX_GROUND_RADIUS, halfBlock(v) * shapeSize)),
                        String.format(Locale.ROOT, "%.1f", halfBlock(v))));
            }
            sy += 22;
        }
        coverageY = sy + 68;
    }

    private static double halfBlock(double size) {
        return Math.round(size * 2.0) / 2.0;
    }

    private void pickShape(String id) {
        shapeType = id;
        session.dirtyShape = true;
        status = Component.translatable("create_bulwark.architect.unsaved");
        rebuildWidgets();
    }

    private ArchitectApplyPayload edit(boolean look, boolean shape) {
        return new ArchitectApplyPayload(session.table, look, style == null ? "" : style, color, (float) opacity,
                (float) speed, (float) scale, shape, shapeType == null ? "" : shapeType, (float) shapeSize, (float) fieldPower,
                (byte) fieldTuning.ordinal(), ArchitectApplyPayload.SECTORS_KEEP, false, (byte) 0, (byte) 0, (byte) 0,
                (byte) (fieldBrownout == null ? 0 : fieldBrownout.ordinal() + 1), (byte) (fieldPriority == null ? 0 : fieldPriority.ordinal() + 1),
                baseSizeOnShip, shape ? baseSize : Float.NaN, (byte) (fieldProtocol == null ? 0 : fieldProtocol.ordinal() + 1));
    }

    private void sendChanges() {
        if (session.apply(this::edit)) {
            baseSize = Float.NaN;
            lastSent = System.currentTimeMillis();
            status = Component.translatable("create_bulwark.tuner.applied");
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!session.connected()) {
            onClose();
            return;
        }
        if (live && (session.dirtyLook || session.dirtyShape) && System.currentTimeMillis() - lastSent > 250) {
            sendChanges();
        }
        if (live) {
            passage.tickLive();
        }
        if (passTab && passage.justLoaded()) {
            rebuildWidgets();
        }
        if (sidesTab && sides.tick()) {
            rebuildWidgets();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        Layout l = layout();
        int x = l.x(), w = l.width();
        UiTheme.frame(g, x - 10, l.top(), w + 20, l.bottom() - l.top());
        UiTheme.titlePlate(g, font, x, l.top() + 5, w, title);
        int top = overviewTab ? l.overviewTop() : l.contentTop();
        UiTheme.panel(g, x - 3, top - 2, w + 6, l.contentBottom() - top + 4);
        UiTheme.well(g, x, l.footer() - 11, w, 10);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        hovered = null;
        super.render(g, mouseX, mouseY, partialTick);
        Layout l = layout();
        int x = l.x(), w = l.width(), top = overviewTab ? l.overviewTop() : l.contentTop(), bottom = l.contentBottom();
        CoreStatusPayload p = ClientCoreCache.get(core);
        if (p != null && !overviewTab) {
            CoreState s = CoreState.byId(p.state());
            String pct = p.maxIntegrity() > 0 ? String.format(Locale.ROOT, " · %.0f %%", p.integrity() / p.maxIntegrity() * 100) : "";
            net.minecraft.network.chat.MutableComponent head = Component.translatable(s.key()).append(pct);
            if (p.upkeepFe() > 0 && p.energyFunded() < 0.999f) {
                head.append(Component.literal(" · ⚠ ").append(Component.translatable("create_bulwark.architect.no_fe")).withStyle(ChatFormatting.RED));
            }
            UiTheme.centered(g, font, head, x, l.top() + 49, w, UiTheme.LABEL);
        }
        g.enableScissor(x, top, x + w, bottom);
        if (shapeTab) {
            String show = hovered != null ? hovered : shapeType;
            int px = x + shapeColumn(w) + 10, py = top + 4 - scroll;
            UiTheme.well(g, px - 5, top, x + w - px + 5, bottom - top);
            if (show == null || show.isEmpty()) {
                drawWrapped(g, Component.translatable("create_bulwark.architect.no_type_tip"), px, py, x + w - px - 4, UiTheme.LABEL);
            } else {
                List<Component> lines = new ArrayList<>();
                lines.add(ShapeText.name(show).withStyle(ChatFormatting.AQUA));
                ShapeText.describe(show, ShieldTypes.get(show), lines, true);
                int yy = py;
                for (Component c : lines) {
                    yy = drawWrapped(g, c, px, yy, x + w - px - 4, UiTheme.VALUE);
                }
            }
        }
        if (overviewTab) {
            overview.render(g, font, x + 4, top + 4, w - 8, bottom - top - 8);
        }
        if (passTab) {
            passage.render(g, font, x, top - scroll, w, bottom);
        }
        if (sidesTab) {
            sides.render(g, font, x, top - scroll, w, bottom);
        }
        if (galleryY >= 0) {
            UiTheme.centered(g, font, Component.translatable("book.pageIndicator", stylePage + 1, stylePages),
                    x + w / 2 - 50, galleryY - scroll, 100, UiTheme.LABEL);
        }
        if (shapeTab && coverageY > 0 && p != null) {
            int cy = coverageY - scroll;
            Locale loc = com.en001.bulwark.client.ClientLang.locale();
            if (p.upkeepFe() > 0) {
                boolean sameType = (shapeType == null ? "" : shapeType).equals(p.shapeType());
                Component cost = sameType
                        ? Component.translatable("create_bulwark.architect.cost", String.format(loc, "%,.0f", estimateUpkeep(p)),
                        String.format(loc, "%,.0f", p.upkeepFe()))
                        : Component.translatable("create_bulwark.architect.cost_new_type", String.format(loc, "%,.0f", p.upkeepFe()));
                cy = drawWrapped(g, cost, x, cy, shapeColumn(w), 0xF7CB6C);
                var en = p.report() == null ? null : p.report().energy();
                if (en != null && en.fullHold() > 0 && sameType) {
                    double need = estimateFullDraw(p, en);
                    boolean shortFe = need > en.intake() * 1.02 && p.feStored() < p.feCapacity() * 0.98f;
                    cy = drawWrapped(g, Component.translatable(shortFe ? "create_bulwark.architect.energy_preview_short"
                                    : "create_bulwark.architect.energy_preview", String.format(loc, "%,.0f", need),
                            String.format(loc, "%,.0f", en.intake())), x, cy, shapeColumn(w), shortFe ? 0xFF7A6A : 0xB0B8B0);
                }
            }
            if (p.coverage() >= 0) {
                boolean full = p.coverage() >= 0.9995;
                cy = drawWrapped(g, Component.translatable("create_bulwark.shape.goggles_coverage",
                        String.format(loc, "%.1f %%", p.coverage() * 100.0)), x, cy, shapeColumn(w), full ? 0x9BF5A0 : 0xF7CB6C);
                if (!full) {
                    drawWrapped(g, Component.translatable("create_bulwark.architect.coverage_hint"), x, cy, shapeColumn(w), 0xB0B8B0);
                }
            }
        }
        g.disableScissor();
        int range = scrollRange(l);
        if (range > 0) {
            int bar = x + w + 4, visible = bottom - top;
            int length = Math.max(10, visible * visible / (visible + range));
            int offset = (visible - length) * scroll / range;
            g.fill(bar, top, bar + 3, bottom, UiTheme.TRACK);
            g.fill(bar, top + offset, bar + 3, top + offset + length, UiTheme.HEADING);
        }
        UiTheme.centered(g, font, status, x + 4, l.footer() - 10, w - 8,
                session.dirtyLook || session.dirtyShape || passage.dirty() ? UiTheme.WARN : UiTheme.GOOD);
    }

    private double estimateUpkeep(CoreStatusPayload p) {
        double size0 = p.shapeSize() > 0 ? p.shapeSize() : 1.0;
        float[] areas = p.report() == null ? new float[0] : p.report().areaBySize();
        return protocolRatio(p.report() == null ? null : p.report().energy()) * com.en001.bulwark.core.EnergyEstimate.afterArea(p.upkeepFe(),
                com.en001.bulwark.shape.SizeRange.interpolate(areas, size0), com.en001.bulwark.shape.SizeRange.interpolate(areas, shapeSize),
                size0, shapeSize, p.power() > 0 ? p.power() : 1.0, fieldPower,
                com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.ENERGY_AREA_EXPONENT),
                com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.ENERGY_POWER_EXPONENT));
    }

    private double estimateFullDraw(CoreStatusPayload p, com.en001.bulwark.network.FieldReport.Energy en) {
        double size0 = p.shapeSize() > 0 ? p.shapeSize() : 1.0;
        float[] areas = p.report().areaBySize();
        double a0 = com.en001.bulwark.shape.SizeRange.interpolate(areas, size0);
        double a1 = com.en001.bulwark.shape.SizeRange.interpolate(areas, shapeSize);
        double hold = com.en001.bulwark.core.EnergyEstimate.afterArea(en.fullHold(), a0, a1, size0, shapeSize,
                p.power() > 0 ? p.power() : 1.0, fieldPower,
                com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.ENERGY_AREA_EXPONENT),
                com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.ENERGY_POWER_EXPONENT));
        double areaRatio = a0 > 0 && a1 > 0 ? a1 / a0 : Math.pow(Math.max(0.05, shapeSize) / Math.max(0.05, size0), 2.0);
        return hold * protocolRatio(en) + Math.max(0.0, en.fullBurn()) * areaRatio;
    }

    private double protocolRatio(com.en001.bulwark.network.FieldReport.Energy en) {
        var chosen = fieldProtocol;
        return en == null || chosen == null || chosen.ordinal() == en.protocol() || chosen == com.en001.bulwark.core.Protocol.AUTOMATIC ? 1.0
                : chosen.upkeep() / com.en001.bulwark.core.Protocol.byOrdinal(en.protocolNow()).upkeep();
    }

    private int drawWrapped(GuiGraphics g, Component c, int x, int y, int w, int color) {
        for (FormattedCharSequence line : font.split(c, w)) {
            g.drawString(font, line, x, y, color);
            y += 10;
        }
        return y + 1;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private final class TypeButton extends UiTheme.ConsoleButton {
        private final String id;

        TypeButton(int x, int y, int w, int h, Component name, String id, Runnable onPress) {
            super(x, y, w, h, name, b -> onPress.run());
            this.id = id;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            super.renderWidget(g, mouseX, mouseY, partialTick);
            if (isHoveredOrFocused()) {
                hovered = id;
            }
        }
    }

    private final class Swatch extends Button {
        private final int swatchColor;

        Swatch(int x, int y, int color, Runnable onPress) {
            super(x, y, 14, 18, Component.literal(String.format(Locale.ROOT, "#%06X", color)), b -> onPress.run(), DEFAULT_NARRATION);
            this.swatchColor = color;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? UiTheme.VALUE : color == swatchColor ? UiTheme.HEADING : UiTheme.TRACK);
            g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, 0xFF000000 | swatchColor);
        }
    }

    private static final class Slider extends AbstractSliderButton {
        private final String key;
        private final double min, max;
        private final java.util.function.DoubleConsumer sink;
        private java.util.function.DoubleFunction<Component> label;

        Slider labelled(java.util.function.DoubleFunction<Component> label) {
            this.label = label;
            updateMessage();
            return this;
        }

        Slider(int x, int y, int w, String key, double min, double max, double value, java.util.function.DoubleConsumer sink) {
            super(x, y, w, 20, Component.empty(), (Math.max(min, Math.min(max, value)) - min) / (max - min));
            this.key = key;
            this.min = min;
            this.max = max;
            this.sink = sink;
            setTooltip(Tooltip.create(Component.translatable("create_bulwark.architect." + key + "_tip")));
            updateMessage();
        }

        private double real() {
            return min + value * (max - min);
        }

        @Override
        protected void updateMessage() {
            setMessage(label != null ? label.apply(real())
                    : Component.translatable("create_bulwark.architect." + key, String.format(Locale.ROOT, "%.2f", real())));
        }

        @Override
        protected void applyValue() {
            sink.accept(real());
        }

        @Override
        public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            if (label != null) {
                updateMessage();
            }
            UiTheme.slider(g, getX(), getY(), getWidth(), getHeight(), value, active, isHoveredOrFocused(), getMessage());
        }
    }
}
