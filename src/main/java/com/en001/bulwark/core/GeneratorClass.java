package com.en001.bulwark.core;

import java.util.Locale;

public enum GeneratorClass {
    HULL(0.0, 8.0, 2.0, 20.0, 3_000, 4.0, 3, 2, 0.75, 16, 2_000, true),
    SMALL(1.0, 64.0, 8.0, 3.0, 4_000, 4.0, 3, 2, 0.80, 8, 500, false),
    MEDIUM(8.0, 96.0, 16.0, 5.0, 8_000, 3.0, 5, 3, 0.70, 16, 5_000, false),
    BIG(16.0, 128.0, 32.0, 8.0, 16_000, 2.5, 8, 4, 0.62, 24, 20_000, false),
    LARGE(32.0, 192.0, 48.0, 12.0, 32_000, 2.0, 12, 5, 0.55, 40, 50_000, false),
    GIGANTIC(48.0, 256.0, 64.0, 20.0, 64_000, 1.5, 20, 6, 0.50, 64, 100_000, false),
    ANCHOR(2.0, 12.0, 5.0, 1.0, 1_500, 3.0, 5, 3, 1.00, 0, 500, false);

    public static final double MIN_STRENGTH = 0.5;
    public static final double INTEGRITY_PER_MATRIX = 1_000.0;
    public static final double UPKEEP_FE_AT_REFERENCE = 6.0;
    public static final double UPKEEP_REFERENCE_AREA = 100.0;
    public static final double UPKEEP_AREA_EXPONENT = 1.5;
    public static final double MIN_UPKEEP_FE = 1.0;
    public static final double RECOVERY_SECONDS = 30.0;
    public static final double STRENGTH_COST_EXPONENT = 1.5;
    public static final double HULL_AREA_PER_UNIT = 400.0;

    private final double minRadius;
    private final double maxRadius;
    private final double defaultRadius;
    private final double maxStrength;
    private final double baseIntegrity;
    private final double regenPctPerSecond;
    private final int lockoutTicks;
    private final int coldStartTicks;
    private final double efficiency;
    private final int slots;
    private final int bodyFeInput;
    private final boolean vehicle;

    GeneratorClass(double minRadius, double maxRadius, double defaultRadius, double maxStrength, double baseIntegrity,
                   double regenPctPerSecond, int lockoutSeconds, int coldSeconds, double efficiency, int slots, int bodyFeInput,
                   boolean vehicle) {
        this.minRadius = minRadius;
        this.maxRadius = maxRadius;
        this.defaultRadius = defaultRadius;
        this.maxStrength = maxStrength;
        this.baseIntegrity = baseIntegrity;
        this.regenPctPerSecond = regenPctPerSecond;
        this.lockoutTicks = lockoutSeconds * 20;
        this.coldStartTicks = coldSeconds * 20;
        this.efficiency = efficiency;
        this.slots = slots;
        this.bodyFeInput = bodyFeInput;
        this.vehicle = vehicle;
    }

    public double minRadius() {
        return minRadius;
    }

    public double maxRadius() {
        return maxRadius;
    }

    public double defaultRadius() {
        return defaultRadius;
    }

    public double clampRadius(double r) {
        if (!Double.isFinite(r)) {
            return defaultRadius;
        }
        return Math.max(Math.max(minRadius, 1.0), Math.min(maxRadius, r));
    }

    public double maxStrength() {
        return maxStrength;
    }

    public double clampStrength(double s) {
        if (!Double.isFinite(s)) {
            return 1.0;
        }
        return Math.max(MIN_STRENGTH, Math.min(maxStrength, s));
    }

    public double baseIntegrity() {
        return baseIntegrity;
    }

    public double regenPctPerSecond() {
        return regenPctPerSecond;
    }

    public int lockoutTicks() {
        return lockoutTicks;
    }

    public int coldStartTicks() {
        return coldStartTicks;
    }

    public double efficiency() {
        return efficiency;
    }

    public int slots() {
        return slots;
    }

    public boolean joinsBus() {
        return slots > 0;
    }

    public double storeFactor() {
        return this == ANCHOR ? 10.0 : 1.0;
    }

    public int bodyFeInput() {
        return bodyFeInput;
    }

    public boolean vehicle() {
        return vehicle;
    }

    public double costAt(double strength, int matrices) {
        double s = clampStrength(strength);
        return efficiency * Math.pow(s, STRENGTH_COST_EXPONENT) * (1.0 + Math.max(0, matrices) / 16.0);
    }

    public static double upkeepFe(double area, double factor) {
        if (!(area > 0) || !(factor > 0) || !Double.isFinite(area) || !Double.isFinite(factor)) {
            return 0.0;
        }
        double fe = UPKEEP_FE_AT_REFERENCE * Math.pow(area / UPKEEP_REFERENCE_AREA, UPKEEP_AREA_EXPONENT) * factor;
        return Math.max(MIN_UPKEEP_FE, fe);
    }

    public static double recoveryFePerPoint(double upkeepFe, double maxIntegrity) {
        if (!(upkeepFe > 0) || !(maxIntegrity > 0) || !Double.isFinite(upkeepFe) || !Double.isFinite(maxIntegrity)) {
            return 0.0;
        }
        return RECOVERY_SECONDS * 20.0 * upkeepFe / maxIntegrity;
    }

    public double peakDraw(double upkeepFe) {
        if (!(upkeepFe > 0) || !Double.isFinite(upkeepFe)) {
            return 0.0;
        }
        return upkeepFe * (1.0 + RECOVERY_SECONDS * regenPctPerSecond / 100.0);
    }

    public double strengthCap(double hardwareUnits, double surface) {
        if (!vehicle) {
            return maxStrength;
        }
        double s = surface > 1.0 ? surface : 1.0;
        return Math.max(1.0, Math.min(maxStrength, 1.0 + Math.max(0.0, hardwareUnits) * HULL_AREA_PER_UNIT / s));
    }

    public static int hardwareFor(double s, double surface) {
        if (!(s > 1.0) || !(surface > 0)) {
            return 0;
        }
        return (int) Math.ceil(surface * (s - 1.0) / HULL_AREA_PER_UNIT - 1e-9);
    }

    public double integrityAt(double strength, double matrices) {
        return (baseIntegrity + Math.max(0.0, matrices) * INTEGRITY_PER_MATRIX) * clampStrength(strength);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String blockId() {
        return this == ANCHOR ? "field_anchor" : id() + "_shield_generator";
    }

    public record Footprint(int half, int height, int below) {
        public boolean single() {
            return half == 0 && height == 1;
        }

        public int minY() {
            return -below;
        }

        public int maxY() {
            return height - 1 - below;
        }

        public boolean contains(int dx, int dy, int dz) {
            return Math.abs(dx) <= half && Math.abs(dz) <= half && dy >= minY() && dy <= maxY();
        }

        public java.util.List<net.minecraft.core.BlockPos> parts() {
            java.util.List<net.minecraft.core.BlockPos> out = new java.util.ArrayList<>();
            for (int dy = minY(); dy <= maxY(); dy++) {
                for (int dx = -half; dx <= half; dx++) {
                    for (int dz = -half; dz <= half; dz++) {
                        if (dx != 0 || dy != 0 || dz != 0) {
                            out.add(new net.minecraft.core.BlockPos(dx, dy, dz));
                        }
                    }
                }
            }
            return out;
        }

        public static net.minecraft.core.Direction stepToMain(int dx, int dy, int dz) {
            if (dy != 0) {
                return dy > 0 ? net.minecraft.core.Direction.DOWN : net.minecraft.core.Direction.UP;
            }
            if (dx != 0 && Math.abs(dx) >= Math.abs(dz)) {
                return dx > 0 ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.EAST;
            }
            if (dz != 0) {
                return dz > 0 ? net.minecraft.core.Direction.NORTH : net.minecraft.core.Direction.SOUTH;
            }
            return null;
        }
    }

    public Footprint footprint() {
        return switch (this) {
            case HULL, SMALL, ANCHOR -> new Footprint(0, 1, 0);
            case MEDIUM -> new Footprint(0, 2, 0);
            case BIG -> new Footprint(1, 2, 0);
            case LARGE -> new Footprint(1, 3, 1);
            case GIGANTIC -> new Footprint(2, 3, 1);
        };
    }

    public static GeneratorClass byOrdinal(int i) {
        GeneratorClass[] v = values();
        return i >= 0 && i < v.length ? v[i] : null;
    }

    public interface Source {
        GeneratorClass bulwark$generatorClass();
    }
}
