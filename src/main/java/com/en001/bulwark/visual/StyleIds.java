package com.en001.bulwark.visual;

import java.util.List;
import java.util.Map;

public final class StyleIds {
    public static final String NS = "create_bulwark";

    public static final List<String> BUILT_IN = List.of(NS + ":kinetic_barrier", NS + ":glass_bubble",
            NS + ":deflector_screen", NS + ":riveted_bulkhead");

    public static final String FALLBACK = NS + ":riveted_bulkhead";

    public static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry(NS + ":brass_lattice", NS + ":riveted_bulkhead"),
            Map.entry(NS + ":void_layers", NS + ":riveted_bulkhead"),
            Map.entry(NS + ":holtzmann", NS + ":kinetic_barrier"),
            Map.entry(NS + ":storm_cage", NS + ":kinetic_barrier"),
            Map.entry(NS + ":neon_grid", NS + ":kinetic_barrier"),
            Map.entry(NS + ":aegis_hex", NS + ":deflector_screen"),
            Map.entry(NS + ":ghost", NS + ":deflector_screen"),
            Map.entry(NS + ":event_horizon", NS + ":deflector_screen"),
            Map.entry(NS + ":tesseract_lattice", NS + ":deflector_screen"),
            Map.entry(NS + ":plasma_bubble", NS + ":glass_bubble"),
            Map.entry(NS + ":ripple_gate", NS + ":glass_bubble"),
            Map.entry(NS + ":glyph_ring", NS + ":glass_bubble"));

    private StyleIds() {
    }

    public static String canonical(String id) {
        if (id == null || id.isEmpty()) {
            return id;
        }
        String to = ALIASES.get(id.indexOf(':') < 0 ? NS + ":" + id : id);
        return to != null ? to : id;
    }
}
