package com.en001.bulwark.core.io;

import com.en001.bulwark.core.CoreAssembly;

import java.util.function.Function;

public final class SectorBridge {
    private static volatile Function<CoreAssembly, Object> provider = a -> null;

    private SectorBridge() {
    }

    public static void provider(Function<CoreAssembly, Object> p) {
        provider = p == null ? a -> null : p;
    }

    public static Object sectors(CoreAssembly a) {
        return a == null ? null : provider.apply(a);
    }
}
