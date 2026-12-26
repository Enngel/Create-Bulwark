package com.en001.bulwark.content.reactor;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.NumericSingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.tterrag.registrate.util.entry.RegistryEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

import static com.en001.bulwark.registry.BulwarkRegistry.REGISTRATE;

public final class ReactorDisplaySources {
    public static final List<RegistryEntry<DisplaySource, ? extends DisplaySource>> ALL = List.of(
            REGISTRATE.displaySource("reactor_state", State::new).register(),
            REGISTRATE.displaySource("reactor_temperature", Temperature::new).register(),
            REGISTRATE.displaySource("reactor_output", Output::new).register(),
            REGISTRATE.displaySource("reactor_fuel", Fuel::new).register());

    private ReactorDisplaySources() {
    }

    public static void init() {
    }

    private static ReactorConsoleBlockEntity reactor(DisplayLinkContext ctx) {
        ReactorConsoleBlockEntity be = ctx.level() == null || ctx.getSourcePos() == null ? null
                : ReactorLookup.of(ctx.level(), ctx.getSourcePos());
        return be != null && be.formed() ? be : null;
    }

    public static final class State extends SingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            ReactorConsoleBlockEntity r = reactor(ctx);
            return r == null ? Component.literal("--") : Component.translatable(r.core().state().key());
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class Temperature extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            ReactorConsoleBlockEntity r = reactor(ctx);
            return Component.literal(r == null ? "--" : Math.round(r.core().temperature()) + " C");
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class Output extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            ReactorConsoleBlockEntity r = reactor(ctx);
            return Component.literal(r == null ? "--" : ReactorText.fe(r.sentAverage()) + " FE/t");
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }

    public static final class Fuel extends NumericSingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext ctx, DisplayTargetStats stats) {
            ReactorConsoleBlockEntity r = reactor(ctx);
            return Component.literal(r == null ? "--" : Integer.toString(r.fuelWaiting()));
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext ctx) {
            return true;
        }
    }
}
