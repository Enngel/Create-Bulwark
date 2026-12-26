package com.en001.bulwark.shape;

public final class ShieldOffset {
    public static final int MAX = 10;
    public static final int[] ZERO = {0, 0, 0};

    private ShieldOffset() {
    }

    public static int clamp(double v) {
        if (!Double.isFinite(v)) {
            return 0;
        }
        return (int) Math.max(-MAX, Math.min(MAX, Math.round(v)));
    }

    public static String lockReason(boolean onShip, ShapeKind kind) {
        if (onShip) {
            return "vehicle";
        }
        if (kind == ShapeKind.HULL) {
            return "hull";
        }
        return null;
    }

    public static int[] effective(int[] saved, boolean onShip, ShapeKind kind) {
        if (saved == null || lockReason(onShip, kind) != null) {
            return ZERO;
        }
        return new int[]{clamp(saved[0]), clamp(saved[1]), clamp(saved[2])};
    }
}
