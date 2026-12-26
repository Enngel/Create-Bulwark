package com.en001.bulwark.client.block;

final class GeneratorMotion {
    static final int STALE_TICKS = 125;
    private long receipt = Long.MIN_VALUE;
    private double receivedAt;
    private double rate;

    double age(long stamp, double now, long nowMs) {
        if (stamp != receipt || now < receivedAt) {
            receipt = stamp;
            receivedAt = now - Math.clamp((nowMs - stamp) / 50.0, 0.0, STALE_TICKS + 1.0);
        }
        return now - receivedAt;
    }

    float turn(float angle, double previous, double now, double target, double inertia, boolean moving, boolean paused) {
        double dt = now - previous;
        if (!moving || previous < 0 || !Double.isFinite(dt) || dt < 0 || dt > 4) {
            rate = 0;
            return angle;
        }
        if (paused || dt == 0 || (target == 0 && rate == 0)) return angle;
        double delta = (target - rate) * -Math.expm1(-dt / inertia);
        double travel = target * dt - inertia * delta;
        rate += delta;
        if (target == 0 && rate < 0.001) rate = 0;
        return (float) ((angle + travel) % 720.0);
    }
}
