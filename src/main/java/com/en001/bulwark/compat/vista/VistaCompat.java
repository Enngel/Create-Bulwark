package com.en001.bulwark.compat.vista;

import net.neoforged.fml.ModList;

public final class VistaCompat {
    private static Boolean present;

    private VistaCompat() {
    }

    private static boolean present() {
        if (present == null) {
            present = ModList.get() != null && ModList.get().isLoaded("vista");
        }
        return present;
    }

    public static boolean inFeed() {
        if (!present()) {
            return false;
        }
        try {
            return Impl.inFeed();
        } catch (Throwable t) {
            present = false;
            return false;
        }
    }

    public static int depth() {
        if (!present()) {
            return 0;
        }
        try {
            return Impl.depth();
        } catch (Throwable t) {
            present = false;
            return 0;
        }
    }

    private static final class Impl {
        static boolean inFeed() {
            return net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer.isRenderingLiveFeed()
                    || net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer.isRenderingCameraFeed()
                    || net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer.isRenderingMirrorReflection();
        }

        static int depth() {
            return net.mehvahdjukaar.vista.client.renderer.VistaLevelRenderer.getCurrentDepth();
        }
    }
}
