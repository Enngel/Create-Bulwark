package com.en001.bulwark.core;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class CrystalUses {
    public record Bonus(double integrity, double regen) {
        public static final Bonus NONE = new Bonus(1.0, 1.0);
    }

    static final Map<String, Bonus> BUILT_IN = Map.of(
            "minecraft:amethyst_shard", new Bonus(1.10, 1.0),
            "create:rose_quartz", new Bonus(1.0, 1.10),
            "create_compressed:rose_quartz", new Bonus(1.0, 1.10));

    private static volatile Map<String, Bonus> table = BUILT_IN;

    private CrystalUses() {
    }

    public static void setTable(Map<String, Bonus> loaded) {
        table = loaded == null ? BUILT_IN : Map.copyOf(loaded);
    }

    public static Map<String, Bonus> table() {
        return table;
    }

    static Set<String> items(String frequencyKey) {
        Set<String> out = new HashSet<>();
        if (frequencyKey == null || frequencyKey.isEmpty()) {
            return out;
        }
        for (String part : frequencyKey.split("\\+")) {
            String id = part.trim();
            if (!id.isEmpty() && !id.equals("-")) {
                out.add(id);
            }
        }
        return out;
    }

    public static boolean containsAmethyst(String frequencyKey) {
        return items(frequencyKey).contains("minecraft:amethyst_shard");
    }

    public static boolean containsRoseQuartz(String frequencyKey) {
        Set<String> s = items(frequencyKey);
        return s.contains("create:rose_quartz") || s.contains("create_compressed:rose_quartz");
    }

    public static double integrityMultiplier(String frequencyKey) {
        double m = 1.0;
        for (String id : items(frequencyKey)) {
            m *= Math.max(0.0, table.getOrDefault(id, Bonus.NONE).integrity());
        }
        return m;
    }

    public static double regenMultiplier(String frequencyKey) {
        double m = 1.0;
        for (String id : items(frequencyKey)) {
            m *= Math.max(0.0, table.getOrDefault(id, Bonus.NONE).regen());
        }
        return m;
    }
}
