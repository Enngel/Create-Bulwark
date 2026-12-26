import copy
import json
import os
import sys

NS = "create_bulwark"
ROOT = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
n = 0


def put(kind, name, obj):
    global n
    path = os.path.join(ROOT, "assets", NS, "create_bulwark", kind, name + ".json")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    obj = dict({"$schema": "../../../../../../../docs/schema/%s.schema.json" % kind, "schema": 1}, **obj)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")
    n += 1


def L(t, **kw):
    d = {"type": "%s:%s" % (NS, t)}
    d.update(kw)
    return d


INTEGRITY = [[1.0, "#5FD3FF"], [0.5, "#F2C14E"], [0.25, "#FF7A2F"], [0.0, "#FF2D2D"]]

PATTERNS = {
    "riveted_bulkhead": {"base_opacity": 0.14, "layers": [
        L("brick_plates", color="#879398", cell_size=1.9, line_width=0.066, opacity=0.42, blend="alpha", emissive=0.31),
        L("fresnel_rim", color="#BB9663", power=4.4, opacity=0.40),
        L("grid", id="damage", color="integrity", cell_size=0.95, line_width=0.052,
          opacity="max(0, 0.5 - integrity_pct) * 0.75", visible_when="integrity_pct < 0.5"),
    ], "ramps": {"integrity": INTEGRITY}},
    "glass_bubble": {"base_opacity": 0.075, "layers": [
        L("fresnel_rim", color="#E2F2F5", power=5.5, opacity=0.60),
        L("caustics", color="#9EBCC4", cell_size=3.4, opacity=0.085, scroll=[0.009, 0.007]),
    ]},
}

PATTERNS.update({
    "deflector_screen": {"base_opacity": 0.015, "layers": [
        L("fresnel_rim", id="sheen", color="#86BCFF", power=3.6, opacity=0.24, emissive=0.75),
        L("fresnel_rim", id="edge", color="#D8ECFF", power=8.0, opacity=0.33),
        L("hex_lattice", id="cells", color="#A9D3FF", cell_size=1.15, line_width=0.082, opacity=0.85, hit_only=1, emissive=1.0),
        L("caustics", id="shimmer", color="#86BCFF", cell_size=4.0, opacity=0.04, scroll=[0.01, 0.006]),
    ]},
    "kinetic_barrier": {"base_opacity": 0.08, "layers": [
        L("fill", id="film", color="#355D82", blend="alpha", opacity=0.085, emissive=0.6),
        L("bands", id="flow", color="#82AFCA", mapping="axial", count=1, cell_size=0.72, line_width=0.06, opacity=0.19,
          scroll=[0, -0.42]),
        L("noise_flow", id="streaks", color="#7AABC3", cell_size=2.2, octaves=2, opacity=0.085, scroll=[0.13, 0.035]),
        L("fresnel_rim", id="rim", color="#A9D4FF", power=3.8, opacity=0.37),
    ], "lod": [{"distance": 64, "drop": ["streaks"]}]},
})

BASE_ANIM = {"crossfade": 6, "states": {
    "spool_up": {"duration": 30, "tracks": {"opacity": [[0, 0.0], [20, 1.3, "ease_out_back"], [30, 1.0]],
                                            "scale": [[0, 0.6], [30, 1.0, "ease_out_cubic"]]},
                 "events": [{"at": 26, "particles": "minecraft:electric_spark", "count": 30, "where": "surface_random"}]},
    "idle": {"loop": True, "duration": 80, "tracks": {
        "emissive": [[0, 0.92], [40, 1.12, "ease_in_out_sine"], [80, 0.92]],
        "noise_amplitude": [[0, 0.008], [20, 0.022, "ease_in_out_sine"], [40, 0.008],
                            [60, 0.022, "ease_in_out_sine"], [80, 0.008]]}},
    "strained": {"loop": True, "duration": 40, "tracks": {
        "opacity": [[0, 1.0], [5, 0.88, "ease_out_cubic"], [8, 1.0, "ease_out_cubic"],
                    [28, 0.82, "ease_out_cubic"], [34, 1.0, "ease_out_cubic"], [40, 1.0]],
        "emissive": [[0, 1.0], [10, 1.18, "ease_in_out_sine"], [20, 0.94, "ease_in_out_sine"],
                     [30, 1.16, "ease_in_out_sine"], [40, 1.0]],
        "noise_amplitude": [[0, 0.025], [20, 0.075, "ease_in_out_sine"], [40, 0.025]]}},
    "critical": {"loop": True, "duration": 40, "tracks": {
        "opacity": [[0, 1.0], [2, 1.06, "ease_out_cubic"], [5, 0.9, "ease_in_out_sine"], [8, 1.04, "ease_out_cubic"],
                    [13, 0.86, "ease_in_out_sine"], [40, 0.92, "ease_in_out_sine"]],
        "emissive": [[0, 0.92], [2, 1.5, "ease_out_cubic"], [5, 1.0, "ease_in_out_sine"], [8, 1.32, "ease_out_cubic"],
                     [13, 0.9, "ease_in_out_sine"], [40, 0.92]],
        "noise_amplitude": [[0, 0.05], [2, 0.12, "ease_out_cubic"], [9, 0.07, "ease_in_out_sine"], [40, 0.05]]},
        "events": [{"at": 0, "sound": "@critical", "volume": 0.7},
                   {"at": 2, "particles": "minecraft:electric_spark", "count": 5, "where": "surface_random"}]},
    "collapse": {"duration": 24, "tracks": {"opacity": [[0, 1.6], [24, 0.0, "ease_in_expo"]],
                                            "noise_amplitude": [[0, 0.0], [10, 0.6]], "scale": [[0, 1.0], [24, 1.08, "ease_out_quad"]]}},
    "cold_start": {"duration": 120, "tracks": {"sweep": [[0, 0.0], [120, 1.0]],
                                                 "opacity": [[0, 0.22], [28, 0.52, "ease_out_cubic"], [120, 1.0, "ease_in_out_sine"]],
                                                 "emissive": [[0, 0.42], [64, 0.72, "ease_in_out_sine"], [120, 1.0]],
                                                 "noise_amplitude": [[0, 0.014], [120, 0.01]]}},
    "shutdown": {"duration": 18, "tracks": {
        "opacity": [[0, 1.0], [18, 0.0, "ease_in_cubic"]],
        "scale": [[0, 1.0], [18, 0.94, "ease_in_cubic"]],
        "noise_amplitude": [[0, 0.02], [5, 0.08, "ease_out_cubic"], [18, 0.0]]}},
    "standby": {"loop": True, "duration": 120, "tracks": {
        "opacity": [[0, 0.12], [60, 0.2, "ease_in_out_sine"], [120, 0.12]],
        "emissive": [[0, 0.55], [60, 0.72, "ease_in_out_sine"], [120, 0.55]],
        "noise_amplitude": [[0, 0.006], [60, 0.012, "ease_in_out_sine"], [120, 0.006]]}},
}}


def anim(**over):
    a = copy.deepcopy(BASE_ANIM)
    for state, tl in over.items():
        if tl is None:
            a["states"].pop(state, None)
        else:
            a["states"][state] = tl
    return a


ANIMS = {
    "riveted_bulkhead": anim(spool_up={"duration": 30, "tracks": {"scale": [[0, 1.15], [30, 1.0, "ease_out_bounce"]],
                                                                  "opacity": [[0, 0.0], [10, 1.0]]}}),
    "glass_bubble": anim(idle={"loop": True, "duration": 100,
                               "tracks": {"scale": [[0, 1.0], [50, 1.015, "ease_in_out_sine"], [100, 1.0]],
                                          "noise_amplitude": [[0, 0.01], [50, 0.04, "ease_in_out_sine"], [100, 0.01]]}}),
    "deflector_screen": anim(
        idle={"loop": True, "duration": 160,
              "tracks": {"emissive": [[0, 0.9], [80, 1.05, "ease_in_out_sine"], [160, 0.9]],
                         "noise_amplitude": [[0, 0.004], [160, 0.004]]}}),
    "kinetic_barrier": anim(
        strained={"loop": True, "duration": 40, "tracks": {
            "layer:film.opacity": [[0, 1.0], [12, 0.7, "ease_in_out_sine"], [26, 0.9, "ease_in_out_sine"], [40, 1.0]],
            "emissive": [[0, 1.0], [20, 1.12, "ease_in_out_sine"], [40, 1.0]],
            "noise_amplitude": [[0, 0.02], [20, 0.05, "ease_in_out_sine"], [40, 0.02]]}}),
}


def reactions(light, heavy, extra=()):
    rules = [
        {"on": "hit", "when": {"damage_type": [NS + ":kinetic", NS + ":impact"], "strength": [0, 50]},
         "effects": [{"type": "ripple", "radius": 2.2, "speed": 5.5, "thickness": 0.28, "color": light, "duration": 14},
                     {"type": "hex_flash", "radius": 0.78, "color": light, "duration": 5, "intensity": 0.68},
                     {"type": "particles", "particle": "minecraft:crit", "count": 2, "spread": 0.45},
                     {"type": "sound", "sound": "@impact_kinetic", "volume": [0.45, 0.65], "pitch": [0.9, 1.15]}]},
        {"on": "hit", "when": {"damage_type": NS + ":piercing"}, "priority": 8,
         "effects": [{"type": "hex_flash", "radius": 0.45, "color": "#FFFFFF", "duration": 4, "intensity": 1.8},
                     {"type": "ripple", "radius": 1.6, "speed": 11, "thickness": 0.2, "color": light, "duration": 8},
                     {"type": "scorch", "radius": 0.6, "duration": 90, "color": "#FFE7B0", "intensity": 0.6},
                     {"type": "sound", "sound": "@impact_piercing", "volume": [0.5, 0.7], "pitch": [0.95, 1.2]}]},
        {"on": "hit", "when": {"damage_type": NS + ":shrapnel"}, "priority": 8,
         "effects": [{"type": "pepper", "count": 12, "radius": 1.9, "size": 0.45, "color": light, "duration": 6, "intensity": 1.5},
                     {"type": "ripple", "radius": 2.2, "speed": 7, "thickness": 0.3, "color": light, "duration": 10,
                      "intensity": 0.6},
                     {"type": "sound", "sound": "@impact_shrapnel", "volume": [0.5, 0.7], "pitch": [0.9, 1.1]}]},
        {"on": "hit", "when": {"damage_type": NS + ":thermal"}, "priority": 8,
         "effects": [{"type": "scorch", "radius": 1.3, "duration": 126, "color": "#FF8037", "intensity": 0.72},
                     {"type": "heat_glow", "radius": 1.6, "color": "#FF622C", "decay": 48},
                     {"type": "sound", "sound": "@impact_thermal", "volume": [0.5, 0.7], "pitch": [0.9, 1.1]}]},
        {"on": "hit", "when": {"damage_type": NS + ":energy"}, "priority": 8,
         "effects": [{"type": "crawl", "count": 6, "length": 5.2, "duration": 17, "size": 0.47, "color": "#99DAFF", "intensity": 1.36},
                     {"type": "spark_arcs", "count": 4, "length": 1.15},
                     {"type": "sound", "sound": "@impact_energy", "volume": [0.5, 0.7], "pitch": [0.9, 1.15]}]},
        {"on": "hit", "when": {"damage_type": NS + ":explosive"}, "priority": 10,
         "effects": [{"type": "ripple", "radius": "clamp(strength * 0.05, 3, 12)", "speed": 12.0, "thickness": 0.9,
                      "color": "#FFB347", "duration": 22},
                     {"type": "dent", "radius": 3.0, "depth": "clamp(strength * 0.003, 0.1, 0.45)", "duration": 20},
                     {"type": "particles", "particle": "minecraft:large_smoke", "count": 10, "spread": 1.5},
                     {"type": "camera_shake", "inside_only": True, "intensity": 0.6, "duration": 10},
                     {"type": "sound", "sound": "@impact_explosive", "volume": 1.0, "pitch": [0.85, 1.0], "max_distance": 28},
                     {"type": "sound", "sound": "@boom_far", "volume": 1.4, "pitch": [0.85, 1.0], "min_distance": 28}]},
        {"on": "hit", "when": {"strength": [50, 1000000]}, "priority": 5,
         "effects": [{"type": "ripple", "radius": "clamp(strength * 0.04, 2, 10)", "speed": 10.0, "thickness": 0.6,
                      "color": heavy, "duration": 20},
                     {"type": "hex_flash", "radius": 2.5, "color": "#FFFFFF", "duration": 6},
                     {"type": "spark_arcs", "count": 10, "length": 1.5},
                     {"type": "camera_shake", "inside_only": True, "intensity": "min(strength / 400, 1)", "duration": 8},
                     {"type": "sound", "sound": "@crackle_near", "volume": 0.8, "pitch": [0.9, 1.1], "max_distance": 20}]},
        {"on": "overflow", "effects": [{"type": "hex_flash", "radius": 3.0, "color": "#FF2D2D", "duration": 10},
                                       {"type": "spark_arcs", "count": 16, "length": 2.0}]},
        {"on": "layer_lost", "effects": [{"type": "hex_flash", "radius": 2.5, "color": "#FFFFFF", "duration": 6, "intensity": 0.8},
                                         {"type": "spark_arcs", "count": 20, "length": 2.5}]},
        {"on": "friendly_pass", "effects": [{"type": "ripple", "radius": 0.8, "speed": 3.0, "color": "#9BF5A0",
                                             "duration": 8, "intensity": 0.4}]},
        {"on": "collapse", "effects": [{"type": "shatter", "fragments": 140},
                                       {"type": "color_override", "color": "#FF2D2D", "duration": 10},
                                       {"type": "camera_shake", "inside_only": True, "intensity": 0.8, "duration": 14}]},
        {"on": "online", "effects": [{"type": "coord_wave", "coord": "height", "duration": 24, "width": 0.15,
                                      "color": light, "intensity": 0.68},
                                     {"type": "light_flash", "intensity": 0.55, "duration": 6}]},
        {"on": "recharge_start", "effects": [{"type": "sound", "sound": "@recharge_start", "volume": 0.5}]},
        {"on": "recharge_full", "effects": [{"type": "sound", "sound": "@recharge_full", "volume": 0.55}]},
        {"on": "sustained_pressure", "effects": [
            {"type": "scorch", "radius": 2.45, "duration": 49, "color": heavy, "intensity": 0.85}]},
        {"on": "deflect", "effects": [
            {"type": "streak", "particle": "minecraft:electric_spark", "length": 2.4, "count": 4}]},
        {"on": "type_change", "effects": [{"type": "sound", "sound": "@type_change", "volume": 0.8},
                                          {"type": "ripple", "radius": 10, "speed": 10, "thickness": 0.8, "color": light,
                                           "duration": 16, "intensity": 0.6}]},
        {"on": "overheat", "effects": [{"type": "sound", "sound": "@overheat", "volume": 0.7},
                                       {"type": "ripple", "radius": 12, "speed": 6, "thickness": 1.2, "color": "#FF8A2B",
                                        "duration": 26, "intensity": 0.5},
                                       {"type": "particles", "particle": "minecraft:smoke", "count": 8, "spread": 1.0}]},
    ]
    rules.extend(extra)
    return {"rules": rules}


def reactions_v03(light, heavy, extra=()):
    rules = [
        {"on": "hit", "when": {"damage_type": [NS + ":kinetic", NS + ":piercing", NS + ":shrapnel", NS + ":impact"],
                               "strength": [0, 50]},
         "effects": [{"type": "ripple", "radius": 2.0, "speed": 6.0, "thickness": 0.35, "color": light, "duration": 12},
                     {"type": "sound", "sound": "minecraft:block.amethyst_block.hit", "volume": [0.4, 0.7], "pitch": [1.1, 1.4]}]},
        {"on": "hit", "when": {"strength": [50, 1000000]}, "priority": 5,
         "effects": [{"type": "ripple", "radius": "clamp(strength * 0.04, 2, 10)", "speed": 10.0, "thickness": 0.6,
                      "color": heavy, "duration": 20},
                     {"type": "hex_flash", "radius": 2.5, "color": "#FFFFFF", "duration": 6},
                     {"type": "spark_arcs", "count": 10, "length": 1.5},
                     {"type": "camera_shake", "inside_only": True, "intensity": "min(strength / 400, 1)", "duration": 8},
                     {"type": "sound", "sound": "minecraft:block.beacon.power_select", "volume": 0.9, "pitch": [0.6, 0.8]}]},
        {"on": "hit", "when": {"damage_type": NS + ":explosive"}, "priority": 10,
         "effects": [{"type": "ripple", "radius": "clamp(strength * 0.05, 3, 12)", "speed": 10.0, "thickness": 0.8,
                      "color": "#FFB347", "duration": 22},
                     {"type": "particles", "particle": "minecraft:large_smoke", "count": 10, "spread": 1.5},
                     {"type": "camera_shake", "inside_only": True, "intensity": 0.6, "duration": 10}]},
        {"on": "hit", "when": {"damage_type": NS + ":thermal"},
         "effects": [{"type": "heat_glow", "radius": 1.5, "color": "#FF5A1F", "decay": 40}]},
        {"on": "overflow", "effects": [{"type": "hex_flash", "radius": 3.0, "color": "#FF2D2D", "duration": 10},
                                       {"type": "spark_arcs", "count": 16, "length": 2.0},
                                       {"type": "sound", "sound": "minecraft:block.glass.break", "volume": 1.0, "pitch": [0.8, 1.0]}]},
        {"on": "friendly_pass", "effects": [{"type": "ripple", "radius": 0.8, "speed": 3.0, "color": "#9BF5A0",
                                             "duration": 8, "intensity": 0.4}]},
        {"on": "collapse", "effects": [{"type": "shatter", "fragments": 140},
                                       {"type": "color_override", "color": "#FF2D2D", "duration": 10},
                                       {"type": "camera_shake", "inside_only": True, "intensity": 0.8, "duration": 14}]},
        {"on": "online", "effects": [{"type": "ripple", "radius": 14, "speed": 8, "thickness": 1.0, "color": light,
                                      "duration": 30, "intensity": 0.8},
                                     {"type": "light_flash", "intensity": 1.2, "duration": 8}]},
    ]
    rules.extend(extra)
    return {"rules": rules}


REACTIONS = {
    "riveted_bulkhead": reactions("#F7CB6C", "#FF9A3C", extra=[
        {"on": "hit", "effects": [
            {"type": "particles", "particle": "minecraft:crit", "count": 3, "spread": 0.55},
            {"type": "scorch", "radius": 1.35, "duration": 48, "color": "#C49A70", "intensity": 0.44}]}]),
    "glass_bubble": reactions("#E6F4F5", "#BDDCE0", extra=[
        {"on": "hit", "effects": [
            {"type": "dent", "radius": 2.2, "depth": "clamp(strength * 0.0015, 0.025, 0.11)", "duration": 12}]}]),
    "deflector_screen": reactions("#CFE6FF", "#86BCFF", extra=[
        {"on": "deflect", "priority": 8, "exclusive": True, "effects": [
            {"type": "streak", "particle": "minecraft:electric_spark", "length": 4.2, "count": 7},
            {"type": "ripple", "radius": 2.5, "speed": 9, "thickness": 0.3, "color": "#C0E4FF", "duration": 10}]},
        {"on": "hit", "effects": [
            {"type": "hex_flash", "radius": 2.8, "color": "#CFE6FF", "duration": 9, "intensity": 0.85},
            {"type": "crawl", "count": 3, "length": 2.8, "duration": 8, "size": 0.25, "color": "#E8F4FF"}]},
        {"on": "overflow", "effects": [
            {"type": "coord_wave", "coord": "height", "duration": 14, "width": 0.2, "color": "#CFE6FF", "intensity": 0.8}]}]),
    "kinetic_barrier": reactions("#A9D4FF", "#4F9BFF", extra=[
        {"on": "hit", "effects": [
            {"type": "scorch", "radius": 1.6, "duration": 50, "color": "#4F9BFF", "intensity": 0.9},
            {"type": "hex_flash", "radius": 1.4, "color": "#A9D4FF", "duration": 6}]}]),
}

EXPOSURE = {"riveted_bulkhead": 1.0, "glass_bubble": 1.1, "deflector_screen": 1.2, "kinetic_barrier": 1.0}

CARD = {"riveted_bulkhead": "#828784", "glass_bubble": "#D0EAE9", "deflector_screen": "#86BCFF",
        "kinetic_barrier": "#2F7CFF"}

for name in PATTERNS:
    put("pattern", name, PATTERNS[name])
    put("animation", name, ANIMS[name])
    put("reaction", name, REACTIONS[name])
    put("style", name, {"name": "style.%s.%s" % (NS, name), "pattern": "%s:%s" % (NS, name),
                        "animation": "%s:%s" % (NS, name), "reactions": "%s:%s" % (NS, name), "card_color": CARD[name],
                        "exposure": EXPOSURE[name]})
print("wrote %d look files" % n)
