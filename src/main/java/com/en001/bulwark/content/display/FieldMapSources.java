package com.en001.bulwark.content.display;

import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.en001.bulwark.core.PassageRules;
import com.en001.bulwark.core.PassageRules.Category;
import com.en001.bulwark.core.PassageRules.Gate;
import com.en001.bulwark.core.PassageStore;
import com.en001.bulwark.core.SectorModel;
import com.en001.bulwark.core.io.DisplayLayout;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

public final class FieldMapSources {
    private FieldMapSources() {
    }

    static BlockEntity core(DisplayLinkContext ctx) {
        BlockEntity be = ctx.getSourceBlockEntity();
        if (be == null && ctx.level() != null && ctx.getSourcePos() != null) {
            be = com.en001.bulwark.registry.GeneratorRegistry.mainEntity(ctx.level(), ctx.getSourcePos());
        }
        if (be instanceof BulwarkCoreHolder) {
            return be;
        }
        if (be instanceof BulwarkModule m && m.bulwark$connected(ctx.level().getGameTime())) {
            BlockEntity c = ctx.level().getBlockEntity(m.bulwark$core());
            return c instanceof BulwarkCoreHolder ? c : null;
        }
        return null;
    }

    static List<MutableComponent> layout(List<MutableComponent> items, DisplayTargetStats stats, String sep) {
        List<MutableComponent> out = new ArrayList<>();
        for (int[] row : DisplayLayout.rows(items.size(), stats == null ? 1 : stats.maxRows())) {
            MutableComponent line = Component.empty();
            for (int i = 0; i < row.length; i++) {
                if (i > 0) {
                    line.append(sep);
                }
                line.append(items.get(row[i]));
            }
            out.add(line);
        }
        return out;
    }

    public static final class SectorMap extends DisplaySource {
        @Override
        public List<MutableComponent> provideText(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = FieldDisplaySources.assembly(ctx);
            if (a == null) {
                return List.of(Component.literal("--"));
            }
            if (!a.sectorMode() && a.gateMask() == 0) {
                return List.of(Component.translatable("create_bulwark.display.sectors_off"));
            }
            SectorModel s = a.sectors();
            List<MutableComponent> items = new ArrayList<>();
            for (int i = 0; i < SectorModel.COUNT; i++) {
                boolean open = (a.gateMask() & (1 << i)) != 0 || (a.sectorMode() && s.down(i));
                MutableComponent item = Component.translatable("create_bulwark.sector.short." + SectorModel.IDS[i]).append(" ")
                        .append(open ? Component.translatable("create_bulwark.sector.open")
                                : Component.literal(DisplayLayout.percent(a.sectorMode() ? s.fill(i) : 1.0) + "%"));
                if (a.focusSector() == i) {
                    item.append(" (!)");
                }
                items.add(item);
            }
            return layout(items, stats, " | ");
        }
    }

    public static final class PassageSummary extends DisplaySource {
        @Override
        public List<MutableComponent> provideText(DisplayLinkContext ctx, DisplayTargetStats stats) {
            BlockEntity core = core(ctx);
            CoreAssembly a = FieldDisplaySources.assembly(ctx);
            if (core == null || a == null) {
                return List.of(Component.literal("--"));
            }
            PassageRules r = PassageStore.get(core);
            if (r == null) {
                return List.of(Component.translatable("create_bulwark.passage.is_base"));
            }
            List<MutableComponent> items = new ArrayList<>();
            for (Gate g : new Gate[]{Gate.BLOCK, Gate.IN_ONLY, Gate.OUT_ONLY}) {
                MutableComponent names = null;
                for (Category c : Category.values()) {
                    if (r.gate(c) == g) {
                        MutableComponent n = Component.translatable("create_bulwark.passage.cat." + c.id());
                        names = names == null ? n : names.append(", ").append(n);
                    }
                }
                if (names != null) {
                    items.add(Component.translatable("create_bulwark.display.passage." + g.id(), names));
                }
            }
            if (items.isEmpty()) {
                items.add(Component.translatable("create_bulwark.display.passage.all_pass"));
            }
            if (r.walkSpeed() > 0) {
                items.add(Component.translatable("create_bulwark.display.passage.walk", DisplayLayout.speed(r.walkSpeed())));
            }
            return layout(items, stats, " · ");
        }
    }
}
