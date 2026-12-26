package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.AnchorText;
import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.client.ClientLang;
import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.content.anchor.FieldAnchorItem;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.network.AnchorRadiusPayload;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.CoreStatusRequestPayload;
import com.en001.bulwark.registry.BulwarkRegistry;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;


public class AnchorScreen extends Screen {
    private static final int W = 240, C_INTEGRITY = 0xFF59D98E, C_FE = UiTheme.FE;
    private static final int SIZE_Y = 132, HELP_Y = 158;
    private final BlockPos pos;
    private Button smaller, larger;
    private int x, y, w, h;

    public AnchorScreen(BlockPos pos) {
        super(Component.translatable("block.create_bulwark.field_anchor"));
        this.pos = pos.immutable();
    }

    @Override
    protected void init() {
        if (ClientCoreCache.get(pos) == null) {
            PacketDistributor.sendToServer(new CoreStatusRequestPayload(pos));
        }
        w = Math.min(W, width - 16);
        h = Math.min(HELP_Y + font.wordWrapHeight(help(), w - 26) + 9, height - 8);
        x = (width - w) / 2;
        y = (height - h) / 2;
        smaller = addRenderableWidget(UiTheme.button(Component.literal("-"), b -> resize(-1)).bounds(x + w - 108, y + SIZE_Y, 22, 18).build());
        larger = addRenderableWidget(UiTheme.button(Component.literal("+"), b -> resize(1)).bounds(x + w - 30, y + SIZE_Y, 22, 18).build());
    }

    private static Component help() {
        return Component.translatable("create_bulwark.anchor.help");
    }

    private FieldAnchorBlockEntity anchor() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof FieldAnchorBlockEntity be ? be : null;
    }

    private void resize(int step) {
        CoreStatusPayload p = ClientCoreCache.get(pos);
        if (p != null && p.maxBaseSize() > 0) {
            PacketDistributor.sendToServer(new AnchorRadiusPayload(pos, p.baseSize() + step * (hasShiftDown() ? 0.5f : 1f)));
        }
    }

    @Override
    public void tick() {
        if (minecraft == null || minecraft.player == null || anchor() == null
                || minecraft.player.distanceToSqr(WorldPos.of(minecraft.level, Vec3.atCenterOf(pos))) > 8 * 8) {
            onClose();
            return;
        }
        CoreStatusPayload p = ClientCoreCache.get(pos);
        float size = p == null ? 0 : p.baseSize();
        boolean can = p != null && p.maxBaseSize() > 0;
        smaller.active = can && size > GeneratorClass.ANCHOR.minRadius();
        larger.active = can && size < p.maxBaseSize();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.renderBackground(g, mouseX, mouseY, partial);
        UiTheme.frame(g, x, y, w, h);
        UiTheme.titlePlate(g, font, x + 8, y + 6, w - 16, title);
        int cx = x + 8, cw = w - 16;
        FieldAnchorBlockEntity be = anchor();
        CoreStatusPayload p = ClientCoreCache.get(pos);
        if (be == null || p == null) {
            UiTheme.centered(g, font, Component.translatable("create_bulwark.generator.waiting"), cx, y + 50, cw, UiTheme.LABEL);
            return;
        }
        CoreState state = CoreState.byId(p.state());
        Component off = AnchorText.off(be, p), alone = AnchorText.endurance(be, p);
        UiTheme.centered(g, font, off != null && state == CoreState.OFFLINE ? off : Component.translatable(state.key()), cx, y + 28, cw,
                state == CoreState.ONLINE ? UiTheme.GOOD : state.projecting() ? UiTheme.WARN : UiTheme.LABEL);
        GeneratorScreen.gauge(g, font, cx, y + 40, cw, Component.translatable("create_bulwark.generator.integrity"),
                String.format(ClientLang.locale(), "%,.0f / %,.0f", p.integrity(), p.maxIntegrity()), p.integrity(), p.maxIntegrity(), C_INTEGRITY);
        GeneratorScreen.gauge(g, font, cx, y + 69, cw, Component.translatable("create_bulwark.generator.energy"),
                String.format(ClientLang.locale(), "%,.0f / %,.0f FE", p.feStored(), p.feCapacity()), p.feStored(), p.feCapacity(), C_FE);
        text(g, AnchorText.supply(be), cx + 5, y + 99, cw - 10);
        text(g, AnchorText.cells(be), cx + 5, y + 110, cw - 30);
        g.renderItem(BulwarkRegistry.EMERGENCY_CELL.asStack(), cx + cw - 20, y + 105);
        if (alone != null) {
            text(g, alone, cx + 5, y + 121, cw - 30);
        }
        g.drawString(font, Component.translatable("create_bulwark.anchor.size"), cx + 5, y + SIZE_Y + 5, UiTheme.HEADING, false);
        boolean fixed = p.maxBaseSize() <= 0;
        UiTheme.centered(g, font, fixed ? Component.translatable("create_bulwark.anchor.size_vehicle")
                : Component.translatable("create_bulwark.anchor.size_blocks", FieldAnchorItem.number(p.baseSize())), x + w - 85, y + SIZE_Y + 5, 54, UiTheme.VALUE);
        g.drawWordWrap(font, help(), cx + 5, y + HELP_Y, cw - 10, UiTheme.LABEL);
    }

    private void text(GuiGraphics g, Component c, int tx, int ty, int room) {
        Integer colour = c.getStyle().getColor() == null ? null : c.getStyle().getColor().getValue();
        String s = c.getString();
        g.drawString(font, font.width(s) <= room ? s : font.plainSubstrByWidth(s, room - font.width("...")) + "...", tx, ty,
                colour == null ? UiTheme.VALUE : 0xFF000000 | colour, false);
    }
}
