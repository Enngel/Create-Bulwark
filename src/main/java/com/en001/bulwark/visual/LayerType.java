package com.en001.bulwark.visual;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public enum LayerType {
    FILL("fill", "plain", false, false, "alpha", VertexEffect.NONE),
    FRESNEL_RIM("fresnel_rim", "plain", false, false, "additive", VertexEffect.RIM),
    EDGE_GLOW("edge_glow", "plain", false, false, "additive", VertexEffect.RIM),
    HEX_LATTICE("hex_lattice", "hex_lattice", true, false, "additive", VertexEffect.NONE),
    TRI_LATTICE("tri_lattice", "tri_lattice", true, false, "additive", VertexEffect.NONE),
    VORONOI_CELLS("voronoi_cells", "voronoi_cells", true, false, "additive", VertexEffect.NONE),
    BRICK_PLATES("brick_plates", "brick_plates", true, false, "alpha", VertexEffect.NONE),
    GRID("grid", "grid", true, false, "additive", VertexEffect.NONE),
    DOTS("dots", "dots", true, false, "additive", VertexEffect.NONE),
    NOISE_FLOW("noise_flow", "noise_flow", false, false, "additive", VertexEffect.NONE),
    CAUSTICS("caustics", "caustics", false, false, "additive", VertexEffect.NONE),
    SCANLINE("scanline", "plain", false, false, "additive", VertexEffect.SCANLINE),
    RIPPLE_FIELD("ripple_field", "plain", false, false, "additive", VertexEffect.RIPPLE),
    HEAT_SHIMMER("heat_shimmer", "noise_flow", false, false, "additive", VertexEffect.HEAT),
    PANEL_OUTLINE("panel_outline", "grid", true, false, "additive", VertexEffect.NONE),
    SECTOR_TINT("sector_tint", "plain", false, false, "additive", VertexEffect.NONE),
    TEXTURE("texture", "plain", false, true, "alpha", VertexEffect.NONE),
    RIBS("ribs", "ribs", true, false, "additive", VertexEffect.NONE),
    BANDS("bands", "bands", true, false, "additive", VertexEffect.NONE),
    WEAVE("weave", "weave", true, false, "additive", VertexEffect.NONE),
    SPECULAR("specular", "plain", false, false, "additive", VertexEffect.SPECULAR),
    CIRCUIT("circuit", "circuit", true, false, "additive", VertexEffect.NONE),
    GLYPHS("glyphs", "glyphs", true, false, "additive", VertexEffect.NONE);

    public enum VertexEffect {
        NONE, RIM, SCANLINE, RIPPLE, HEAT, SPECULAR
    }

    private static final Map<String, LayerType> BY_ID = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(LayerType::id, Function.identity()));
    private static final Set<String> IDS = BY_ID.keySet();
    private static final Set<String> FINE_FAMILIES = Arrays.stream(values())
            .filter(LayerType::fine)
            .map(LayerType::textureFamily)
            .collect(Collectors.toUnmodifiableSet());

    private final String id;
    private final String textureFamily;
    private final boolean fine;
    private final boolean externalTexture;
    private final String defaultBlend;
    private final VertexEffect vertexEffect;

    LayerType(String id, String textureFamily, boolean fine, boolean externalTexture, String defaultBlend,
              VertexEffect vertexEffect) {
        this.id = id;
        this.textureFamily = textureFamily;
        this.fine = fine;
        this.externalTexture = externalTexture;
        this.defaultBlend = defaultBlend;
        this.vertexEffect = vertexEffect;
    }

    public String id() {
        return id;
    }

    public String textureFamily() {
        return textureFamily;
    }

    public boolean fine() {
        return fine;
    }

    public boolean externalTexture() {
        return externalTexture;
    }

    public String defaultBlend() {
        return defaultBlend;
    }

    public VertexEffect vertexEffect() {
        return vertexEffect;
    }

    public static LayerType byId(String id) {
        return BY_ID.get(id);
    }

    public static Set<String> ids() {
        return IDS;
    }

    public static boolean isFineFamily(String family) {
        return FINE_FAMILIES.contains(family);
    }
}
