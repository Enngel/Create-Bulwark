import json
import os
import sys

NS = "create_bulwark"
HERE = os.path.dirname(os.path.abspath(__file__))
MANIFEST = os.path.join(HERE, "..", "art", "blockbench", "exports.json")
CREDIT = "Create: Bulwark (Enngel_0) - source art/blockbench/Create_Bulwark_Block_Models.bbmodel"

SIMPLE = {
    "radiator_fins": "radiator_fins",
    "field_bus_core": "field_bus",
    "field_bus_arm": "field_bus",
    "shape_lens": "shape_lens",
}
LAMP_MODULES = {
    "integrity_matrix": "integrity_matrix",
    "signal_interface": "signal_interface",
    "threat_relay": "threat_relay",
    "pattern_projector": "pattern_projector",
    "frequency_modulator": "frequency_modulator",
    "creative_field_cell": "creative_field_cell",
}
LAMP_STATES = [("off", 0), ("standby", 6), ("active", 15), ("strained", 15), ("critical", 15), ("lockout", 9)]
MATRIX_BARS = 5
HEAT_LIGHT = [0, 4, 8, 12, 15]
PARTIALS = {
    "flywheel_capacitor_ring": "flywheel_capacitor_top",
    "threat_relay_dish": "threat_relay_top",
    "pattern_projector_lens": "pattern_projector_top",
    "field_architect_table_holo": "shape_lens_front",
    "frequency_modulator_dial": "frequency_modulator",
}
DIAL_B_OFFSET = 7


def tex(name):
    return "%s:block/%s" % (NS, name)


def copy(obj):
    return json.loads(json.dumps(obj))


def load(export_dir, group):
    with open(os.path.join(export_dir, group + ".json"), encoding="utf-8") as f:
        model = json.load(f)
    for key in ("format_version", "groups", "credit"):
        model.pop(key, None)
    return model


def emissive(element, level):
    element.pop("light_emission", None)
    element.pop("neoforge_data", None)
    element.pop("shade", None)
    if level > 0:
        element["shade"] = False
        element["neoforge_data"] = {"block_light": level, "sky_light": level, "ambient_occlusion": False}
    return element


def apply_emission(model, level=None):
    for e in model["elements"]:
        emissive(e, e.get("light_emission", 0) if level is None else level)
    return model


def finish(model, particle, render_type=None):
    out = {"credit": CREDIT, "parent": "minecraft:block/block"}
    if render_type:
        out["render_type"] = render_type
    textures = {k: v for k, v in model.get("textures", {}).items() if k != "particle"}
    textures["particle"] = tex(particle)
    out["textures"] = textures
    out["elements"] = [emissive(copy(e), e["light_emission"]) if "light_emission" in e else copy(e)
                       for e in model["elements"]]
    return out


def merge(particle, *models):
    textures, elements = {}, []
    for m in models:
        textures.update({k: v for k, v in m.get("textures", {}).items() if k != "particle"})
        elements += copy(m["elements"])
    return finish({"textures": textures, "elements": elements}, particle)


def shift_x(model, dx):
    m = copy(model)
    for e in m["elements"]:
        e["from"][0] += dx
        e["to"][0] += dx
        if "rotation" in e:
            e["rotation"]["origin"][0] += dx
    return m


def shift_v(model, texture, dv):
    keys = {"#" + k for k, v in model["textures"].items() if v == tex(texture)}
    for e in model["elements"]:
        for f in e["faces"].values():
            if f["texture"] in keys:
                u1, v1, u2, v2 = f["uv"]
                f["uv"] = [u1, v1 + dv, u2, v2 + dv]
    return model


SIDE_TURN = {90: {"north": "east", "east": "south", "south": "west", "west": "north"},
             180: {"north": "south", "south": "north", "east": "west", "west": "east"},
             270: {"north": "west", "west": "south", "south": "east", "east": "north"}}


def turn_y(element, angle):
    (x0, y0, z0), (x1, y1, z1) = element["from"], element["to"]
    e = copy(element)
    if angle == 90:
        e["from"], e["to"] = [16 - z1, y0, x0], [16 - z0, y1, x1]
    elif angle == 180:
        e["from"], e["to"] = [16 - x1, y0, 16 - z1], [16 - x0, y1, 16 - z0]
    else:
        e["from"], e["to"] = [z0, y0, 16 - x1], [z1, y1, 16 - x0]
    faces = {}
    for side, face in element["faces"].items():
        face = dict(face)
        if side in ("up", "down"):
            face["rotation"] = (face.get("rotation", 0) + angle) % 360
            if face["rotation"] == 0:
                face.pop("rotation")
            faces[side] = face
        else:
            faces[SIDE_TURN[angle][side]] = face
    e["faces"] = faces
    e["name"] = element.get("name", "") + "_y%d" % angle
    return e


BARS_TEXTURE = tex("integrity_matrix_bars")


def matrix_bars(bars, k):
    m = copy(bars)
    band_keys = {"#" + key for key, v in m["textures"].items() if v == BARS_TEXTURE}
    lit_row = 0 if k >= 3 else (2 if k == 2 else 3)
    for e in m["elements"]:
        lit = int(e["name"][-1]) < k
        emissive(e, 15 if lit else 0)
        row = lit_row if lit else 1
        for f in e["faces"].values():
            if band_keys and f["texture"] not in band_keys:
                continue
            dv = 2 * row if band_keys else row
            u1, v1, u2, v2 = f["uv"]
            f["uv"] = [u1, v1 + dv, u2, v2 + dv]
    return m


def matrix_only(export_dir, put):
    base = load(export_dir, "integrity_matrix")
    bars = load(export_dir, "integrity_matrix_bars")
    lamp_off = apply_emission(copy(load(export_dir, "status_lamp")), 0)
    put("models/block/integrity_matrix.json", finish(base, "integrity_matrix"))
    for k in range(MATRIX_BARS + 1):
        put("models/block/integrity_matrix_bars_%d.json" % k, finish(matrix_bars(bars, k), "integrity_matrix"))
    put("models/item/integrity_matrix.json", merge("integrity_matrix", base, lamp_off, matrix_bars(bars, 5)))


def main():
    args = sys.argv[1:]
    only = None
    if "--only" in args:
        i = args.index("--only")
        only = args[i + 1]
        del args[i:i + 2]
    export_dir = args[0]
    root = args[1] if len(args) > 1 else os.path.join(HERE, "..", "src", "main", "resources")
    written = []

    def put(rel, obj):
        path = os.path.join(root, "assets", NS, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(obj, f, indent=2, ensure_ascii=False)
            f.write("\n")
        written.append("assets/%s/%s" % (NS, rel.replace(os.sep, "/")))

    if only is not None:
        if only != "integrity_matrix":
            sys.exit("bb_export: --only supports integrity_matrix")
        matrix_only(export_dir, put)
        print("bb_export: wrote %d models under %s (manifest untouched)" % (len(written), os.path.normpath(root)))
        return

    lamp = load(export_dir, "status_lamp")
    lamp_models = {}
    for i, (state, light) in enumerate(LAMP_STATES):
        m = apply_emission(shift_v(copy(lamp), "status_lamp", 2 * i), light)
        lamp_models[state] = m
        put("models/block/status_lamp_%s.json" % state, finish(m, "status_lamp"))

    bars = load(export_dir, "integrity_matrix_bars")
    bars_dark = None
    for k in range(MATRIX_BARS + 1):
        m = matrix_bars(bars, k)
        put("models/block/integrity_matrix_bars_%d.json" % k, finish(m, "integrity_matrix"))
        if k == 0:
            bars_dark = m

    base = load(export_dir, "integrity_matrix")
    put("models/block/integrity_matrix.json", finish(base, "integrity_matrix"))
    put("models/item/integrity_matrix.json", merge("integrity_matrix", base, lamp_models["off"], bars_dark))

    os.makedirs(os.path.dirname(MANIFEST), exist_ok=True)
    with open(MANIFEST, "w", encoding="utf-8", newline="\n") as f:
        json.dump({"source": "art/blockbench/Create_Bulwark_Block_Models.bbmodel",
                   "tool": "tools/bb_export.py",
                   "note": "tools/gen_assets.py skips these files; re-export from the .bbmodel instead of editing them.",
                   "files": sorted(written)}, f, indent=2)
        f.write("\n")
    print("bb_export: wrote %d models; manifest %s" % (len(written), os.path.normpath(MANIFEST)))


if __name__ == "__main__":
    main()
