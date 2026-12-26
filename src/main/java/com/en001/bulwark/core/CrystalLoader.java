package com.en001.bulwark.core;

import com.en001.bulwark.Bulwark;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.HashMap;
import java.util.Map;

public final class CrystalLoader extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().create();

    public CrystalLoader() {
        super(GSON, "bulwark/crystals");
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new CrystalLoader());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, CrystalUses.Bonus> m = new HashMap<>();
        for (var e : files.entrySet()) {
            String path = "data/" + e.getKey().getNamespace() + "/bulwark/crystals/" + e.getKey().getPath() + ".json";
            try {
                JsonObject o = e.getValue().getAsJsonObject();
                CrystalUses.Bonus b = new CrystalUses.Bonus(num(o, "integrity"), num(o, "regen"));
                if (o.has("item")) {
                    m.put(id(o.get("item").getAsString(), path), b);
                }
                if (o.has("items")) {
                    for (JsonElement it : o.getAsJsonArray("items")) {
                        m.put(id(it.getAsString(), path), b);
                    }
                }
            } catch (Exception ex) {
                Bulwark.LOG.warn("[Bulwark] {} → invalid crystal: {}", path, ex.getMessage());
            }
        }
        CrystalUses.setTable(m);
        Bulwark.LOG.info("[Bulwark] Loaded {} crystal bonuses", m.size());
    }

    private static double num(JsonObject o, String key) {
        if (!o.has(key)) {
            return 1.0;
        }
        double v = o.get(key).getAsDouble();
        if (!Double.isFinite(v) || v < 0 || v > 10) {
            throw new IllegalArgumentException(key + " must be between 0 and 10");
        }
        return v;
    }

    private static String id(String s, String path) {
        ResourceLocation rl = ResourceLocation.tryParse(s);
        if (rl == null) {
            throw new IllegalArgumentException("not an item id: " + s);
        }
        return rl.toString();
    }
}
