package com.en001.bulwark.core.io;

import com.en001.bulwark.core.CoreState;

import java.util.List;

public final class FieldIo {
    public static final int HIT_HOLD_TICKS = 10;
    public static final double SIZE_MIN = 0.5;
    public static final double SIZE_MAX = 3.0;

    public record Status(CoreState state, boolean hasPool, double integrityFraction, double temperature, double ambient,
                         double meltdown, double fcStored, double fcCapacity, boolean hostile, boolean recentHit) {
    }

    private FieldIo() {
    }

    public static int output(IoChannel channel, Status s) {
        if (s == null || channel.input()) {
            return 0;
        }
        return switch (channel) {
            case INTEGRITY -> s.hasPool() ? clamp15(s.integrityFraction() * 15.0) : (s.state().projecting() ? 15 : 0);
            case ONLINE -> s.state().projecting() ? 15 : 0;
            case STRAINED -> s.state() == CoreState.STRAINED || s.state() == CoreState.CRITICAL ? 15 : 0;
            case CRITICAL -> s.state() == CoreState.CRITICAL ? 15 : 0;
            case COLLAPSED -> s.state() == CoreState.LOCKOUT ? 15 : 0;
            case HIT -> s.recentHit() ? 15 : 0;
            case TEMPERATURE -> s.meltdown() > s.ambient()
                    ? clamp15((s.temperature() - s.ambient()) / (s.meltdown() - s.ambient()) * 15.0) : 0;
            case CHARGE -> s.fcCapacity() > 0 ? clamp15(s.fcStored() / s.fcCapacity() * 15.0) : 0;
            case HOSTILE -> s.hostile() ? 15 : 0;
            default -> 0;
        };
    }

    public static boolean sectorOutput(IoChannel channel) {
        return channel == IoChannel.SECTORS_OPEN || channel == IoChannel.WEAKEST_SECTOR || channel == IoChannel.THREAT_SIDE;
    }

    public static int sectorOutput(IoChannel channel, int openSides, double weakestFill, int threatSide) {
        return switch (channel) {
            case SECTORS_OPEN -> clamp15(Math.max(0, Math.min(6, openSides)) * 2.5);
            case WEAKEST_SECTOR -> clamp15(weakestFill * 15.0);
            case THREAT_SIDE -> threatSide >= 0 && threatSide < 6 ? threatSide + 1 : 0;
            default -> 0;
        };
    }

    public static int threatDistance(double distance, double range) {
        if (!(distance >= 0) || !(range > 0)) {
            return 0;
        }
        double v = Math.ceil(15.0 * (1.0 - Math.min(1.0, distance / range)) - 1.0e-9);
        return (int) Math.max(1, Math.min(15, v));
    }

    public static int gateMask(java.util.function.ToIntFunction<IoChannel> maxOf) {
        IoChannel[] side = {IoChannel.GATE_FORE, IoChannel.GATE_AFT, IoChannel.GATE_PORT, IoChannel.GATE_STARBOARD, IoChannel.GATE_TOP, IoChannel.LANDING};
        int m = 0;
        for (int i = 0; i < side.length; i++) {
            if (maxOf.applyAsInt(side[i]) > 0) {
                m |= 1 << i;
            }
        }
        return m;
    }

    public static double sizeFor(int signal) {
        if (signal <= 0) {
            return Double.NaN;
        }
        int s = Math.min(15, signal);
        double v = SIZE_MIN + (s - 1) * (SIZE_MAX - SIZE_MIN) / 14.0;
        return Math.round(v * 20.0) / 20.0;
    }

    public static <T> T preset(List<T> list, int signal) {
        if (signal <= 0 || list == null || list.isEmpty()) {
            return null;
        }
        return list.get(Math.min(signal, list.size()) - 1);
    }

    public static boolean standby(int standbyMax, int enableMax) {
        return standbyMax > 0 || enableMax == 0;
    }

    public static boolean low(boolean before, double share) {
        return share < (before ? 0.3 : 0.2);
    }

    public static int falling(double seconds) {
        return !(seconds >= 0) || Double.isInfinite(seconds) ? 0 : Math.max(1, clamp15(150.0 / Math.max(10.0, seconds)));
    }

    public static int atLeastOne(double share) {
        return share > 0 ? Math.max(1, clamp15(share * 15.0)) : 0;
    }

    public static int clamp15(double v) {
        if (!Double.isFinite(v)) {
            return 0;
        }
        return (int) Math.max(0, Math.min(15, Math.round(v)));
    }
}
