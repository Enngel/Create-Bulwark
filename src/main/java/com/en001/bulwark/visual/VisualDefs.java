package com.en001.bulwark.visual;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class VisualDefs {
    private VisualDefs() {
    }

    public static final Set<String> LAYER_TYPES = LayerType.ids();
    public static final Set<String> EVENTS = Set.of("hit", "overflow", "friendly_pass", "collapse", "online", "cold_start",
            "standby", "spool_up", "reflect", "leak", "layer_lost", "weak_zone_hit", "recharge_start", "recharge_full",
            "type_change", "overheat", "sustained_pressure", "deflect");
    public static final Set<String> EFFECTS = Set.of("ripple", "hex_flash", "cell_highlight", "particles", "spark_arcs",
            "sound", "camera_shake", "color_override", "light_flash", "shatter", "heat_glow", "coord_wave", "dent", "pepper",
            "crawl", "streak", "scorch");
    public static final List<String> STATES = List.of("spool_up", "idle", "strained", "critical", "overheat", "collapse",
            "lockout", "cold_start", "shutdown", "standby");
    public static final Set<String> TRACKS = Set.of("opacity", "scale", "emissive", "sweep", "noise_amplitude", "distortion",
            "brightness");

    public static final class Problems {
        public final List<String> list = new ArrayList<>();
        private String file = "?";

        public void file(String f) {
            file = f;
        }

        public void add(String path, String msg) {
            list.add(file + " → " + path + ": " + msg);
        }
    }

    public record Ramp(float[] stops, int[] colors) {
        public int sample(double x) {
            int n = stops.length;
            if (n == 0) {
                return 0xFFFFFF;
            }
            int lo = -1, hi = -1;
            for (int i = 0; i < n; i++) {
                if (stops[i] <= x && (lo < 0 || stops[i] > stops[lo])) {
                    lo = i;
                }
                if (stops[i] >= x && (hi < 0 || stops[i] < stops[hi])) {
                    hi = i;
                }
            }
            if (lo < 0) {
                return colors[hi];
            }
            if (hi < 0 || lo == hi) {
                return colors[lo];
            }
            double t = (x - stops[lo]) / (stops[hi] - stops[lo]);
            return Colors.lerp(colors[lo], colors[hi], t);
        }
    }

    public record ColorSpec(int fixed, String ramp) {
        public static final ColorSpec WHITE = new ColorSpec(0xFFFFFF, null);
    }

    public record LayerDef(String type, String id, ColorSpec color, Expr opacity, float emissive, boolean additive,
                           float scrollU, float scrollV, float pulseSpeed, float pulseAmplitude, float scale,
                           Expr visibleWhen, ResourceLocation texture, Map<String, Float> params) {
        public float param(String key, float def) {
            Float v = params.get(key);
            return v == null ? def : v;
        }
    }

    public record LodDef(float distance, Set<String> drop) {
    }

    public record PatternDef(ResourceLocation id, float baseOpacity, List<LayerDef> layers, Map<String, Ramp> ramps,
                             List<LodDef> lod, float reducedFlashingPulse) {
    }

    public record TimedEvent(int at, String sound, float volume, float pitch, String particle, int count, String where,
                             String reaction) {
    }

    public record StateTimeline(int duration, boolean loop, float probability, Map<String, Keyframes> tracks,
                                List<TimedEvent> events) {
    }

    public record AnimationDef(ResourceLocation id, int crossfade, Map<String, StateTimeline> states) {
        public StateTimeline state(String... names) {
            for (String n : names) {
                StateTimeline s = states.get(n);
                if (s != null) {
                    return s;
                }
            }
            return null;
        }
    }

    public record EffectDef(String type, Map<String, Expr> num, Map<String, float[]> ranges, Map<String, String> str) {
        public double n(String key, double def, double[] vars) {
            Expr e = num.get(key);
            return e == null ? def : e.eval(vars);
        }

        public double range(String key, double def, java.util.Random rnd) {
            float[] r = ranges.get(key);
            if (r != null) {
                return r[0] + rnd.nextDouble() * (r[1] - r[0]);
            }
            Expr e = num.get(key);
            return e == null ? def : e.eval(new double[Expr.VARIABLES.size()]);
        }

        public String s(String key, String def) {
            return str.getOrDefault(key, def);
        }
    }

    public record RuleDef(String on, Set<String> damageTypes, float minStrength, float maxStrength, boolean insideViewer,
                          Boolean insideFilter, int priority, boolean exclusive, List<EffectDef> effects) {
    }

    public record ReactionDef(ResourceLocation id, List<RuleDef> rules) {
    }

    public record StyleDef(ResourceLocation id, String name, ResourceLocation pattern, ResourceLocation animation,
                           ResourceLocation reactions, int cardColor, ResourceLocation parent, float exposure) {
    }

    public record IdentityDef(ResourceLocation id, float styleOpacity, float baseOpacity, int revealCoord, int revealTicks,
                              float revealScale, String revealEase, List<LayerDef> layers, EdgeDef edge, float weakFlare,
                              float innerOpacity, List<RuleDef> reactions, boolean revealInvert, float rimSharpen) {
    }

    public record EdgeDef(ColorSpec color, float opacity, float ground, float emissive) {
    }

    static float f(JsonObject o, String k, float def, String path, Problems p) {
        if (!o.has(k)) {
            return def;
        }
        JsonElement e = o.get(k);
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
            return e.getAsFloat();
        }
        p.add(path + "." + k, "expected a number");
        return def;
    }

    static String s(JsonObject o, String k, String def) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : def;
    }

    static Expr expr(JsonObject o, String k, double def, String path, Problems p) {
        if (!o.has(k)) {
            return Expr.constant(def);
        }
        JsonElement e = o.get(k);
        try {
            if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
                return Expr.constant(e.getAsDouble());
            }
            if (e.isJsonPrimitive()) {
                return Expr.parse(e.getAsString());
            }
        } catch (IllegalArgumentException ex) {
            p.add(path + "." + k, ex.getMessage());
            return Expr.constant(def);
        }
        p.add(path + "." + k, "expected a number or an expression string");
        return Expr.constant(def);
    }

    static ResourceLocation rl(String s, String path, Problems p) {
        ResourceLocation r = s == null ? null : ResourceLocation.tryParse(s);
        if (s != null && r == null) {
            p.add(path, "invalid id '" + s + "'");
        }
        return r;
    }

    static String stripNs(String type) {
        int i = type.indexOf(':');
        return i >= 0 ? type.substring(i + 1) : type;
    }

    static void warnUnknown(JsonObject o, Set<String> known, String path, Problems p) {
        for (String k : o.keySet()) {
            if (!known.contains(k) && !k.startsWith("$") && !k.equals("_comment")) {
                p.add(path + "." + k, "unknown field (ignored)");
            }
        }
    }

    private static final Set<String> LAYER_KEYS = Set.of("type", "id", "color", "opacity", "emissive", "blend", "scroll",
            "pulse", "scale", "visible_when", "texture", "mapping", "cell_size", "line_width", "cells", "power", "intensity",
            "direction", "speed", "width", "rows", "rivets", "octaves", "frequency", "amplitude", "density", "count", "mask",
            "mask_min", "mask_max", "mask_invert", "coord", "shell", "inside_fade", "inside_opacity", "offset", "far", "band", "band_center",
            "band_width", "hit_only", "inset");
    private static final Set<String> PARAM_KEYS = Set.of("cell_size", "line_width", "cells", "power", "intensity", "speed",
            "width", "rows", "rivets", "octaves", "frequency", "amplitude", "density", "count", "mask_min", "mask_max",
            "mask_invert", "shell", "inside_fade", "inside_opacity", "offset", "far", "band_center", "band_width", "hit_only", "inset");
    public static final List<String> COORDS = List.of("height", "axial", "azimuth", "polar", "zone", "edge", "emitter",
            "shell", "contact");
    public static final List<String> MAPPINGS = List.of("surface", "axial");

    public static PatternDef pattern(ResourceLocation id, JsonObject o, Problems p) {
        warnUnknown(o, Set.of("schema", "base_opacity", "layers", "ramps", "lod", "accessibility", "frequency_tint", "name"), "", p);
        Map<String, Ramp> ramps = new HashMap<>();
        if (o.has("ramps") && o.get("ramps").isJsonObject()) {
            for (var e : o.getAsJsonObject("ramps").entrySet()) {
                Ramp r = ramp(e.getValue(), "ramps." + e.getKey(), p);
                if (r != null) {
                    ramps.put(e.getKey(), r);
                }
            }
        }
        List<LayerDef> layers = new ArrayList<>();
        if (!o.has("layers") || !o.get("layers").isJsonArray()) {
            p.add("layers", "expected an array of layers");
        } else {
            JsonArray arr = o.getAsJsonArray("layers");
            for (int i = 0; i < arr.size(); i++) {
                String path = "layers[" + i + "]";
                if (!arr.get(i).isJsonObject()) {
                    p.add(path, "expected an object");
                    continue;
                }
                LayerDef l = layer(arr.get(i).getAsJsonObject(), path, p);
                if (l != null) {
                    layers.add(l);
                }
            }
        }
        List<LodDef> lod = new ArrayList<>();
        if (o.has("lod") && o.get("lod").isJsonArray()) {
            JsonArray arr = o.getAsJsonArray("lod");
            for (int i = 0; i < arr.size(); i++) {
                if (!arr.get(i).isJsonObject()) {
                    continue;
                }
                JsonObject lo = arr.get(i).getAsJsonObject();
                Set<String> drop = new HashSet<>();
                if (lo.has("drop") && lo.get("drop").isJsonArray()) {
                    for (JsonElement d : lo.getAsJsonArray("drop")) {
                        drop.add(stripNs(d.getAsString()));
                    }
                }
                lod.add(new LodDef(f(lo, "distance", 64, "lod[" + i + "]", p), drop));
            }
        }
        float reducedPulse = 0f;
        return new PatternDef(id, f(o, "base_opacity", 0.16f, "", p), layers, ramps, lod, reducedPulse);
    }

    private static LayerDef layer(JsonObject o, String path, Problems p) {
        warnUnknown(o, LAYER_KEYS, path, p);
        String type = stripNs(s(o, "type", ""));
        if (!LAYER_TYPES.contains(type)) {
            p.add(path + ".type", "unknown layer type '" + type + "' (known: " + LAYER_TYPES + ")");
            return null;
        }
        ColorSpec color = color(o.get("color"), path + ".color", p);
        float su = 0, sv = 0;
        if (o.has("scroll")) {
            JsonElement e = o.get("scroll");
            if (e.isJsonArray() && e.getAsJsonArray().size() == 2) {
                su = e.getAsJsonArray().get(0).getAsFloat();
                sv = e.getAsJsonArray().get(1).getAsFloat();
            } else {
                p.add(path + ".scroll", "expected 2 numbers");
            }
        }
        float ps = 0, pa = 0;
        if (o.has("pulse")) {
            if (o.get("pulse").isJsonObject()) {
                JsonObject po = o.getAsJsonObject("pulse");
                ps = f(po, "speed", 0, path + ".pulse", p);
                pa = f(po, "amplitude", 0, path + ".pulse", p);
            } else {
                p.add(path + ".pulse", "expected {speed, amplitude}");
            }
        }
        Expr visible = null;
        if (o.has("visible_when")) {
            try {
                visible = Expr.parse(o.get("visible_when").getAsString());
            } catch (Exception ex) {
                p.add(path + ".visible_when", ex.getMessage());
            }
        }
        ResourceLocation tex = null;
        LayerType layerType = LayerType.byId(type);
        if (layerType.externalTexture()) {
            tex = rl(s(o, "texture", null), path + ".texture", p);
            if (tex == null) {
                p.add(path + ".texture", "a texture layer needs \"texture\": \"namespace:path\"");
                return null;
            }
        }
        String blend = s(o, "blend", layerType.defaultBlend());
        if (!blend.equals("alpha") && !blend.equals("additive")) {
            p.add(path + ".blend", "expected \"alpha\" or \"additive\"");
            blend = "alpha";
        }
        Map<String, Float> params = new HashMap<>();
        for (String k : PARAM_KEYS) {
            if (o.has(k)) {
                params.put(k, f(o, k, 0, path, p));
            }
        }
        if (type.equals("scanline") && o.has("direction")) {
            params.put("down", s(o, "direction", "up").equals("down") ? 1f : 0f);
        }
        code(o, "mapping", MAPPINGS, "mapping", params, path, p);
        code(o, "mask", COORDS, "mask", params, path, p);
        code(o, "coord", COORDS, "coord", params, path, p);
        code(o, "band", COORDS, "band", params, path, p);
        return new LayerDef(type, s(o, "id", type), color, expr(o, "opacity", 0.5, path, p), f(o, "emissive", 0.8f, path, p),
                blend.equals("additive"), su, sv, ps, pa, f(o, "scale", 1f, path, p), visible, tex, params);
    }

    private static void code(JsonObject o, String key, List<String> names, String param, Map<String, Float> params, String path, Problems p) {
        if (!o.has(key)) {
            return;
        }
        String v = stripNs(s(o, key, ""));
        int i = names.indexOf(v);
        if (i < 0) {
            p.add(path + "." + key, "unknown " + key + " '" + v + "' (known: " + names + ")");
            return;
        }
        params.put(param, (float) i);
    }

    static ColorSpec color(JsonElement e, String path, Problems p) {
        if (e == null) {
            return ColorSpec.WHITE;
        }
        String s = e.getAsString();
        if (s.startsWith("#")) {
            try {
                return new ColorSpec(Integer.parseInt(s.substring(1), 16) & 0xFFFFFF, null);
            } catch (NumberFormatException ex) {
                p.add(path, "bad hex colour '" + s + "'");
                return ColorSpec.WHITE;
            }
        }
        return new ColorSpec(0xFFFFFF, s.toLowerCase(Locale.ROOT));
    }

    static Ramp ramp(JsonElement e, String path, Problems p) {
        if (!e.isJsonArray()) {
            p.add(path, "expected [[stop, \"#RRGGBB\"], ...]");
            return null;
        }
        JsonArray a = e.getAsJsonArray();
        float[] stops = new float[a.size()];
        int[] colors = new int[a.size()];
        for (int i = 0; i < a.size(); i++) {
            try {
                JsonArray pair = a.get(i).getAsJsonArray();
                stops[i] = pair.get(0).getAsFloat();
                colors[i] = Integer.parseInt(pair.get(1).getAsString().substring(1), 16);
            } catch (Exception ex) {
                p.add(path + "[" + i + "]", "expected [stop, \"#RRGGBB\"]");
                return null;
            }
        }
        return new Ramp(stops, colors);
    }

    public static AnimationDef animation(ResourceLocation id, JsonObject o, Problems p) {
        warnUnknown(o, Set.of("schema", "crossfade", "states"), "", p);
        Map<String, StateTimeline> states = new LinkedHashMap<>();
        if (o.has("states") && o.get("states").isJsonObject()) {
            for (var e : o.getAsJsonObject("states").entrySet()) {
                String path = "states." + e.getKey();
                if (!STATES.contains(e.getKey())) {
                    p.add(path, "unknown state (known: " + STATES + ")");
                    continue;
                }
                if (!e.getValue().isJsonObject()) {
                    p.add(path, "expected an object");
                    continue;
                }
                states.put(e.getKey(), timeline(e.getValue().getAsJsonObject(), path, p));
            }
        } else {
            p.add("states", "expected an object of state timelines");
        }
        return new AnimationDef(id, (int) f(o, "crossfade", 6, "", p), states);
    }

    private static StateTimeline timeline(JsonObject o, String path, Problems p) {
        warnUnknown(o, Set.of("duration", "loop", "probability", "tracks", "events"), path, p);
        Map<String, Keyframes> tracks = new HashMap<>();
        int duration = (int) f(o, "duration", 20, path, p);
        if (o.has("tracks") && o.get("tracks").isJsonObject()) {
            for (var e : o.getAsJsonObject("tracks").entrySet()) {
                String tp = path + ".tracks." + e.getKey();
                String key = e.getKey();
                if (!TRACKS.contains(key) && !key.matches("layer:[A-Za-z0-9_]+\\.(opacity|speed|scale)")) {
                    p.add(tp, "unknown track (known: " + TRACKS + " or layer:<index|id>.opacity|speed|scale)");
                    continue;
                }
                Keyframes k = keyframes(e.getValue(), tp, p);
                if (k != null) {
                    tracks.put(key, k);
                }
            }
        }
        List<TimedEvent> events = new ArrayList<>();
        if (o.has("events") && o.get("events").isJsonArray()) {
            JsonArray arr = o.getAsJsonArray("events");
            for (int i = 0; i < arr.size(); i++) {
                JsonObject ev = arr.get(i).getAsJsonObject();
                String ep = path + ".events[" + i + "]";
                events.add(new TimedEvent((int) f(ev, "at", 0, ep, p), s(ev, "sound", null), f(ev, "volume", 1, ep, p),
                        f(ev, "pitch", 1, ep, p), s(ev, "particles", null), (int) f(ev, "count", 10, ep, p),
                        s(ev, "where", "core"), s(ev, "reaction", null)));
            }
        }
        return new StateTimeline(duration, o.has("loop") && o.get("loop").getAsBoolean(), f(o, "probability", 1, path, p), tracks, events);
    }

    static Keyframes keyframes(JsonElement e, String path, Problems p) {
        if (!e.isJsonArray()) {
            p.add(path, "expected [[tick, value, \"easing\"], ...]");
            return null;
        }
        List<float[]> tv = new ArrayList<>();
        List<String> eas = new ArrayList<>();
        JsonArray a = e.getAsJsonArray();
        for (int i = 0; i < a.size(); i++) {
            try {
                JsonArray k = a.get(i).getAsJsonArray();
                tv.add(new float[]{k.get(0).getAsFloat(), k.get(1).getAsFloat()});
                String ease = k.size() > 2 ? k.get(2).getAsString() : "linear";
                if (!Easing.isKnown(ease)) {
                    p.add(path + "[" + i + "]", "unknown easing '" + ease + "', using linear");
                    ease = "linear";
                }
                eas.add(ease);
            } catch (Exception ex) {
                p.add(path + "[" + i + "]", "expected [tick, value] or [tick, value, \"easing\"]");
                return null;
            }
        }
        for (int i = 1; i < tv.size(); i++) {
            if (tv.get(i)[0] < tv.get(i - 1)[0]) {
                p.add(path, "keyframe ticks must increase");
                return null;
            }
        }
        return Keyframes.of(tv, eas);
    }

    public static ReactionDef reactions(ResourceLocation id, JsonObject o, Problems p) {
        warnUnknown(o, Set.of("schema", "rules"), "", p);
        List<RuleDef> rules = new ArrayList<>();
        if (!o.has("rules") || !o.get("rules").isJsonArray()) {
            p.add("rules", "expected an array");
            return new ReactionDef(id, rules);
        }
        JsonArray arr = o.getAsJsonArray("rules");
        for (int i = 0; i < arr.size(); i++) {
            String path = "rules[" + i + "]";
            JsonObject r = arr.get(i).getAsJsonObject();
            warnUnknown(r, Set.of("on", "when", "effects", "priority", "exclusive"), path, p);
            String on = s(r, "on", "");
            if (!EVENTS.contains(on)) {
                p.add(path + ".on", "unknown event '" + on + "' (known: " + EVENTS + ")");
                continue;
            }
            Set<String> types = new HashSet<>();
            float min = Float.NEGATIVE_INFINITY, max = Float.POSITIVE_INFINITY;
            Boolean inside = null;
            if (r.has("when") && r.get("when").isJsonObject()) {
                JsonObject w = r.getAsJsonObject("when");
                if (w.has("damage_type")) {
                    JsonElement dt = w.get("damage_type");
                    if (dt.isJsonArray()) {
                        dt.getAsJsonArray().forEach(x -> types.add(x.getAsString()));
                    } else {
                        types.add(dt.getAsString());
                    }
                }
                if (w.has("strength") && w.get("strength").isJsonArray()) {
                    min = w.getAsJsonArray("strength").get(0).getAsFloat();
                    max = w.getAsJsonArray("strength").get(1).getAsFloat();
                }
                if (w.has("inside_viewer")) {
                    inside = w.get("inside_viewer").getAsBoolean();
                }
            }
            List<EffectDef> effects = new ArrayList<>();
            if (r.has("effects") && r.get("effects").isJsonArray()) {
                JsonArray ea = r.getAsJsonArray("effects");
                for (int j = 0; j < ea.size(); j++) {
                    EffectDef ef = effect(ea.get(j).getAsJsonObject(), path + ".effects[" + j + "]", p);
                    if (ef != null) {
                        effects.add(ef);
                    }
                }
            }
            rules.add(new RuleDef(on, types, min, max, false, inside, (int) f(r, "priority", 0, path, p),
                    r.has("exclusive") && r.get("exclusive").getAsBoolean(), effects));
        }
        rules.sort((a, b) -> Integer.compare(b.priority(), a.priority()));
        return new ReactionDef(id, rules);
    }

    private static EffectDef effect(JsonObject o, String path, Problems p) {
        String type = stripNs(s(o, "type", ""));
        if (!EFFECTS.contains(type)) {
            p.add(path + ".type", "unknown effect '" + type + "' (known: " + EFFECTS + ")");
            return null;
        }
        Map<String, Expr> num = new HashMap<>();
        Map<String, float[]> ranges = new HashMap<>();
        Map<String, String> str = new HashMap<>();
        for (var e : o.entrySet()) {
            String k = e.getKey();
            if (k.equals("type")) {
                continue;
            }
            JsonElement v = e.getValue();
            if (v.isJsonArray() && v.getAsJsonArray().size() == 2) {
                ranges.put(k, new float[]{v.getAsJsonArray().get(0).getAsFloat(), v.getAsJsonArray().get(1).getAsFloat()});
            } else if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber()) {
                num.put(k, Expr.constant(v.getAsDouble()));
            } else if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isBoolean()) {
                num.put(k, Expr.constant(v.getAsBoolean() ? 1 : 0));
            } else if (v.isJsonPrimitive()) {
                String sv = v.getAsString();
                boolean looksExpr = sv.contains("(") || sv.contains("*") || sv.contains("/") || Expr.VARIABLES.contains(sv);
                if (looksExpr && !sv.startsWith("#") && !sv.contains(":")) {
                    try {
                        num.put(k, Expr.parse(sv));
                    } catch (IllegalArgumentException ex) {
                        p.add(path + "." + k, ex.getMessage());
                    }
                } else {
                    str.put(k, sv);
                }
            }
        }
        return new EffectDef(type, num, ranges, str);
    }

    public static StyleDef style(ResourceLocation id, JsonObject o, Problems p) {
        warnUnknown(o, Set.of("schema", "name", "pattern", "animation", "reactions", "sounds", "card_color", "extends", "description",
                "exposure"), "", p);
        int card = 0xC9A13B;
        if (o.has("card_color")) {
            ColorSpec c = color(o.get("card_color"), "card_color", p);
            card = c.fixed();
        }
        return new StyleDef(id, s(o, "name", "style." + id.getNamespace() + "." + id.getPath()),
                rl(s(o, "pattern", null), "pattern", p), rl(s(o, "animation", null), "animation", p),
                rl(s(o, "reactions", null), "reactions", p), card, rl(s(o, "extends", null), "extends", p),
                Math.max(0.2f, Math.min(3f, f(o, "exposure", 1f, "", p))));
    }

    public static IdentityDef identity(ResourceLocation id, JsonObject o, Problems p) {
        warnUnknown(o, Set.of("schema", "name", "style_opacity", "base_opacity", "reveal", "layers", "edge", "weak_zone",
                "inner_shell", "reactions", "description", "rim_sharpen"), "", p);
        List<LayerDef> layers = new ArrayList<>();
        if (o.has("layers") && o.get("layers").isJsonArray()) {
            JsonArray arr = o.getAsJsonArray("layers");
            for (int i = 0; i < arr.size(); i++) {
                if (arr.get(i).isJsonObject()) {
                    LayerDef l = layer(arr.get(i).getAsJsonObject(), "layers[" + i + "]", p);
                    if (l != null) {
                        layers.add(l);
                    }
                }
            }
        }
        int revealCoord = 0, revealTicks = 0;
        boolean revealInvert = false;
        float revealScale = 1f;
        String ease = "ease_out_cubic";
        if (o.has("reveal") && o.get("reveal").isJsonObject()) {
            JsonObject r = o.getAsJsonObject("reveal");
            warnUnknown(r, Set.of("coord", "duration", "scale_from", "ease", "invert"), "reveal", p);
            revealInvert = r.has("invert") && r.get("invert").getAsBoolean();
            String c = stripNs(s(r, "coord", "height"));
            revealCoord = Math.max(0, COORDS.indexOf(c));
            if (!COORDS.contains(c)) {
                p.add("reveal.coord", "unknown coordinate '" + c + "' (known: " + COORDS + ")");
            }
            revealTicks = (int) Math.max(0, Math.min(200, f(r, "duration", 24, "reveal", p)));
            revealScale = Math.max(0.05f, Math.min(2f, f(r, "scale_from", 1f, "reveal", p)));
            ease = s(r, "ease", ease);
            if (!Easing.isKnown(ease)) {
                p.add("reveal.ease", "unknown easing '" + ease + "'");
                ease = "ease_out_cubic";
            }
        }
        EdgeDef edge = null;
        if (o.has("edge") && o.get("edge").isJsonObject()) {
            JsonObject e = o.getAsJsonObject("edge");
            warnUnknown(e, Set.of("color", "opacity", "ground", "emissive"), "edge", p);
            JsonElement ce = e.has("color") ? e.get("color") : new com.google.gson.JsonPrimitive("style");
            edge = new EdgeDef(color(ce, "edge.color", p),
                    Math.max(0, Math.min(2, f(e, "opacity", 0.8f, "edge", p))), Math.max(0, Math.min(2, f(e, "ground", 0.8f, "edge", p))),
                    f(e, "emissive", 1f, "edge", p));
        }
        float weak = 1f;
        if (o.has("weak_zone") && o.get("weak_zone").isJsonObject()) {
            weak = Math.max(1f, Math.min(4f, f(o.getAsJsonObject("weak_zone"), "flare", 1.6f, "weak_zone", p)));
        }
        float inner = 1f;
        if (o.has("inner_shell") && o.get("inner_shell").isJsonObject()) {
            inner = Math.max(0f, Math.min(2f, f(o.getAsJsonObject("inner_shell"), "opacity", 1f, "inner_shell", p)));
        }
        List<RuleDef> rules = new ArrayList<>();
        if (o.has("reactions") && o.get("reactions").isJsonArray()) {
            JsonObject wrap = new JsonObject();
            wrap.add("rules", o.get("reactions"));
            rules.addAll(reactions(id, wrap, p).rules());
        }
        return new IdentityDef(id, Math.max(0, Math.min(2, f(o, "style_opacity", 1f, "", p))),
                o.has("base_opacity") ? Math.max(0, Math.min(1, f(o, "base_opacity", 0f, "", p))) : -1f,
                revealCoord, revealTicks, revealScale, ease, layers, edge, weak, inner, rules, revealInvert,
                Math.max(0.5f, Math.min(4f, f(o, "rim_sharpen", 1f, "", p))));
    }
}
