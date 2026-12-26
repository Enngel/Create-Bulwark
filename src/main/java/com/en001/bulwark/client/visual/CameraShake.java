package com.en001.bulwark.client.visual;

import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

public final class CameraShake {
    private static double intensity;
    private static double remaining;
    private static double total;
    private static final Random RND = new Random();

    private CameraShake() {
    }

    static void add(double strength, double ticks) {
        intensity = Math.min(2.0, Math.max(intensity, strength));
        remaining = Math.max(remaining, ticks);
        total = Math.max(total, ticks);
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles e) {
        if (remaining <= 0) {
            return;
        }
        remaining -= e.getPartialTick() > 0 ? 0.5 : 1;
        double k = intensity * Math.max(0, remaining / Math.max(1, total)) * 2.0;
        e.setYaw((float) (e.getYaw() + (RND.nextDouble() - 0.5) * k));
        e.setPitch((float) (e.getPitch() + (RND.nextDouble() - 0.5) * k));
        e.setRoll((float) (e.getRoll() + (RND.nextDouble() - 0.5) * k * 0.5));
        if (remaining <= 0) {
            intensity = 0;
            total = 0;
        }
    }
}
