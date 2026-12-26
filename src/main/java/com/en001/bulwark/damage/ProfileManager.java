package com.en001.bulwark.damage;

import com.en001.bulwark.Bulwark;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class ProfileManager {
    public static final String KINETIC = "create_bulwark:kinetic";
    public static final String EXPLOSIVE = "create_bulwark:explosive";
    private static final Gson GSON = new GsonBuilder().create();

    public record DamageTypeDef(String id, double integrity, double heatPer10, int regenDelayTicks, double panelStress, double penetration,
                                String category) {
        public DamageTypeDef(String id, double integrity, double heatPer10, int regenDelayTicks) {
            this(id, integrity, heatPer10, regenDelayTicks, 1.0, 0.0, "shot");
        }
    }

    public record Profile(String source, int priority, ResourceLocation entity, TagKey<EntityType<?>> tag, String className,
                          String type, double damage, double speedReference, double speedExponent,
                          double factorMin, double factorMax, String onShield, int maxReflections,
                          double heatScale, double panelScale, int regenDelayTicks) {
        public Profile(String source, int priority, ResourceLocation entity, TagKey<EntityType<?>> tag, String className,
                       String type, double damage, double speedReference, double speedExponent, double factorMin, double factorMax) {
            this(source, priority, entity, tag, className, type, damage, speedReference, speedExponent, factorMin, factorMax, null, -1);
        }

        public Profile(String source, int priority, ResourceLocation entity, TagKey<EntityType<?>> tag, String className,
                       String type, double damage, double speedReference, double speedExponent, double factorMin, double factorMax,
                       String onShield, int maxReflections) {
            this(source, priority, entity, tag, className, type, damage, speedReference, speedExponent, factorMin, factorMax,
                    onShield, maxReflections, 1.0, 1.0, 0);
        }

        public double damageAt(double speed) {
            if (speedReference <= 0 || speedExponent == 0) {
                return damage;
            }
            double f = Math.pow(Math.max(0.0, speed) / speedReference, speedExponent);
            return damage * Math.max(factorMin, Math.min(factorMax, f));
        }
    }

    private static final DamageTypeDef FALLBACK_TYPE = new DamageTypeDef(KINETIC, 1.0, 0.2, 0);
    private static volatile Map<String, DamageTypeDef> types = builtInTypes();
    private static volatile List<Profile> profiles = List.of();
    private static final Map<EntityType<?>, Optional<Profile>> CACHE = new ConcurrentHashMap<>();

    private ProfileManager() {
    }

    public static Map<String, DamageTypeDef> types() {
        return types;
    }

    public static DamageTypeDef type(String id) {
        DamageTypeDef t = types.get(id);
        return t != null ? t : types.getOrDefault(KINETIC, FALLBACK_TYPE);
    }

    public static int profileCount() {
        return profiles.size();
    }

    public static int typeCount() {
        return types.size();
    }

    public static Profile resolve(Entity e) {
        return CACHE.computeIfAbsent(e.getType(), t -> Optional.ofNullable(find(e))).orElse(null);
    }

    private static Profile find(Entity e) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        Profile best = null;
        int bestRank = -1;
        for (Profile p : profiles) {
            int rank = -1;
            if (p.entity() != null && p.entity().equals(id)) {
                rank = 3_000_000 + p.priority();
            } else if (p.tag() != null && e.getType().is(p.tag())) {
                rank = 2_000_000 + p.priority();
            } else if (p.className() != null) {
                int depth = classDepth(e.getClass(), p.className());
                if (depth >= 0) {
                    rank = 1_000_000 - depth * 1000 + p.priority();
                }
            }
            if (rank > bestRank) {
                bestRank = rank;
                best = p;
            }
        }
        return best;
    }

    private static int classDepth(Class<?> c, String name) {
        int d = 0;
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass(), d++) {
            if (k.getName().equals(name)) {
                return d;
            }
        }
        return -1;
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new TypeLoader());
        event.addListener(new ProfileLoader());
    }

    public static void onTagsUpdated(TagsUpdatedEvent event) {
        CACHE.clear();
    }

    private static Map<String, DamageTypeDef> builtInTypes() {
        Map<String, DamageTypeDef> m = new HashMap<>();
        m.put(KINETIC, FALLBACK_TYPE);
        m.put(EXPLOSIVE, new DamageTypeDef(EXPLOSIVE, 1.0, 0.4, 0, 0.5, 0.0, "blast"));
        return m;
    }

    private static final class TypeLoader extends SimpleJsonResourceReloadListener {
        TypeLoader() {
            super(GSON, "bulwark/damage_type");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<String, DamageTypeDef> m = builtInTypes();
            for (var e : files.entrySet()) {
                String path = "data/" + e.getKey().getNamespace() + "/bulwark/damage_type/" + e.getKey().getPath() + ".json";
                try {
                    JsonObject o = e.getValue().getAsJsonObject();
                    String id = e.getKey().toString();
                    m.put(id, new DamageTypeDef(id,
                            num(o, "integrity", 1.0, path),
                            num(o, "heat_per_10", 0.2, path),
                            (int) num(o, "regen_delay_ticks", 0, path),
                            Math.max(0.0, num(o, "panel_stress", 1.0, path)),
                            Math.max(0.0, Math.min(1.0, num(o, "penetration", 0.0, path))),
                            o.has("category") ? o.get("category").getAsString() : "shot"));
                } catch (Exception ex) {
                    Bulwark.LOG.warn("[Bulwark] {} → invalid damage type: {}", path, ex.getMessage());
                }
            }
            types = m;
            CACHE.clear();
            Bulwark.LOG.info("[Bulwark] Loaded {} damage types", m.size());
        }
    }

    private static final class ProfileLoader extends SimpleJsonResourceReloadListener {
        ProfileLoader() {
            super(GSON, "bulwark/projectile_profile");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            List<Profile> out = new ArrayList<>();
            for (var e : files.entrySet()) {
                String path = "data/" + e.getKey().getNamespace() + "/bulwark/projectile_profile/" + e.getKey().getPath() + ".json";
                try {
                    JsonObject root = e.getValue().getAsJsonObject();
                    if (!root.has("profiles") || !root.get("profiles").isJsonArray()) {
                        Bulwark.LOG.warn("[Bulwark] {} → profiles: expected an array", path);
                        continue;
                    }
                    JsonArray arr = root.getAsJsonArray("profiles");
                    for (int i = 0; i < arr.size(); i++) {
                        String at = path + " → profiles[" + i + "]";
                        try {
                            out.add(parseProfile(arr.get(i).getAsJsonObject(), at));
                        } catch (Exception ex) {
                            Bulwark.LOG.warn("[Bulwark] {}: {}", at, ex.getMessage());
                        }
                    }
                } catch (Exception ex) {
                    Bulwark.LOG.warn("[Bulwark] {} → invalid file: {}", path, ex.getMessage());
                }
            }
            out.sort(Comparator.comparingInt(Profile::priority).reversed());
            profiles = List.copyOf(out);
            CACHE.clear();
            Bulwark.LOG.info("[Bulwark] Loaded {} projectile profiles", out.size());
        }
    }

    static Profile parseProfile(JsonObject o, String at) {
        if (!o.has("match") || !o.get("match").isJsonObject()) {
            throw new IllegalArgumentException("match: expected an object");
        }
        JsonObject match = o.getAsJsonObject("match");
        ResourceLocation entity = null;
        TagKey<EntityType<?>> tag = null;
        String cls = null;
        if (match.has("entity")) {
            entity = ResourceLocation.parse(match.get("entity").getAsString());
        }
        if (match.has("entity_tag")) {
            String s = match.get("entity_tag").getAsString();
            tag = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse(s.startsWith("#") ? s.substring(1) : s));
        }
        if (match.has("class")) {
            cls = match.get("class").getAsString();
        }
        if (entity == null && tag == null && cls == null) {
            throw new IllegalArgumentException("match: needs entity, entity_tag or class");
        }
        if (!o.has("damage")) {
            throw new IllegalArgumentException("damage: missing");
        }
        String type = o.has("damage_type") ? o.get("damage_type").getAsString() : KINETIC;
        String onShield = null;
        if (o.has("on_shield")) {
            onShield = o.get("on_shield").getAsString();
            if (com.en001.bulwark.core.ProjectilePolicy.OnShield.parse(onShield) == null) {
                throw new IllegalArgumentException("on_shield: expected detonate, stop, bounce, reflect or pass (" + at + ")");
            }
        }
        int maxRefl = (int) num(o, "max_reflections", -1, at);
        double heatScale = num(o, "heat_scale", 1.0, at);
        double panelScale = num(o, "panel_scale", 1.0, at);
        double regenDelay = num(o, "regen_delay_ticks", 0, at);
        if (!(heatScale >= 0 && heatScale <= 20) || !(panelScale >= 0 && panelScale <= 20) || !(regenDelay >= 0 && regenDelay <= 6000)) {
            throw new IllegalArgumentException("heat_scale and panel_scale: 0..20, regen_delay_ticks: 0..6000 (" + at + ")");
        }
        return new Profile(at, (int) num(o, "priority", 0, at), entity, tag, cls, type,
                num(o, "damage", 0, at), num(o, "speed_reference", 0, at), num(o, "speed_exponent", 0, at),
                num(o, "speed_factor_min", 0.25, at), num(o, "speed_factor_max", 4.0, at), onShield, Math.max(-1, Math.min(16, maxRefl)),
                heatScale, panelScale, (int) regenDelay);
    }

    private static double num(JsonObject o, String key, double def, String at) {
        if (!o.has(key)) {
            return def;
        }
        JsonElement el = o.get(key);
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(key + ": expected a number (" + at + ")");
        }
        return el.getAsDouble();
    }
}
