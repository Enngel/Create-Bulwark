package com.en001.bulwark.content.display;

import com.en001.bulwark.content.module.BulwarkModule;
import com.en001.bulwark.core.BulwarkCoreHolder;
import com.en001.bulwark.core.CoreAssembly;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.NumericSingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Locale;

public final class FieldDisplaySources {
    private FieldDisplaySources() {
    }

    static CoreAssembly assembly(DisplayLinkContext ctx) {
        BlockEntity be = ctx.getSourceBlockEntity();
        if (be == null && ctx.level() != null && ctx.getSourcePos() != null) {
            be = com.en001.bulwark.registry.GeneratorRegistry.mainEntity(ctx.level(), ctx.getSourcePos());
        }
        if (be instanceof BulwarkCoreHolder h) {
            return h.bulwark$assembly().linked() ? h.bulwark$assembly() : null;
        }
        if (be instanceof BulwarkModule m && m.bulwark$connected(ctx.level().getGameTime())
                && ctx.level().getBlockEntity(m.bulwark$core()) instanceof BulwarkCoreHolder h) {
            return h.bulwark$assembly();
        }
        return null;
    }

    public static final class Integrity extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = assembly(ctx);
            if (a == null || !a.hasPool()) {
                return Component.literal("--");
            }
            return Component.literal(String.format(Locale.ROOT, "%.0f%%", a.integrityFraction() * 100.0));
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class State extends SingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = assembly(ctx);
            return a == null ? Component.literal("--") : Component.translatable(a.state().key());
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class Charge extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = assembly(ctx);
            return a == null ? Component.literal("--") : Component.literal(String.format(Locale.ROOT, "%.0f FC", a.fcStored()));
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class PulseFlow extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = assembly(ctx);
            return a == null ? Component.literal("--") : Component.literal(String.format(Locale.ROOT, "%+.0f FC/s", a.fcNetPerSecond()));
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class FeBalance extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = assembly(ctx);
            return a == null ? Component.literal("--")
                    : Component.literal(String.format(Locale.ROOT, "%+.0f FE/t", a.intakeAvg() - a.drawPerTick()));
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class Temperature extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            CoreAssembly a = assembly(ctx);
            return a == null ? Component.literal("--") : Component.literal(String.format(Locale.ROOT, "%.0f°C", a.temperature()));
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }
}
