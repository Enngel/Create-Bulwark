package com.en001.bulwark.compat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SelfCheck {
    private static final Logger LOG = LoggerFactory.getLogger("create_bulwark");
    private static final List<String> SKIPPED = Collections.synchronizedList(new ArrayList<>());
    private static volatile int checked;
    private static volatile int applied;
    private static volatile boolean ran;
    private static volatile boolean logged;

    private SelfCheck() {
    }

    static void record(String hook, boolean ok) {
        checked++;
        if (ok) {
            applied++;
        } else {
            SKIPPED.add(hook);
        }
    }

    static void markRan() {
        ran = true;
    }

    public static boolean allOk() {
        return ran;
    }

    public static List<String> problems() {
        synchronized (SKIPPED) {
            return new ArrayList<>(SKIPPED);
        }
    }

    public static String verdict() {
        if (!ran) {
            return "not run";
        }
        return "PASS (" + applied + "/" + checked + " optional integration hooks applied"
                + (SKIPPED.isEmpty() ? ")" : "; skipped, mod absent or changed: " + problems() + ")");
    }

    public static String shortVerdict() {
        return ran ? "PASS" : "not run";
    }

    public static void logVerdict() {
        if (logged || !ran) {
            return;
        }
        logged = true;
        LOG.info("[Bulwark] integration self-check {}", verdict());
    }
}
