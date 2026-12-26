package com.en001.bulwark.client.visual;

import com.en001.bulwark.client.BulwarkClientConfig;

public record FieldSettings(boolean reducedFlashing, double opacity, double effectIntensity, double lodNear, double lodFar,
                            boolean colorblind, int maxRipples, int particlesPerSecond, boolean cameraShake, double glow,
                            double shaderGlow, boolean lowGeometry, double distantRange, boolean hullOutsideOnly) {

    public static final FieldSettings DEFAULTS = new FieldSettings(false, 1.0, 1.0, 48, 128, false, 12, 240, true, 1.0, 1.5, true, 384, true);
    private static volatile FieldSettings forced;

    public FieldSettings(boolean reducedFlashing, double opacity, double effectIntensity, double lodNear, double lodFar,
                         boolean colorblind, int maxRipples, int particlesPerSecond, boolean cameraShake, double glow,
                         double shaderGlow) {
        this(reducedFlashing, opacity, effectIntensity, lodNear, lodFar, colorblind, maxRipples, particlesPerSecond,
                cameraShake, glow, shaderGlow, true);
    }

    public FieldSettings(boolean reducedFlashing, double opacity, double effectIntensity, double lodNear, double lodFar,
                         boolean colorblind, int maxRipples, int particlesPerSecond, boolean cameraShake, double glow,
                         double shaderGlow, boolean lowGeometry) {
        this(reducedFlashing, opacity, effectIntensity, lodNear, lodFar, colorblind, maxRipples, particlesPerSecond,
                cameraShake, glow, shaderGlow, lowGeometry, 384);
    }

    public FieldSettings(boolean reducedFlashing, double opacity, double effectIntensity, double lodNear, double lodFar,
                         boolean colorblind, int maxRipples, int particlesPerSecond, boolean cameraShake, double glow,
                         double shaderGlow, boolean lowGeometry, double distantRange) {
        this(reducedFlashing, opacity, effectIntensity, lodNear, lodFar, colorblind, maxRipples, particlesPerSecond,
                cameraShake, glow, shaderGlow, lowGeometry, distantRange, true);
    }

    public static void force(FieldSettings s) {
        forced = s;
    }

    public static FieldSettings current() {
        FieldSettings f = forced;
        if (f != null) {
            return f;
        }
        return new FieldSettings(
                BulwarkClientConfig.b(BulwarkClientConfig.REDUCED_FLASHING, false),
                BulwarkClientConfig.d(BulwarkClientConfig.OPACITY, 1.0),
                BulwarkClientConfig.d(BulwarkClientConfig.EFFECT_INTENSITY, 1.0),
                BulwarkClientConfig.d(BulwarkClientConfig.LOD_NEAR, 48),
                BulwarkClientConfig.d(BulwarkClientConfig.LOD_FAR, 128),
                BulwarkClientConfig.b(BulwarkClientConfig.COLORBLIND, false),
                BulwarkClientConfig.i(BulwarkClientConfig.MAX_RIPPLES, 12),
                BulwarkClientConfig.i(BulwarkClientConfig.PARTICLES_PER_SECOND, 240),
                BulwarkClientConfig.b(BulwarkClientConfig.CAMERA_SHAKE, true),
                1.0,
                BulwarkClientConfig.d(BulwarkClientConfig.SHADER_GLOW, 1.5),
                BulwarkClientConfig.b(BulwarkClientConfig.LOW_SHIELD_GEOMETRY, true),
                BulwarkClientConfig.d(BulwarkClientConfig.DISTANT_RANGE, 384),
                BulwarkClientConfig.b(BulwarkClientConfig.HULL_SKIN_OUTSIDE_ONLY, true));
    }

    public static boolean forcedActive() {
        return forced != null;
    }
}
