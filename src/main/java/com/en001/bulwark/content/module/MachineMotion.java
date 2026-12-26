package com.en001.bulwark.content.module;

public final class MachineMotion {
    public static final float RING_SPEED_PER_LEVEL = 3.5f;
    public static final float RING_SPIN_TICKS = 40f;
    public static final float DISH_SLEW = 6f;
    static final float[] SHUTTER_OPEN = {18f, 28f, 38f, 48f, 56f};
    public static final float SHUTTER_CLOSED = 4f;
    public static final float[] SHUTTER_ROWS = {3.5f, 5.65f, 7.8f, 9.95f};
    public static final float SHUTTER_HINGE = 1.6f;
    static final float[] COIL_GLOW = {0f, 0.45f, 0.65f, 0.85f, 1f};
    public static final float NEEDLE_TRAVEL = 9f;

    private MachineMotion() {
    }

    public static float spin(float speed, float target, float dt) {
        float next = speed + (target - speed) * (1f - (float) Math.exp(-dt / RING_SPIN_TICKS));
        return target == 0 && Math.abs(next) < 0.05f ? 0f : next;
    }

    public static float shutterAngle(boolean fieldUp, int band) {
        if (!fieldUp) {
            return SHUTTER_CLOSED;
        }
        return SHUTTER_OPEN[Math.max(0, Math.min(SHUTTER_OPEN.length - 1, band))];
    }

    public static float coilGlow(boolean fieldUp, int band) {
        return fieldUp ? COIL_GLOW[Math.max(0, Math.min(COIL_GLOW.length - 1, band))] : 0f;
    }

    public static float needleFraction(int detentA, int detentB) {
        int a = Math.max(0, detentA), b = Math.max(0, detentB);
        return (a * DIAL_DETENTS + b) / (float) (DIAL_DETENTS * DIAL_DETENTS - 1);
    }

    public static float slew(float angle, float target, float step) {
        float diff = wrap(target - angle);
        return wrap(angle + Math.max(-step, Math.min(step, diff)));
    }

    public static final int DIAL_DETENTS = 16;
    public static final float DIAL_SLEW = 9f;

    public static int dialDetent(String itemId) {
        if (itemId == null || itemId.isEmpty()) {
            return -1;
        }
        return Math.floorMod(itemId.hashCode() * 0x9E3779B1, DIAL_DETENTS);
    }

    public static float dialAngle(int detent) {
        return detent < 0 ? 0f : detent * (360f / DIAL_DETENTS);
    }

    public static float wrap(float deg) {
        float d = deg % 360f;
        if (d > 180f) {
            d -= 360f;
        } else if (d <= -180f) {
            d += 360f;
        }
        return d;
    }

    public static double dishYaw(double dx, double dz) {
        if (dx * dx + dz * dz < 1.0e-9) {
            return 0;
        }
        return Math.toDegrees(Math.atan2(-dx, -dz));
    }
}
