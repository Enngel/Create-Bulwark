package com.en001.bulwark.client.visual;

import com.en001.bulwark.Bulwark;
import com.en001.bulwark.client.BulwarkClientConfig;
import com.en001.bulwark.visual.VisualDefs;
import com.en001.bulwark.visual.VisualDefs.AnimationDef;
import com.en001.bulwark.visual.VisualDefs.PatternDef;
import com.en001.bulwark.visual.VisualDefs.ReactionDef;
import com.en001.bulwark.visual.VisualDefs.StyleDef;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class VisualRegistry extends SimplePreparableReloadListener<VisualRegistry.Loaded> {
    public static final VisualRegistry INSTANCE = new VisualRegistry();
    public static final ResourceLocation FALLBACK = ResourceLocation.parse(com.en001.bulwark.visual.StyleIds.FALLBACK);

    public record Loaded(Map<ResourceLocation, PatternDef> patterns, Map<ResourceLocation, AnimationDef> animations,
                         Map<ResourceLocation, ReactionDef> reactions, Map<ResourceLocation, StyleDef> styles,
                         Map<ResourceLocation, VisualDefs.IdentityDef> identities, List<String> problems) {
    }

    public static final ResourceLocation DEFAULT_IDENTITY = ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "default");
    public static final ResourceLocation NO_TYPE_IDENTITY = ResourceLocation.fromNamespaceAndPath(Bulwark.MOD_ID, "none");

    public record Resolved(StyleDef style, PatternDef pattern, AnimationDef animation, ReactionDef reactions) {
    }

    private volatile Loaded loaded = new Loaded(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), List.of());
    private final Map<ResourceLocation, Resolved> cache = new HashMap<>();
    private int generation;

    private VisualRegistry() {
    }

    public int generation() {
        return generation;
    }

    public List<String> problems() {
        return loaded.problems();
    }

    public List<ResourceLocation> styleIds() {
        return new ArrayList<>(new TreeMap<>(loaded.styles()).keySet());
    }

    public StyleDef styleDef(ResourceLocation id) {
        return loaded.styles().get(id);
    }

    public VisualDefs.IdentityDef identity(String typeId) {
        if (typeId == null || typeId.isEmpty()) {
            return loaded.identities().get(NO_TYPE_IDENTITY);
        }
        ResourceLocation id = ResourceLocation.tryParse(typeId);
        Map<ResourceLocation, VisualDefs.IdentityDef> m = loaded.identities();
        VisualDefs.IdentityDef d = id == null ? null : m.get(id);
        return d != null ? d : m.get(DEFAULT_IDENTITY);
    }

    public int identityCount() {
        return loaded.identities().size();
    }

    public synchronized Resolved resolve(String styleId) {
        styleId = com.en001.bulwark.visual.StyleIds.canonical(styleId);
        ResourceLocation id = styleId == null || styleId.isEmpty() ? null : ResourceLocation.tryParse(styleId);
        if (id == null || !loaded.styles().containsKey(id)) {
            id = ResourceLocation.tryParse(com.en001.bulwark.visual.StyleIds.canonical(
                    BulwarkClientConfig.s(BulwarkClientConfig.DEFAULT_STYLE, FALLBACK.toString())));
        }
        if (id == null || !loaded.styles().containsKey(id)) {
            id = FALLBACK;
        }
        return cache.computeIfAbsent(id, this::build);
    }

    private Resolved build(ResourceLocation id) {
        StyleDef s = loaded.styles().get(id);
        ResourceLocation pat = null, anim = null, rea = null;
        int guard = 0;
        for (StyleDef cur = s; cur != null && guard++ < 8; cur = cur.parent() == null ? null : loaded.styles().get(cur.parent())) {
            if (pat == null) pat = cur.pattern();
            if (anim == null) anim = cur.animation();
            if (rea == null) rea = cur.reactions();
        }
        PatternDef p = pat == null ? null : loaded.patterns().get(pat);
        if (p == null) {
            p = loaded.patterns().getOrDefault(FALLBACK, BuiltIn.PATTERN);
        }
        AnimationDef a = anim == null ? null : loaded.animations().get(anim);
        if (a == null) {
            a = loaded.animations().getOrDefault(FALLBACK, BuiltIn.ANIMATION);
        }
        ReactionDef r = rea == null ? null : loaded.reactions().get(rea);
        if (r == null) {
            r = loaded.reactions().getOrDefault(FALLBACK, BuiltIn.REACTIONS);
        }
        return new Resolved(s != null ? s : BuiltIn.STYLE, p, a, r);
    }

    @Override
    protected Loaded prepare(ResourceManager rm, ProfilerFiller profiler) {
        VisualDefs.Problems problems = new VisualDefs.Problems();
        Map<ResourceLocation, PatternDef> patterns = new HashMap<>();
        Map<ResourceLocation, AnimationDef> animations = new HashMap<>();
        Map<ResourceLocation, ReactionDef> reactions = new HashMap<>();
        Map<ResourceLocation, StyleDef> styles = new HashMap<>();
        Map<ResourceLocation, VisualDefs.IdentityDef> identities = new HashMap<>();
        load(rm, "identity", problems, (id, o) -> identities.put(id, VisualDefs.identity(id, o, problems)));
        load(rm, "pattern", problems, (id, o) -> patterns.put(id, VisualDefs.pattern(id, o, problems)));
        load(rm, "animation", problems, (id, o) -> animations.put(id, VisualDefs.animation(id, o, problems)));
        load(rm, "reaction", problems, (id, o) -> reactions.put(id, VisualDefs.reactions(id, o, problems)));
        load(rm, "style", problems, (id, o) -> styles.put(id, VisualDefs.style(id, o, problems)));
        for (StyleDef s : styles.values()) {
            problems.file("assets/" + s.id().getNamespace() + "/create_bulwark/style/" + s.id().getPath() + ".json");
            if (s.pattern() != null && !patterns.containsKey(s.pattern())) problems.add("pattern", "no pattern '" + s.pattern() + "' (falls back)");
            if (s.animation() != null && !animations.containsKey(s.animation())) problems.add("animation", "no animation '" + s.animation() + "' (falls back)");
            if (s.reactions() != null && !reactions.containsKey(s.reactions())) problems.add("reactions", "no reaction set '" + s.reactions() + "' (falls back)");
            if (s.parent() != null && !styles.containsKey(s.parent())) problems.add("extends", "no style '" + s.parent() + "'");
        }
        return new Loaded(patterns, animations, reactions, styles, identities, problems.list);
    }

    private interface Sink {
        void accept(ResourceLocation id, JsonObject o);
    }

    private static void load(ResourceManager rm, String kind, VisualDefs.Problems problems, Sink sink) {
        String prefix = "create_bulwark/" + kind;
        for (Map.Entry<ResourceLocation, Resource> e : rm.listResources(prefix, rl -> rl.getPath().endsWith(".json")).entrySet()) {
            ResourceLocation file = e.getKey();
            String path = file.getPath().substring(prefix.length() + 1, file.getPath().length() - 5);
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(file.getNamespace(), path);
            problems.file("assets/" + file.getNamespace() + "/" + file.getPath());
            try (Reader r = e.getValue().openAsReader()) {
                sink.accept(id, JsonParser.parseReader(r).getAsJsonObject());
            } catch (Exception ex) {
                problems.add("$", "invalid JSON: " + ex.getMessage());
            }
        }
    }

    @Override
    protected void apply(Loaded l, ResourceManager rm, ProfilerFiller profiler) {
        synchronized (this) {
            loaded = l;
            cache.clear();
            generation++;
        }
        ProceduralTextures.clear();
        Bulwark.LOG.info("[Bulwark] Loaded looks: {} styles, {} patterns, {} animations, {} reaction sets, {} type identities ({} problem(s))",
                l.styles().size(), l.patterns().size(), l.animations().size(), l.reactions().size(), l.identities().size(),
                l.problems().size());
        for (String p : l.problems()) {
            Bulwark.LOG.warn("[Bulwark] {}", p);
        }
        if (!l.problems().isEmpty()) {
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                SystemToast.add(mc.getToasts(), SystemToast.SystemToastId.PACK_LOAD_FAILURE,
                        Component.translatable("create_bulwark.looks.problems_title", l.problems().size()),
                        Component.literal(l.problems().get(0)));
                if (mc.player != null) {
                    for (int i = 0; i < Math.min(5, l.problems().size()); i++) {
                        mc.player.displayClientMessage(Component.literal("[Bulwark] " + l.problems().get(i)), false);
                    }
                }
            });
        }
    }
}
