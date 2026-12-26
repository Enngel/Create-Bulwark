package com.en001.bulwark.core.io;

import com.en001.bulwark.field.ImpactHooks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class FieldSignals {
    public enum Kind {
        HIT,
        BREAK,
        COLLAPSE,
        RESCUED,
        PROTOCOL
    }

    public record Signal(Kind kind, String cause, double amount, Vec3 at, int count) {
        public Signal(Kind kind, String cause, double amount, Vec3 at) {
            this(kind, cause, amount, at, 1);
        }
    }

    @FunctionalInterface
    public interface Listener {
        void on(ServerLevel level, BlockPos core, Signal signal);
    }

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    private FieldSignals() {
    }

    public static void listen(Listener listener) {
        LISTENERS.add(listener);
    }

    public static void post(ServerLevel level, BlockPos core, Kind kind, String cause, double amount) {
        post(level, core, new Signal(kind, cause == null ? "" : cause, amount, null));
    }

    public static void post(ServerLevel level, BlockPos core, Signal signal) {
        for (Listener l : LISTENERS) {
            try {
                l.on(level, core, signal);
            } catch (Throwable t) {
                ImpactHooks.warnOnce(t);
            }
        }
    }
}
