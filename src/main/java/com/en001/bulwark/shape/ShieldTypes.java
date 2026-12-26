package com.en001.bulwark.shape;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.network.ShieldTypesPayload;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ShieldTypes {
    private static final Gson GSON = new GsonBuilder().create();
    private static volatile Map<String, ShieldTypeDef> types = Map.of();
    private static volatile Map<String, String> raw = Map.of();

    private ShieldTypes() {
    }

    public static ShieldTypeDef get(String id) {
        ShieldTypeDef def = raw(id);
        if (def == null || def.enabled()) {
            return def;
        }
        ShieldTypeDef fallback = raw(def.fallback());
        if (fallback != null && fallback.enabled()) {
            return fallback;
        }
        List<ShieldTypeDef> on = all();
        return on.isEmpty() ? def : on.get(0);
    }

    public static ShieldTypeDef raw(String id) {
        return id == null || id.isEmpty() ? null : types.get(id);
    }

    public static boolean disabled(String id) {
        ShieldTypeDef def = raw(id);
        return def != null && !def.enabled();
    }

    public static List<ShieldTypeDef> all() {
        List<ShieldTypeDef> l = new ArrayList<>();
        for (ShieldTypeDef d : types.values()) {
            if (d.enabled()) {
                l.add(d);
            }
        }
        l.sort(Comparator.comparingInt(ShieldTypeDef::order).thenComparing(ShieldTypeDef::id));
        return l;
    }

    public static List<ShieldTypeDef> everything() {
        List<ShieldTypeDef> l = new ArrayList<>(types.values());
        l.sort(Comparator.comparingInt(ShieldTypeDef::order).thenComparing(ShieldTypeDef::id));
        return l;
    }

    public static String next(String id, int step) {
        List<ShieldTypeDef> l = all();
        if (l.isEmpty()) {
            return "";
        }
        int i = 0;
        for (int k = 0; k < l.size(); k++) {
            if (l.get(k).id().equals(id)) {
                i = k + step;
                break;
            }
        }
        return l.get(Math.floorMod(i, l.size())).id();
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new Loader());
    }

    public static void onDatapackSync(OnDatapackSyncEvent event) {
        ShieldTypesPayload p = new ShieldTypesPayload(encode());
        if (event.getPlayer() != null) {
            PacketDistributor.sendToPlayer(event.getPlayer(), p);
        } else {
            for (ServerPlayer sp : event.getPlayerList().getPlayers()) {
                PacketDistributor.sendToPlayer(sp, p);
            }
        }
    }

    private static String encode() {
        JsonObject o = new JsonObject();
        for (Map.Entry<String, String> e : raw.entrySet()) {
            o.add(e.getKey(), JsonParser.parseString(e.getValue()));
        }
        return GSON.toJson(o);
    }

    public static void acceptSync(String json) {
        Map<String, ShieldTypeDef> m = new LinkedHashMap<>();
        Map<String, String> r = new LinkedHashMap<>();
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        for (Map.Entry<String, JsonElement> e : o.entrySet()) {
            try {
                m.put(e.getKey(), ShieldTypeDef.parse(e.getKey(), e.getValue().getAsJsonObject()));
                r.put(e.getKey(), e.getValue().toString());
            } catch (Exception ex) {
                Bulwark.LOG.warn("[Bulwark] synced shield type {} rejected: {}", e.getKey(), ex.getMessage());
            }
        }
        types = Map.copyOf(m);
        raw = Map.copyOf(r);
    }

    private static final class Loader extends SimpleJsonResourceReloadListener {
        Loader() {
            super(GSON, "bulwark/shield_type");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<String, ShieldTypeDef> m = new LinkedHashMap<>();
            Map<String, String> r = new LinkedHashMap<>();
            for (var e : files.entrySet()) {
                String path = "data/" + e.getKey().getNamespace() + "/bulwark/shield_type/" + e.getKey().getPath() + ".json";
                try {
                    String id = e.getKey().toString();
                    m.put(id, ShieldTypeDef.parse(id, e.getValue().getAsJsonObject()));
                    r.put(id, e.getValue().toString());
                } catch (Exception ex) {
                    Bulwark.LOG.warn("[Bulwark] {} → invalid shield type: {}", path, ex.getMessage());
                }
            }
            types = Map.copyOf(m);
            raw = Map.copyOf(r);
            Bulwark.LOG.info("[Bulwark] Loaded {} shield types", m.size());
        }
    }
}
