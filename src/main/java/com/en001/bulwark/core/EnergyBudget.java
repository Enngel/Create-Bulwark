package com.en001.bulwark.core;

import java.util.Locale;

public final class EnergyBudget {
    private EnergyBudget() {
    }

    public enum Brownout {
        WEAKEN,
        SHRINK,
        SECTORS,
        HOLD;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Brownout parse(String s, Brownout fallback) {
            if (s != null) {
                for (Brownout b : values()) {
                    if (b.id().equalsIgnoreCase(s.trim())) {
                        return b;
                    }
                }
            }
            return fallback;
        }
    }

    public enum PulsePriority {
        BALANCED,
        REGENERATION,
        DEFENSE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static PulsePriority parse(String s, PulsePriority fallback) {
            if (s != null) {
                for (PulsePriority p : values()) {
                    if (p.id().equalsIgnoreCase(s.trim())) {
                        return p;
                    }
                }
            }
            return fallback;
        }
    }

    public enum PulseUse {
        REGEN, ACTION
    }

    public static double pulseFloor(PulsePriority priority, PulseUse use, double capacity, double reserveShare) {
        if (priority == null || !(capacity > 0) || !(reserveShare > 0)) {
            return 0.0;
        }
        double floor = capacity * Math.min(1.0, reserveShare);
        return switch (priority) {
            case REGENERATION -> use == PulseUse.ACTION ? floor : 0.0;
            case DEFENSE -> use == PulseUse.REGEN ? floor : 0.0;
            default -> 0.0;
        };
    }

    public static double budget(double intake, double fill, double target, double gain) {
        if (!(intake > 0) || !Double.isFinite(intake)) {
            return 0.0;
        }
        double f = Double.isFinite(fill) ? Math.max(0.0, Math.min(1.5, fill)) : 0.0;
        double t = Double.isFinite(target) ? Math.max(0.0, Math.min(1.0, target)) : 0.5;
        double g = Double.isFinite(gain) ? Math.max(0.0, gain) : 1.0;
        return intake * Math.max(0.0, 1.0 + g * (f - t));
    }

    public static double powerFor(double budget, double holdAtOne, double burn, double exponent, double min, double max) {
        double lo = Math.max(0.05, Math.min(min, max));
        double hi = Math.max(lo, max);
        if (!(holdAtOne > 0) || !Double.isFinite(holdAtOne)) {
            return hi;
        }
        double room = (Double.isFinite(budget) ? budget : 0.0) - Math.max(0.0, Double.isFinite(burn) ? burn : 0.0);
        if (room <= 0) {
            return lo;
        }
        double e = Double.isFinite(exponent) && exponent > 0 ? exponent : 2.0;
        double p = Math.pow(room / holdAtOne, 1.0 / e);
        p = Math.floor(p * 20.0 + 1.0e-9) / 20.0;
        return Math.max(lo, Math.min(hi, p));
    }

    public static double reserveSeconds(double stored, double draw, double intake) {
        double deficit = (Double.isFinite(draw) ? draw : 0.0) - (Double.isFinite(intake) ? Math.max(0.0, intake) : 0.0);
        if (deficit <= 1.0e-6) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.max(0.0, Double.isFinite(stored) ? stored : 0.0) / deficit / 20.0;
    }

    public static final int[] DROP_ORDER = {SectorModel.VENTRAL, SectorModel.AFT, SectorModel.DORSAL, SectorModel.PORT,
            SectorModel.STARBOARD};

    public static int nextSideToDrop(int droppedMask, int gateMask) {
        for (int s : DROP_ORDER) {
            int bit = 1 << s;
            if ((droppedMask & bit) == 0 && (gateMask & bit) == 0) {
                return s;
            }
        }
        return -1;
    }

    public static int lastDroppedSide(int droppedMask) {
        for (int i = DROP_ORDER.length - 1; i >= 0; i--) {
            if ((droppedMask & (1 << DROP_ORDER[i])) != 0) {
                return DROP_ORDER[i];
            }
        }
        return -1;
    }

    public static double heldShare(int droppedMask) {
        return Math.max(1.0 / SectorModel.COUNT, (SectorModel.COUNT - Integer.bitCount(droppedMask & 0x3F)) / (double) SectorModel.COUNT);
    }

    public static final double SHRINK_STEP = 0.125, SHRINK_MIN = 0.5;

    public static double shrinkDraw(double sizeFactor, double hold, double burn, double areaExponent) {
        double a = sizeFactor * sizeFactor;
        return Math.max(0.0, hold) * Math.pow(a, Math.max(0.0, areaExponent)) + Math.max(0.0, burn) * a;
    }

    public static String describe(double hold, double burn, double intake, double seconds) {
        String sec = Double.isInfinite(seconds) ? "covered" : String.format(Locale.ROOT, "%.0f s", seconds);
        return String.format(Locale.ROOT, "draw %.0f FE/t (hold %.0f + burn %.0f), intake %.0f FE/t, reserve %s",
                hold + burn, hold, burn, intake, sec);
    }
}
