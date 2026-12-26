package com.en001.bulwark.core;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class FieldMetrics {
    private static final Map<String, LongAdder> COUNTS = new ConcurrentHashMap<>();

    private FieldMetrics() {
    }

    public static void inc(String name) {
        COUNTS.computeIfAbsent(name, k -> new LongAdder()).increment();
    }

    public static long get(String name) {
        LongAdder a = COUNTS.get(name);
        return a == null ? 0 : a.sum();
    }

    public static void reset() {
        COUNTS.clear();
    }

    public static Map<String, Long> snapshot() {
        Map<String, Long> out = new TreeMap<>();
        COUNTS.forEach((k, v) -> out.put(k, v.sum()));
        return out;
    }
}
