package com.en001.bulwark.client.sound;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.client.visual.VisualRegistry;
import com.en001.bulwark.visual.VisualDefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public final class SoundSets extends SimplePreparableReloadListener<SoundSets.Loaded> {
    public static final SoundSets INSTANCE = new SoundSets();
    private static final String PREFIX = "create_bulwark/sound_set";
    private static final String FALLBACK_STYLE = com.en001.bulwark.visual.StyleIds.FALLBACK;
    private static final ResourceLocation SILENT = ResourceLocation.parse(SoundSetKeys.SILENT);

    public record Loaded(Map<String, Map<String, String>> sets, List<String> problems) {
    }

    private volatile Loaded loaded = new Loaded(Map.of(), List.of());
    private final Map<String, ResourceLocation[]> cache = new ConcurrentHashMap<>();
    private final Map<String, ResourceLocation> unknownKeys = new ConcurrentHashMap<>();
    private final Set<String> warned = ConcurrentHashMap.newKeySet();

    private SoundSets() {
    }

    public static ResourceLocation resolve(String styleId, String key) {
        return INSTANCE.lookup(styleId, key);
    }

    public List<String> problems() {
        return loaded.problems();
    }

    public List<String> setIds() {
        return new ArrayList<>(new TreeSet<>(loaded.sets().keySet()));
    }

    private ResourceLocation lookup(String styleId, String key) {
        int i = SoundSetKeys.index(key);
        if (i < 0) {
            return unknownKey(key);
        }
        String style = com.en001.bulwark.visual.StyleIds.canonical(styleId == null || styleId.isEmpty()
                ? BulwarkClientConfig.s(BulwarkClientConfig.DEFAULT_STYLE, FALLBACK_STYLE) : styleId);
        ResourceLocation[] row = cache.get(style);
        if (row == null) {
            row = cache.computeIfAbsent(style, this::build);
        }
        return row[i];
    }

    private ResourceLocation[] build(String style) {
        Loaded l = loaded;
        ResourceLocation id = ResourceLocation.tryParse(style);
        Map<String, String> set = id == null ? null : l.sets().get(id.toString());
        VisualDefs.StyleDef def0 = set == null && id != null ? VisualRegistry.INSTANCE.styleDef(id) : null;
        for (int guard = 0; set == null && def0 != null && def0.parent() != null && guard < 8; guard++) {
            set = l.sets().get(def0.parent().toString());
            def0 = VisualRegistry.INSTANCE.styleDef(def0.parent());
        }
        Map<String, String> def = l.sets().get(SoundSetKeys.DEFAULT_SET);
        ResourceLocation[] row = new ResourceLocation[SoundSetKeys.KEYS.size()];
        for (int i = 0; i < row.length; i++) {
            String key = SoundSetKeys.KEYS.get(i);
            ResourceLocation rl = ResourceLocation.tryParse(SoundSetKeys.resolve(set, def, key, this::usable));
            row[i] = rl != null ? rl : SILENT;
        }
        return row;
    }

    private boolean usable(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) {
            warnOnce("'" + id + "' is not a sound event id (falls back)");
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        SoundManager sm = mc == null ? null : mc.getSoundManager();
        if (sm == null || sm.getAvailableSounds().isEmpty() || sm.getSoundEvent(rl) != null) {
            return true;
        }
        warnOnce("no sound event '" + rl + "' is defined by any pack (falls back)");
        return false;
    }

    private ResourceLocation unknownKey(String key) {
        String k = key == null ? "" : key;
        ResourceLocation rl = unknownKeys.get(k);
        if (rl == null) {
            rl = unknownKeys.computeIfAbsent(k, kk -> {
                warnOnce("unknown sound-set key '" + kk + "' (known: " + SoundSetKeys.KEYS + ")");
                ResourceLocation r = kk.isEmpty() ? null : ResourceLocation.tryParse(SoundSetKeys.builtIn(kk));
                return r != null ? r : SILENT;
            });
        }
        return rl;
    }

    private void warnOnce(String message) {
        if (warned.add(message)) {
            Bulwark.LOG.warn("[Bulwark] Sound sets: {}", message);
        }
    }

    @Override
    protected Loaded prepare(ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Map<String, String>> sets = new HashMap<>();
        List<String> problems = new ArrayList<>();
        for (Map.Entry<ResourceLocation, List<Resource>> e
                : rm.listResourceStacks(PREFIX, rl -> rl.getPath().endsWith(".json")).entrySet()) {
            ResourceLocation file = e.getKey();
            String path = file.getPath().substring(PREFIX.length() + 1, file.getPath().length() - 5);
            Map<String, String> merged = new LinkedHashMap<>();
            for (Resource res : e.getValue()) {
                String where = "assets/" + file.getNamespace() + "/" + file.getPath() + " [" + res.sourcePackId() + "]";
                try (Reader r = res.openAsReader()) {
                    JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                    if (o.has("replace") && o.get("replace").getAsBoolean()) {
                        merged.clear();
                    }
                    JsonElement sounds = o.get("sounds");
                    if (sounds == null || !sounds.isJsonObject()) {
                        problems.add(where + ": no \"sounds\" object");
                        continue;
                    }
                    for (Map.Entry<String, JsonElement> kv : sounds.getAsJsonObject().entrySet()) {
                        String key = kv.getKey();
                        JsonElement v = kv.getValue();
                        if (SoundSetKeys.index(key) < 0) {
                            problems.add(where + ": unknown key '" + key + "' (ignored)");
                        } else if (!v.isJsonPrimitive() || !v.getAsJsonPrimitive().isString()
                                || ResourceLocation.tryParse(v.getAsString()) == null) {
                            problems.add(where + ": '" + key + "' must be a sound event id like create_bulwark:field." + key);
                        } else {
                            merged.put(key, ResourceLocation.parse(v.getAsString()).toString());
                        }
                    }
                } catch (Exception ex) {
                    problems.add(where + ": invalid JSON: " + ex.getMessage());
                }
            }
            sets.put(file.getNamespace() + ":" + path, Map.copyOf(merged));
        }
        return new Loaded(Map.copyOf(sets), List.copyOf(problems));
    }

    @Override
    protected void apply(Loaded l, ResourceManager rm, ProfilerFiller profiler) {
        loaded = l;
        cache.clear();
        unknownKeys.clear();
        warned.clear();
        if (!l.sets().containsKey(SoundSetKeys.DEFAULT_SET)) {
            Bulwark.LOG.warn("[Bulwark] Sound sets: no {} set; every key uses create_bulwark:field.<key>", SoundSetKeys.DEFAULT_SET);
        }
        Bulwark.LOG.info("[Bulwark] Loaded {} sound set(s) ({} problem(s))", l.sets().size(), l.problems().size());
        for (String p : l.problems()) {
            Bulwark.LOG.warn("[Bulwark] Sound sets: {}", p);
        }
    }
}
