package com.en001.bulwark.client.visual;

import com.en001.bulwark.visual.Expr;
import com.en001.bulwark.visual.VisualDefs;

import java.util.List;
import java.util.Map;

final class BuiltIn {
    private BuiltIn() {
    }

    static final VisualDefs.PatternDef PATTERN = new VisualDefs.PatternDef(VisualRegistry.FALLBACK, 0.16f,
            List.of(new VisualDefs.LayerDef("fresnel_rim", "rim", new VisualDefs.ColorSpec(0x7FD8F5, null), Expr.constant(0.8),
                    0.8f, true, 0, 0, 0, 0, 1, null, null, Map.of("power", 2.5f))), Map.of(), List.of(), 0f);
    static final VisualDefs.AnimationDef ANIMATION = new VisualDefs.AnimationDef(VisualRegistry.FALLBACK, 6, Map.of());
    static final VisualDefs.ReactionDef REACTIONS = new VisualDefs.ReactionDef(VisualRegistry.FALLBACK, List.of());
    static final VisualDefs.StyleDef STYLE = new VisualDefs.StyleDef(VisualRegistry.FALLBACK, "style.create_bulwark.riveted_bulkhead",
            VisualRegistry.FALLBACK, VisualRegistry.FALLBACK, VisualRegistry.FALLBACK, 0xC9A13B, null, 1f);
}
