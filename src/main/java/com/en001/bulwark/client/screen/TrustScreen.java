package com.en001.bulwark.client.screen;

import com.en001.bulwark.network.FieldTrustPayloads;
import com.en001.bulwark.network.FieldTrustPayloads.TrustList;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class TrustScreen extends Screen {
    private final ArchitectScreen parent;
    private final ArchitectSession session;
    private final BlockPos core;
    private TrustList view;
    private EditBox name;
    private Button add;
    private int page, rows, x, y, w, h;
    private int waitTicks;
    private byte pending;
    private String target = "";
    private Component notice;

    TrustScreen(ArchitectScreen parent, ArchitectSession session) {
        super(label("title"));
        this.parent = parent;
        this.session = session;
        this.core = session.core;
        request(FieldTrustPayloads.LIST, "");
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("create_bulwark.trust." + key, args);
    }

    private void request(byte action, String player) {
        FieldTrustPayloads.CLIENT.remove(core);
        pending = action;
        target = player;
        waitTicks = 80;
        notice = label("waiting");
        session.send(new FieldTrustPayloads.Request(session.table, action, player));
    }

    private boolean editable() {
        return view != null && !view.owner().isEmpty();
    }

    private int pages() {
        return editable() ? Math.max(1, (view.trusted().size() + rows - 1) / rows) : 1;
    }

    @Override
    protected void init() {
        w = Math.min(328, width - 32);
        rows = Math.max(1, Math.min(6, (height - 150) / 22));
        h = 132 + rows * 22;
        x = (width - w) / 2;
        y = (height - h) / 2;
        page = Math.min(page, pages() - 1);
        int bottom = y + h - 28;
        addRenderableWidget(UiTheme.button(Component.translatable("gui.back"), b -> onClose())
                .bounds(x + w - 80, bottom, 80, 20).build());
        if (!editable()) {
            return;
        }
        String typed = name == null ? "" : name.getValue();
        name = addRenderableWidget(new EditBox(font, x + 5, y + 44, w - 102, 18, label("player")));
        name.setMaxLength(16);
        name.setHint(label("player"));
        name.setValue(typed);
        add = addRenderableWidget(UiTheme.button(label("grant"), b -> {
            request(FieldTrustPayloads.ADD, name.getValue().trim());
            rebuildWidgets();
        }).bounds(x + w - 90, y + 43, 86, 20).build());
        name.setResponder(value -> add.active = waitTicks == 0 && !value.isBlank());
        name.setEditable(waitTicks == 0);
        add.active = waitTicks == 0 && !typed.isBlank();
        for (int i = 0; i < rows && page * rows + i < view.trusted().size(); i++) {
            String player = view.trusted().get(page * rows + i);
            addRenderableWidget(UiTheme.button(label("revoke"), b -> {
                request(FieldTrustPayloads.REMOVE, player);
                rebuildWidgets();
            }).bounds(x + w - 90, y + 83 + i * 22, 86, 19).build()).active = waitTicks == 0;
        }
        if (pages() > 1) {
            addRenderableWidget(UiTheme.button(Component.literal("<"), b -> {
                page--;
                rebuildWidgets();
            }).bounds(x, bottom, 22, 20).build()).active = page > 0;
            addRenderableWidget(UiTheme.button(Component.literal(">"), b -> {
                page++;
                rebuildWidgets();
            }).bounds(x + 78, bottom, 22, 20).build()).active = page + 1 < pages();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (!session.connected()) {
            minecraft.setScreen(null);
            return;
        }
        TrustList reply = FieldTrustPayloads.CLIENT.remove(core);
        if (reply != null) {
            view = reply;
            waitTicks = 0;
            notice = label("tip");
            if (!editable()) {
                notice = label("not_owner");
            } else if (pending == FieldTrustPayloads.ADD) {
                if (reply.trusted().stream().anyMatch(target::equalsIgnoreCase)) {
                    notice = label("added", target);
                    name.setValue("");
                    page = 0;
                } else {
                    notice = reply.trusted().stream().filter(e -> FieldTrustPayloads.computerOf(e) < 0).count() >= 64 ? label("full") : label("online");
                }
            } else if (pending == FieldTrustPayloads.REMOVE) {
                notice = reply.trusted().contains(target) ? label("unchanged") : label("removed", FieldTrustPayloads.label(target));
            }
            pending = FieldTrustPayloads.LIST;
            rebuildWidgets();
        } else if (waitTicks > 0 && --waitTicks == 0) {
            notice = Component.translatable("create_bulwark.architect.not_connected");
            view = null;
            rebuildWidgets();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        UiTheme.frame(g, x - 10, y, w + 20, h);
        UiTheme.titlePlate(g, font, x, y + 5, w, title);
        UiTheme.panel(g, x, y + 25, w, h - 58);
        if (!editable()) {
            g.drawWordWrap(font, notice, x + 10, y + 48, w - 20, UiTheme.VALUE);
            return;
        }
        UiTheme.centered(g, font, label("owner", view.owner()), x, y + 30, w, UiTheme.HEADING);
        UiTheme.centered(g, font, notice, x, y + 68, w, UiTheme.VALUE);
        for (int i = 0; i < rows && page * rows + i < view.trusted().size(); i++) {
            int row = y + 83 + i * 22;
            UiTheme.well(g, x + 4, row, w - 98, 19);
            g.drawString(font, FieldTrustPayloads.label(view.trusted().get(page * rows + i)), x + 10, row + 5, UiTheme.VALUE, false);
        }
        if (view.trusted().isEmpty()) {
            UiTheme.centered(g, font, label("empty"), x, y + 88, w, UiTheme.LABEL);
        }
        if (pages() > 1) {
            UiTheme.centered(g, font, Component.literal((page + 1) + " / " + pages()), x + 22, y + h - 22, 56, UiTheme.VALUE);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(session.connected() ? parent : null);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
