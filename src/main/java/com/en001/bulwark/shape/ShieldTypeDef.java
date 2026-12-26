package com.en001.bulwark.shape;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public record ShieldTypeDef(String id, int order, ShapeKind ground, ShapeKind ship, String coverage,
                            double capAngle, double height, double inner, double maxRadius, double pad,
                            double integrity, double regen, double sustain, double heat, double spool,
                            Map<String, Double> resist, ShapeSpec.Zone weakZone, double weakMul,
                            double porousMaxDamage, double spill, String style, String aim,
                            double deflectCos, boolean enabled, String fallback, java.util.List<Perk> perks) {
    public static final String REBOUND = "create_bulwark:rebound";
    public static final List<String> PLAYABLE = List.of("create_bulwark:dome", "create_bulwark:bubble",
            "create_bulwark:hull_skin");
    public static final List<String> BUILT_IN_PERKS = List.of(
            "create_bulwark:rim_bracing", "create_bulwark:blast_skirt", "create_bulwark:sentry_light", "create_bulwark:hearth",
            "create_bulwark:second_dawn",
            REBOUND, "create_bulwark:thermal_lining", "create_bulwark:elastic_shell", "create_bulwark:resonant_memory",
            "create_bulwark:feather_field",
            "create_bulwark:blast_baffles", "create_bulwark:ram_plating", "create_bulwark:slipstream", "create_bulwark:dock_crew",
            "create_bulwark:silent_running");

    public record Perk(String id, double cost, Map<String, Double> resist, Map<ShapeSpec.Zone, Double> zones,
                       PerkAbility ability, Map<String, Double> params) {
        public Perk(String id, double cost, Map<String, Double> resist, Map<ShapeSpec.Zone, Double> zones) {
            this(id, cost, resist, zones, REBOUND.equals(id) ? PerkAbility.REBOUND : PerkAbility.NONE, Map.of());
        }

        public Perk(String id, double cost, Map<String, Double> resist) {
            this(id, cost, resist, Map.of());
        }

        public boolean reflects() {
            return ability == PerkAbility.REBOUND && cost > 0;
        }

        public double param(String name, double otherwise) {
            return params.getOrDefault(name, otherwise);
        }

        public double resistFor(String damageType) {
            return resist.getOrDefault(damageType, 1.0);
        }

        public double zoneFor(ShapeSpec.Zone zone) {
            return zone == null ? 1.0 : zones.getOrDefault(zone, 1.0);
        }

        public double pulseFor(double damage, double multiplier) {
            return multiplier >= 1.0 || damage <= 0 ? 0.0 : cost * damage * (1.0 - multiplier);
        }

        public static double paidMultiplier(double multiplier, double pulse, double paid) {
            if (multiplier >= 1.0 || pulse <= 0) {
                return multiplier;
            }
            return 1.0 - (1.0 - multiplier) * Math.max(0.0, Math.min(1.0, paid / pulse));
        }
    }

    public Perk perk(String id) {
        for (Perk p : perks) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        return null;
    }

    public double resistFor(String damageType) {
        return resist.getOrDefault(damageType, 1.0);
    }

    public double zoneMultiplier(ShapeSpec.Zone zone) {
        return weakZone != null && zone == weakZone ? weakMul : 1.0;
    }

    public boolean porous() {
        return porousMaxDamage > 0;
    }

    public boolean layered() {
        return spill > 0;
    }

    public String langKey() {
        return "shield_type." + id.replace(':', '.');
    }

    public static ShieldTypeDef parse(String id, JsonObject o) {
        JsonObject shape = obj(o, "shape");
        JsonObject mods = obj(o, "modifiers");
        Map<String, Double> resist = new HashMap<>();
        JsonObject r = obj(o, "resist");
        for (Map.Entry<String, JsonElement> e : r.entrySet()) {
            double v = e.getValue().getAsDouble();
            if (!(v >= 0 && v <= 10)) {
                throw new IllegalArgumentException("resist." + e.getKey() + " must be within 0..10");
            }
            resist.put(e.getKey(), v);
        }
        JsonObject weak = obj(o, "weak_zone");
        String zoneName = str(weak, "zone", "none");
        ShapeSpec.Zone zone = "none".equals(zoneName) ? null : ShapeSpec.Zone.valueOf(zoneName.toUpperCase(Locale.ROOT));
        ShapeKind ground = kindOrNone(str(shape, "ground", "dome"));
        ShapeKind ship = kindOrNone(str(shape, "ship", ground == null ? "none" : ground.id()));
        if (ground == null && ship == null) {
            throw new IllegalArgumentException("shape: ground and ship cannot both be none");
        }
        double deflectAngle = num(o, "deflect_angle", 90, 0, 90);
        java.util.List<Perk> perks = new java.util.ArrayList<>();
        if (o.has("perks") && o.get("perks").isJsonArray()) {
            for (JsonElement pe : o.getAsJsonArray("perks")) {
                JsonObject po = pe.getAsJsonObject();
                String pid = str(po, "id", "");
                if (pid.isEmpty()) {
                    throw new IllegalArgumentException("perks: every perk needs an id");
                }
                Map<String, Double> pr = new HashMap<>();
                for (Map.Entry<String, JsonElement> e : obj(po, "resist").entrySet()) {
                    double v = e.getValue().getAsDouble();
                    if (!(v >= 0 && v <= 10)) {
                        throw new IllegalArgumentException("perk " + pid + " resist." + e.getKey() + " must be within 0..10");
                    }
                    pr.put(e.getKey(), v);
                }
                Map<ShapeSpec.Zone, Double> zones = new HashMap<>();
                for (Map.Entry<String, JsonElement> e : obj(po, "zone_multiplier").entrySet()) {
                    double v = e.getValue().getAsDouble();
                    if (!(v >= 0 && v <= 10)) {
                        throw new IllegalArgumentException("perk " + pid + " zone_multiplier." + e.getKey() + " must be within 0..10");
                    }
                    zones.put(ShapeSpec.Zone.valueOf(e.getKey().toUpperCase(Locale.ROOT)), v);
                }
                double cost = num(po, "cost", REBOUND.equals(pid) ? 1 : 0, 0, 10);
                PerkAbility ability = REBOUND.equals(pid) ? PerkAbility.REBOUND : PerkAbility.NONE;
                if (po.has("ability")) {
                    try {
                        ability = PerkAbility.parse(po.get("ability").getAsString());
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException("perk " + pid + ": " + e.getMessage());
                    }
                }
                Map<String, Double> params = new HashMap<>();
                for (Map.Entry<String, JsonElement> e : obj(po, "params").entrySet()) {
                    double v = e.getValue().getAsDouble();
                    if (!(v >= 0 && v <= 1.0e6)) {
                        throw new IllegalArgumentException("perk " + pid + " params." + e.getKey() + " must be within 0..1000000");
                    }
                    params.put(e.getKey(), v);
                }
                perks.add(new Perk(pid, cost, Map.copyOf(pr), Map.copyOf(zones), ability, Map.copyOf(params)));
            }
        }
        double legacyReflectCost = num(obj(o, "reflect"), "cost", 0, 0, 10);
        if (legacyReflectCost > 0 && perks.stream().noneMatch(p -> REBOUND.equals(p.id()))) {
            perks.add(new Perk(REBOUND, legacyReflectCost, Map.of()));
        }
        return new ShieldTypeDef(id, o.has("order") ? o.get("order").getAsInt() : 100, ground, ship,
                str(o, "coverage", "full"),
                Math.toRadians(num(shape, "cap_angle", 60, 5, 180)),
                num(shape, "height", 0.6, 0.05, 4),
                num(shape, "inner", 0, 0, 0.95),
                num(shape, "max_radius", 0, 0, 256),
                num(shape, "pad", 0, 0, 16),
                num(mods, "integrity", 1, 0.05, 10), num(mods, "regen", 1, 0, 10), num(mods, "sustain", 1, 0, 10),
                num(mods, "heat", 1, 0, 10), num(mods, "spool", 1, 0.1, 10),
                Map.copyOf(resist), zone, num(weak, "multiplier", 1, 1, 10),
                num(obj(o, "porous"), "max_damage", 0, 0, 1e6),
                num(obj(o, "layers"), "spill", 0, 0, 1),
                str(o, "style", ""), aim(str(shape, "aim", "lens")),
                deflectAngle < 90 ? Math.cos(Math.toRadians(deflectAngle)) : 0,
                !o.has("enabled") || o.get("enabled").getAsBoolean(), str(o, "fallback", ""), java.util.List.copyOf(perks));
    }

    private static String aim(String s) {
        String a = s.trim().toLowerCase(Locale.ROOT);
        if (!a.equals("lens") && !a.equals("up") && !a.equals("down")) {
            throw new IllegalArgumentException("shape.aim must be lens, up or down");
        }
        return a;
    }

    public double[] aimVector(double[] lensFacing) {
        return switch (aim) {
            case "up" -> new double[]{0, 1, 0};
            case "down" -> new double[]{0, -1, 0};
            default -> lensFacing;
        };
    }

    private static ShapeKind kindOrNone(String s) {
        return "none".equals(s.trim()) ? null : ShapeKind.parse(s);
    }

    public ShapeKind kind(boolean onShip) {
        return onShip ? ship : ground;
    }

    public String onlyOn() {
        return ship == null ? "ground" : ground == null ? "ship" : "";
    }

    private static JsonObject obj(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : new JsonObject();
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) ? o.get(key).getAsString() : def;
    }

    private static double num(JsonObject o, String key, double def, double min, double max) {
        if (!o.has(key)) {
            return def;
        }
        double v = o.get(key).getAsDouble();
        if (!(v >= min && v <= max)) {
            throw new IllegalArgumentException(key + " = " + v + " is outside " + min + ".." + max);
        }
        return v;
    }
}
