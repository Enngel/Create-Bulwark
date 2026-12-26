package com.en001.bulwark.content.anchor;

import com.en001.bulwark.core.GeneratorClass;

import java.util.Set;
import java.util.UUID;

public final class AnchorRules {
    public static final int RESTART_TICKS = 200;
    public static final double OPEN_CELL_BELOW = 0.5;
    public static final int LOW_SECONDS = 60;
    public static final int SETTLE_SECONDS = 5;
    public static final int MISSING_SECONDS = 3;
    public static final double PULSE_RATE = 20.0;

    private AnchorRules() {
    }

    public static double pulse(double room, boolean generatorHot) {
        return generatorHot ? 0.0 : Math.min(PULSE_RATE, room);
    }

    public static int seats(GeneratorClass parent, int configured) {
        if (parent == null || parent == GeneratorClass.ANCHOR) {
            return 0;
        }
        if (configured >= 0) {
            return configured;
        }
        return switch (parent) {
            case SMALL -> 1;
            case HULL, MEDIUM -> 2;
            case BIG -> 4;
            case LARGE -> 6;
            case GIGANTIC -> 8;
            case ANCHOR -> 0;
        };
    }

    public static boolean mayDraw(UUID parentOwner, UUID anchorOwner, Set<UUID> trustedByParent) {
        return parentOwner != null && anchorOwner != null
                && (parentOwner.equals(anchorOwner) || trustedByParent != null && trustedByParent.contains(anchorOwner));
    }

    public static double efficiency(double distance, double range, double lossAtRange) {
        if (!(distance >= 0) || !(range > 0) || distance > range) {
            return 0.0;
        }
        return 1.0 - Math.clamp(lossAtRange, 0.0, 0.95) * distance / range;
    }

    public static LinkState check(boolean bound, boolean sameDimension, boolean loaded, boolean present, boolean ticking,
                                  boolean allowed, double distance, double range, boolean projecting) {
        if (!bound) {
            return LinkState.NONE;
        }
        if (!sameDimension) {
            return LinkState.OTHER_DIMENSION;
        }
        if (!present) {
            return loaded ? LinkState.GONE : LinkState.ASLEEP;
        }
        if (!ticking) {
            return LinkState.ASLEEP;
        }
        if (!allowed) {
            return LinkState.NOT_ALLOWED;
        }
        if (!(distance <= range)) {
            return LinkState.TOO_FAR;
        }
        return projecting ? LinkState.SUPPLIED : LinkState.GENERATOR_DOWN;
    }

    public static int settleSeconds(LinkState before, LinkState now) {
        if (before == LinkState.NO_SURPLUS && now == LinkState.SUPPLIED) {
            return SETTLE_SECONDS;
        }
        if (before != LinkState.SUPPLIED) {
            return 0;
        }
        return switch (now) {
            case NO_SURPLUS -> SETTLE_SECONDS;
            case GONE, ASLEEP, NO_SEAT -> MISSING_SECONDS;
            default -> 0;
        };
    }

    public record Transfer(int delivered, double drawn) {
        static final Transfer NONE = new Transfer(0, 0);
    }

    public static Transfer transfer(int accepts, double surplus, double efficiency) {
        if (accepts <= 0 || !(surplus > 0) || !(efficiency > 0) || efficiency > 1) {
            return Transfer.NONE;
        }
        int delivered = (int) Math.floor(Math.min(accepts, surplus * efficiency));
        return delivered <= 0 ? Transfer.NONE : new Transfer(delivered, Math.min(surplus, delivered / efficiency));
    }

    public static boolean mayRun(boolean running, double store, double upkeep) {
        double need = Math.max(1.0, upkeep);
        return store >= (running ? need : need * RESTART_TICKS);
    }

    public static boolean opensCell(boolean supplied, double openCell, double store, double capacity) {
        return !supplied && !(openCell > 0) && store < capacity * OPEN_CELL_BELOW;
    }

    public static double cellFe(double cell, double intoPulse, double price) {
        return Math.max(0, cell - Math.max(0, intoPulse)) * Math.max(0, price);
    }

    public static double endurance(double store, double openCell, double upkeep) {
        return (Math.max(0, store) + Math.max(0, openCell)) / Math.max(1.0, upkeep) / 20.0;
    }

    public static boolean fitsVehicle(double sizeX, double sizeY, double sizeZ) {
        double most = GeneratorClass.ANCHOR.maxRadius() * 2.0;
        return sizeX <= most && sizeY <= most && sizeZ <= most;
    }
}
