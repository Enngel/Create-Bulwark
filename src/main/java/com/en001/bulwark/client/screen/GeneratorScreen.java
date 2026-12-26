package com.en001.bulwark.client.screen;

import com.en001.bulwark.client.ClientCoreCache;
import com.en001.bulwark.content.generator.BulwarkGeneratorBlockEntity;
import com.en001.bulwark.content.generator.GeneratorFuel;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.core.GeneratorClass;
import com.en001.bulwark.network.CoreStatusPayload;
import com.en001.bulwark.network.CoreStatusRequestPayload;
import com.en001.bulwark.network.FieldReport;
import com.en001.bulwark.util.WorldPos;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

public class GeneratorScreen extends Screen {
    private static final int W = 240, HELP_Y = 122, MARGIN = 9;
    private static final int C_INTEGRITY = 0xFF59D98E;
    private final BlockPos pos;
    private int ticks;

    public GeneratorScreen(BlockPos pos) {
        super(Component.translatable("create_bulwark.generator.title"));
        this.pos = pos.immutable();
    }

    @Override
    protected void init() {
        if (ClientCoreCache.get(pos) == null) {
            PacketDistributor.sendToServer(new CoreStatusRequestPayload(pos));
        }
    }

    @Override
    public void tick() {
        ticks++;
        if (minecraft == null || minecraft.player == null || minecraft.level == null
                || !(minecraft.level.getBlockEntity(pos) instanceof BulwarkGeneratorBlockEntity)
                || minecraft.player.distanceToSqr(WorldPos.of(minecraft.level, Vec3.atCenterOf(pos))) > 8 * 8) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("create_bulwark.generator." + key, args);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int w = Math.min(W, width - 16);
        int h = Math.min(28 + HELP_Y + font.wordWrapHeight(label("help"), w - 26) + MARGIN, height - 12);
        int x = (width - w) / 2, y = (height - h) / 2;
        UiTheme.frame(g, x, y, w, h);
        BulwarkGeneratorBlockEntity be = minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(pos) instanceof BulwarkGeneratorBlockEntity b ? b : null;
        GeneratorClass cls = be == null ? null : be.bulwark$generatorClass();
        Component title = cls == null ? this.title
                : label("title_class", Component.translatable("create_bulwark.generator_class." + cls.name().toLowerCase(Locale.ROOT)));
        UiTheme.titlePlate(g, font, x + 8, y + 6, w - 16, title);
        int cx = x + 8, cw = w - 16, cy = y + 28;
        CoreStatusPayload s = ClientCoreCache.get(pos);
        if (s == null) {
            UiTheme.centered(g, font, label("waiting"), cx, cy + 20, cw, UiTheme.LABEL);
        } else {
            CoreState state = CoreState.byId(s.state());
            UiTheme.centered(g, font, Component.translatable(state.key()), cx, cy, cw,
                    state == CoreState.ONLINE ? UiTheme.GOOD : state.projecting() ? UiTheme.WARN : UiTheme.LABEL);
            gauge(g, font, cx, cy + 14, cw, label("integrity"), String.format(Locale.ROOT, "%.0f / %.0f",
                    s.integrity(), s.maxIntegrity()), s.integrity(), s.maxIntegrity(), C_INTEGRITY);
            gauge(g, font, cx, cy + 44, cw, label("energy"), String.format(Locale.ROOT, "%,.0f / %,.0f FE",
                    s.feStored(), s.feCapacity()), s.feStored(), s.feCapacity(), UiTheme.FE);
            FieldReport report = s.report();
            float intake = report == null || report.energy() == null ? 0 : report.energy().intake();
            g.drawString(font, label("upkeep", String.format(Locale.ROOT, "%,.0f", s.upkeepFe())), cx + 5, cy + 76, UiTheme.VALUE, false);
            g.drawString(font, label("intake", String.format(Locale.ROOT, "%,.0f", intake)), cx + cw / 2 + 5, cy + 76,
                    s.energyFunded() < 0.999f && state.projecting() ? UiTheme.WARN : UiTheme.VALUE, false);
            if (!state.projecting() && state != CoreState.LOCKOUT) {
                UiTheme.centered(g, font, label("off"), cx, cy + 90, cw, UiTheme.LABEL);
            }
        }
        if (be != null) {
            ItemStack fuel = be.fuelSlot().getStackInSlot(0);
            Component line = fuel.isEmpty() ? label("fuel_empty")
                    : label("fuel", fuel.getHoverName(), fuel.getCount());
            g.drawString(font, line, cx + 5, cy + 104, UiTheme.VALUE, false);
            if (!fuel.isEmpty()) {
                g.renderItem(fuel, cx + cw - 21, cy + 100);
            }
            if (be.burnLeft() > 0 && GeneratorFuel.burnTicks(fuel) >= 0) {
                g.drawString(font, label("burning", String.format(Locale.ROOT, "%,d", (long) be.burnLeft() * com.en001.bulwark.BulwarkConfig.get(com.en001.bulwark.BulwarkConfig.FUEL_FE_PER_BURN_TICK))), cx + 5, cy + 116, UiTheme.LABEL, false);
            }
        }
        g.drawWordWrap(font, label("help"), cx + 5, cy + HELP_Y, cw - 10, UiTheme.LABEL);
    }

    static void gauge(GuiGraphics g, net.minecraft.client.gui.Font font, int x, int y, int w, Component name, String value, float amount, float capacity,
                      int color) {
        UiTheme.well(g, x, y, w, 26);
        g.drawString(font, name, x + 5, y + 5, UiTheme.HEADING, false);
        int valueRoom = Math.max(0, w - font.width(name) - 16);
        String text = font.plainSubstrByWidth(value, valueRoom);
        g.drawString(font, text, x + w - font.width(text) - 5, y + 5, UiTheme.VALUE, false);
        g.fill(x + 5, y + 17, x + w - 5, y + 22, UiTheme.TRACK);
        int filled = Math.round((w - 10) * fraction(amount, capacity));
        if (filled > 0) {
            g.fill(x + 5, y + 17, x + 5 + filled, y + 22, color);
        }
    }

    private static float fraction(float amount, float capacity) {
        return capacity > 0 ? Math.max(0, Math.min(1, amount / capacity)) : 0;
    }
}
