package com.en001.bulwark.client.sound;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class SoundSetKeys {
    public static final String NAMESPACE = "create_bulwark";
    public static final String DEFAULT_SET = NAMESPACE + ":default";
    public static final String SILENT = "minecraft:intentionally_empty";

    public static final List<String> KEYS = List.of(
            "impact_light", "impact_kinetic", "impact_piercing", "impact_thermal", "impact_energy", "impact_shrapnel",
            "impact_explosive", "impact_heavy", "boom_far", "crackle_near", "overflow", "layer_lost", "reflect", "leak",
            "recharge_start", "recharge_full", "overheat", "critical", "type_change", "online", "rain");

    private static final Map<String, Integer> INDEX = new HashMap<>();

    static {
        for (int i = 0; i < KEYS.size(); i++) {
            INDEX.put(KEYS.get(i), i);
        }
    }

    private SoundSetKeys() {
    }

    public static int index(String key) {
        Integer i = key == null ? null : INDEX.get(key);
        return i == null ? -1 : i;
    }

    public static String builtIn(String key) {
        return NAMESPACE + ":field." + key;
    }

    public static String resolve(Map<String, String> styleSet, Map<String, String> defaultSet, String key, Predicate<String> usable) {
        String id = styleSet == null ? null : styleSet.get(key);
        if (id != null && usable.test(id)) {
            return id;
        }
        id = defaultSet == null ? null : defaultSet.get(key);
        if (id != null && usable.test(id)) {
            return id;
        }
        return builtIn(key);
    }

    public static boolean validId(String id) {
        int colon = id == null ? -1 : id.indexOf(':');
        if (colon <= 0 || colon == id.length() - 1) {
            return false;
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean ok = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.'
                    || c == '/' && i > colon || i == colon;
            if (!ok) {
                return false;
            }
        }
        return true;
    }
}
