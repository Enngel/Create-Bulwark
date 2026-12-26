package com.en001.bulwark.client.visual;

import org.slf4j.LoggerFactory;

public final class FieldRendererGuard {
    public static volatile boolean disabled;

    private FieldRendererGuard() {
    }

    public static void fail(Throwable t) {
        if (!disabled) {
            disabled = true;
            LoggerFactory.getLogger("create_bulwark").error("[Bulwark] Field renderer failed; falling back to the base look", t);
        }
    }
}
