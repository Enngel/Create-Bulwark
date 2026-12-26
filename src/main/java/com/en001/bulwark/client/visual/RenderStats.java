package com.en001.bulwark.client.visual;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.BulwarkClientConfig;

public final class RenderStats {
    private static volatile boolean forced;
    private static long frames;
    private static long nanos;
    private static long maxEarlyNanos;
    private static long triangles;
    private static long additiveTriangles;
    private static long windowFrames;

    private RenderStats() {
    }

    static boolean enabled() {
        return forced || BulwarkClientConfig.b(BulwarkClientConfig.DEBUG_RENDER_STATS, false);
    }

    public static void force(boolean on) {
        forced = on;
    }

    public static boolean forced() {
        return forced;
    }

    static synchronized void frame(long ns) {
        frames++;
        windowFrames++;
        nanos += ns;
        maxEarlyNanos = Math.max(maxEarlyNanos, ns);
        if (!forced && windowFrames >= 400) {
            Bulwark.LOG.info("[Bulwark] render stats: {}", summary());
            reset();
        }
    }

    static synchronized void addLate(long ns) {
        nanos += ns;
    }

    static synchronized void triangles(int count, boolean additive) {
        if (!enabled()) {
            return;
        }
        triangles += count;
        if (additive) {
            additiveTriangles += count;
        }
    }

    public static synchronized String summary() {
        if (frames == 0) {
            return "no frames";
        }
        return String.format(java.util.Locale.ROOT, "fieldFrames=%d meanMs=%.3f maxEarlyMs=%.3f trianglesPerFieldFrame=%.0f (additive %.0f)",
                frames, nanos / 1e6 / frames, maxEarlyNanos / 1e6, (double) triangles / frames, (double) additiveTriangles / frames);
    }

    public static synchronized void reset() {
        frames = 0;
        nanos = 0;
        maxEarlyNanos = 0;
        triangles = 0;
        additiveTriangles = 0;
        windowFrames = 0;
    }
}
