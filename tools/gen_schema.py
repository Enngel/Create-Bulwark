import json
import os
import sys

root = sys.argv[1]
out = os.path.join(root, 'docs', 'schema')
os.makedirs(out, exist_ok=True)

LAYER_TYPES = ["fill", "fresnel_rim", "edge_glow", "hex_lattice", "tri_lattice", "voronoi_cells", "brick_plates", "grid",
               "dots", "noise_flow", "caustics", "scanline", "ripple_field", "heat_shimmer", "panel_outline", "sector_tint", "texture"]
EASINGS = ["linear", "step"] + ["ease_%s_%s" % (m, c) for m in ("in", "out", "in_out")
                                for c in ("sine", "quad", "cubic", "expo", "back", "elastic", "bounce")]
STATES = ["spool_up", "idle", "strained", "critical", "overheat", "collapse", "lockout", "cold_start", "shutdown", "standby"]
EVENTS = ["hit", "overflow", "friendly_pass", "collapse", "online"]
EFFECTS = ["ripple", "hex_flash", "cell_highlight", "particles", "spark_arcs", "sound", "camera_shake", "color_override",
           "light_flash", "shatter", "heat_glow"]
num_or_expr = {"oneOf": [{"type": "number"}, {"type": "string", "description": "Safe expression, e.g. clamp(strength * 0.08, 2, 12)"}]}
color = {"type": "string", "description": "#RRGGBB, or a ramp: integrity | temperature | style | <pattern ramp name>"}


def put(name, schema):
    schema = dict({"$schema": "http://json-schema.org/draft-07/schema#", "title": "Create: Bulwark " + name}, **schema)
    with open(os.path.join(out, name + ".schema.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(schema, f, indent=2)
        f.write("\n")


put("pattern", {"type": "object", "required": ["layers"], "properties": {
    "schema": {"const": 1}, "base_opacity": {"type": "number", "minimum": 0, "maximum": 1},
    "ramps": {"type": "object", "additionalProperties": {"type": "array", "items": {"type": "array", "minItems": 2, "maxItems": 2}}},
    "lod": {"type": "array", "items": {"type": "object", "properties": {"distance": {"type": "number"},
                                                                        "drop": {"type": "array", "items": {"type": "string"}}}}},
    "layers": {"type": "array", "items": {"type": "object", "required": ["type"], "properties": {
        "type": {"enum": LAYER_TYPES + ["create_bulwark:" + t for t in LAYER_TYPES]},
        "id": {"type": "string"}, "color": color, "opacity": num_or_expr, "emissive": {"type": "number"},
        "blend": {"enum": ["alpha", "additive"]}, "scroll": {"type": "array", "items": {"type": "number"}, "minItems": 2, "maxItems": 2},
        "pulse": {"type": "object", "properties": {"speed": {"type": "number"}, "amplitude": {"type": "number"}}},
        "scale": {"type": "number"}, "cell_size": {"type": "number"}, "line_width": {"type": "number"},
        "cells": {"type": "integer"}, "octaves": {"type": "integer"}, "power": {"type": "number"},
        "speed": {"type": "number"}, "width": {"type": "number"}, "direction": {"enum": ["up", "down"]},
        "visible_when": {"type": "string", "description": "Expression, e.g. integrity_pct > 0.25"},
        "texture": {"type": "string", "description": "namespace:path under textures/, for type texture"}}}}}})
kf = {"type": "array", "items": {"type": "array", "minItems": 2, "maxItems": 3,
                                 "items": [{"type": "number"}, {"type": "number"}, {"enum": EASINGS}]}}
put("animation", {"type": "object", "properties": {
    "schema": {"const": 1}, "crossfade": {"type": "integer"},
    "states": {"type": "object", "propertyNames": {"enum": STATES}, "additionalProperties": {"type": "object", "properties": {
        "duration": {"type": "integer"}, "loop": {"type": "boolean"}, "probability": {"type": "number"},
        "tracks": {"type": "object", "additionalProperties": kf,
                   "description": "opacity, scale, emissive, sweep, noise_amplitude, or layer:<index|id>.opacity|speed|scale"},
        "events": {"type": "array", "items": {"type": "object", "properties": {
            "at": {"type": "integer"}, "sound": {"type": "string"}, "volume": {"type": "number"}, "pitch": {"type": "number"},
            "particles": {"type": "string"}, "count": {"type": "integer"}, "where": {"enum": ["core", "surface_random"]},
            "reaction": {"type": "string"}}}}}}}}})
put("reaction", {"type": "object", "required": ["rules"], "properties": {
    "schema": {"const": 1}, "rules": {"type": "array", "items": {"type": "object", "required": ["on"], "properties": {
        "on": {"enum": EVENTS}, "priority": {"type": "integer"}, "exclusive": {"type": "boolean"},
        "when": {"type": "object", "properties": {"damage_type": {"oneOf": [{"type": "string"}, {"type": "array"}]},
                                                  "strength": {"type": "array", "minItems": 2, "maxItems": 2},
                                                  "inside_viewer": {"type": "boolean"}}},
        "effects": {"type": "array", "items": {"type": "object", "required": ["type"], "properties": {
            "type": {"enum": EFFECTS}, "radius": num_or_expr, "speed": num_or_expr, "thickness": num_or_expr,
            "duration": num_or_expr, "intensity": num_or_expr, "color": {"type": "string"}, "count": num_or_expr,
            "spread": num_or_expr, "length": num_or_expr, "particle": {"type": "string"}, "sound": {"type": "string"},
            "volume": {}, "pitch": {}, "inside_only": {"type": "boolean"}, "fragments": num_or_expr, "decay": num_or_expr}}}}}}}})
put("style", {"type": "object", "properties": {
    "schema": {"const": 1}, "name": {"type": "string", "description": "Lang key shown on cards and in the Style Tuner"},
    "pattern": {"type": "string"}, "animation": {"type": "string"}, "reactions": {"type": "string"},
    "card_color": {"type": "string"}, "extends": {"type": "string", "description": "Inherit missing parts from this style"}}})


def sound_set_schema():
    sys.dont_write_bytecode = True
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import sound_table
    sound_id = {"type": "string", "pattern": "^[a-z0-9_.-]+:[a-z0-9_./-]+$",
                "description": "Sound event id, e.g. create_bulwark:field.impact_light (minecraft:intentionally_empty = silence)"}
    put("sound_set", {"type": "object", "required": ["sounds"], "properties": {
        "schema": {"const": 1}, "_comment": {"type": "string"},
        "replace": {"type": "boolean", "description": "Ignore what lower resource packs said for this set"},
        "sounds": {"type": "object", "additionalProperties": False,
                   "description": "Key -> sound event. Missing keys use create_bulwark:default, then create_bulwark:field.<key>",
                   "properties": {k: sound_id for k in sound_table.KEYS}}}})


sound_set_schema()
print("schemas ok")

ex = os.path.join(root, 'examples', 'resourcepack')
base = os.path.join(ex, 'assets', 'mypack', 'create_bulwark')
for d in ('pattern', 'style'):
    os.makedirs(os.path.join(base, d), exist_ok=True)
with open(os.path.join(ex, 'pack.mcmeta'), 'w', newline='\n') as f:
    json.dump({"pack": {"pack_format": 34, "description": "Bulwark example look: Emerald Grid"}}, f, indent=2)
with open(os.path.join(base, 'pattern', 'emerald_grid.json'), 'w', newline='\n') as f:
    json.dump({"schema": 1, "base_opacity": 0.08,
               "layers": [{"type": "create_bulwark:grid", "color": "#4FBF5F", "cell_size": 0.75, "line_width": 0.05,
                           "opacity": 0.6, "scroll": [0, 0.1]},
                          {"type": "create_bulwark:fresnel_rim", "color": "#9BF5A0", "power": 2.5, "opacity": 0.8},
                          {"type": "create_bulwark:fill", "color": "#FF2D2D", "opacity": "0.4 * (1 - integrity_pct / 0.3)",
                           "visible_when": "integrity_pct < 0.3", "blend": "additive"}]}, f, indent=2)
with open(os.path.join(base, 'style', 'emerald_grid.json'), 'w', newline='\n') as f:
    json.dump({"schema": 1, "name": "Emerald Grid", "pattern": "mypack:emerald_grid", "extends": "create_bulwark:deflector_screen",
               "card_color": "#4FBF5F"}, f, indent=2)
with open(os.path.join(ex, 'README.md'), 'w', encoding='utf-8', newline='\n') as f:
    f.write("# Example look: Emerald Grid\n\nZip this folder (or copy it into `resourcepacks/`), enable it, press F3+T.\n"
            "Open the Style Tuner on a Pattern Projector and pick **Emerald Grid** with the arrows.\n\n"
            "- `pattern/emerald_grid.json`: three layers (grid, rim, low-integrity warning).\n"
            "- `style/emerald_grid.json`: bundles it; `extends` borrows the animation and reactions of Deflector Screen.\n\n"
            "Every key is documented in `DATA_FORMATS.md`; `docs/schema/*.schema.json` gives autocompletion in VS Code.\n")
print("example ok")
