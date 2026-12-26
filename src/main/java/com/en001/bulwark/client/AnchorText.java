package com.en001.bulwark.client;

import com.en001.bulwark.BulwarkConfig;
import com.en001.bulwark.content.anchor.AnchorConfig;
import com.en001.bulwark.content.anchor.AnchorRules;
import com.en001.bulwark.content.anchor.FieldAnchorBlockEntity;
import com.en001.bulwark.content.anchor.LinkState;
import com.en001.bulwark.core.CoreState;
import com.en001.bulwark.network.CoreStatusPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

public final class AnchorText {
    private AnchorText() {
    }

    public static MutableComponent supply(FieldAnchorBlockEntity be) {
        FieldAnchorBlockEntity.Shown s = be.shown();
        if (s.line() == LinkState.SUPPLIED) {
            return Component.translatable("create_bulwark.anchor.supplied", s.distance(), FieldAnchorBlockEntity.lossPercent(s.distance()),
                    String.format(ClientLang.locale(), "%,d", s.fePerTick())).withStyle(ChatFormatting.AQUA);
        }
        if (s.line() == LinkState.NONE) {
            return Component.translatable(s.line().key()).withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable("create_bulwark.anchor.cut", Component.translatable(s.line().key())).withStyle(ChatFormatting.GOLD);
    }

    public static MutableComponent off(FieldAnchorBlockEntity be, CoreStatusPayload p) {
        FieldAnchorBlockEntity.Shown s = be.shown();
        if (s.tooLarge()) {
            return Component.translatable("create_bulwark.anchor.too_large", (int) (com.en001.bulwark.core.GeneratorClass.ANCHOR.maxRadius() * 2))
                    .withStyle(ChatFormatting.RED);
        }
        if (s.dry()) {
            return Component.translatable("create_bulwark.anchor.dry").withStyle(ChatFormatting.RED);
        }
        return p != null && CoreState.byId(p.state()) == CoreState.OFFLINE
                ? Component.translatable("create_bulwark.anchor.redstone_off").withStyle(ChatFormatting.GRAY) : null;
    }

    public static MutableComponent cells(FieldAnchorBlockEntity be) {
        FieldAnchorBlockEntity.Shown s = be.shown();
        MutableComponent c = Component.translatable("create_bulwark.anchor.cells", s.cells());
        if (s.openCellFe() > 0) {
            c.append(Component.translatable("create_bulwark.anchor.cell_open", String.format(ClientLang.locale(), "%,d", s.openCellFe())));
        }
        if (s.spent() > 0) {
            c.append(Component.translatable("create_bulwark.anchor.cells_spent", s.spent()));
        }
        return c.withStyle(ChatFormatting.GRAY);
    }

    public static MutableComponent endurance(FieldAnchorBlockEntity be, CoreStatusPayload p) {
        if (p == null || p.upkeepFe() <= 0) {
            return null;
        }
        FieldAnchorBlockEntity.Shown s = be.shown();
        double cells = s.cells() * BulwarkConfig.get(BulwarkConfig.EMERGENCY_CELL_FC) * BulwarkConfig.get(BulwarkConfig.EMERGENCY_FE_PER_PULSE);
        double seconds = AnchorRules.endurance(p.feStored(), s.openCellFe() + cells, p.upkeepFe());
        return Component.translatable("create_bulwark.anchor.alone", FieldAnchorBlockEntity.clock((int) Math.min(359_999, seconds)))
                .withStyle(seconds < AnchorRules.LOW_SECONDS ? ChatFormatting.RED : ChatFormatting.GRAY);
    }

    public static List<MutableComponent> lines(FieldAnchorBlockEntity be) {
        CoreStatusPayload p = ClientCoreCache.get(be.getBlockPos());
        List<MutableComponent> out = new ArrayList<>();
        out.add(supply(be));
        FieldAnchorBlockEntity.Shown s = be.shown();
        if (s.cells() > 0 || s.openCellFe() > 0 || s.spent() > 0) {
            out.add(cells(be));
        }
        MutableComponent off = off(be, p), alone = endurance(be, p);
        if (off != null) {
            out.add(off);
        }
        if (alone != null) {
            out.add(alone);
        }
        return out;
    }
}
