import base64
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import bb_export
import bb_groups

NS = "create_bulwark"
SRC = os.path.join(HERE, "..", "art", "blockbench", "machines")
MANIFEST = os.path.join(SRC, "exports.json")
CREDIT = "Create: Bulwark (Enngel_0) - source art/blockbench/machines/%s.bbmodel"

MACHINES = {
    "radiator_fins": {"item": ["radiator_fins", "radiator_fins_item_louvres"], "item_only": ["radiator_fins_item_louvres"]},
    "regenerator_coil": {"item": ["regenerator_coil", "regenerator_coil_windings_0"]},
    "field_bus": {"item": ["field_bus_core", "field_bus_arm@y90", "field_bus_arm@y270"]},
    "field_dynamo": {"item": ["field_dynamo", "field_dynamo_glass_lit", "field_dynamo_item_shaft"], "item_only": ["field_dynamo_item_shaft"],
                     "render": {"field_dynamo": "minecraft:cutout"}},
    "field_energy_port": {"item": ["field_energy_port"]},
    "flywheel_capacitor": {"item": ["flywheel_capacitor_0", "flywheel_capacitor_ring"]},
    "lightning_collector": {"item": ["lightning_collector"]},
    "overcharge_coil": {"item": ["overcharge_coil", "overcharge_coil_charge", "overcharge_coil_tip"]},
    "creative_field_cell": {"item": ["creative_field_cell", "@lamp_off"], "lamp": {"top": 13.6}},
    "signal_interface": {"item": ["signal_interface", "@lamp_off"], "lamp": {"top": 4, "inset": 1}},
    "threat_relay": {"item": ["threat_relay", "@lamp_off", "threat_relay_dish"], "lamp": {"top": 3}},
    "pattern_projector": {"item": ["pattern_projector", "@lamp_off", "pattern_projector_lens"], "lamp": {"top": 3}},
    "frequency_modulator": {"item": ["frequency_modulator", "@lamp_off", "frequency_modulator_dial",
                                     "frequency_modulator_dial@x7", "frequency_modulator_needle"]},
    "sector_distributor": {"item": ["sector_distributor", "@lamp_off"], "lamp": {"top": 14}},
    "shape_lens": {"item": ["shape_lens"]},
    "field_architect_table": {"item": ["field_architect_table", "field_architect_table_holo"]},
    "field_link": {"item": ["field_link", "field_link_off"]},
    "field_impact_sensor": {"item": ["field_impact_sensor"]},
    "field_analyzer": {"item": ["field_analyzer"]},
    "emergency_rack": {"item": ["emergency_rack", "emergency_rack_item_cells"], "item_only": ["emergency_rack_item_cells"]},
    "mooring_coupler": {"item": ["mooring_coupler", "mooring_coupler_head", "mooring_coupler_item_glow"],
                        "item_only": ["mooring_coupler_item_glow"]},
    "ward_plate": {"item": ["ward_plate", "ward_plate_item_light"], "item_only": ["ward_plate_item_light"]},
    "service_meter": {"item": ["service_meter", "service_meter_needle", "service_meter_flag", "service_meter_item_lamp"], "item_only": ["service_meter_item_lamp"]},
    "small_shield_generator": {"item": ["small_shield_generator", "small_shield_generator_lit",
                                        "small_shield_generator_core"]},
    "hull_shield_generator": {"item": ["hull_shield_generator", "hull_shield_generator_lit", "hull_shield_generator_core"]},
    "medium_shield_generator": {"item": ["medium_shield_generator", "medium_shield_generator_lit",
                                         "medium_shield_generator_core"], "display": "tall2"},
    "big_shield_generator": {"item": ["big_shield_generator", "big_shield_generator_lit", "big_shield_generator_core",
                                      "big_shield_generator_ring"], "display": "wide3x2"},
    "large_shield_generator": {"item": ["large_shield_generator", "large_shield_generator_lit",
                                        "large_shield_generator_core", "large_shield_generator_ring"], "display": "cube3"},
    "gigantic_shield_generator": {"item": ["gigantic_shield_generator", "gigantic_shield_generator_lit",
                                           "gigantic_shield_generator_core", "gigantic_shield_generator_ring"],
                                  "display": "cube3"},
    "field_anchor": {"item": ["field_anchor", "field_anchor_lit", "field_anchor_core", "field_anchor_beacon"]},
    "reactor_casing": {"item": ["reactor_casing"]},
    "reactor_fuel_channel": {"item": ["reactor_fuel_channel", "reactor_absorbers"]},
    "reactor_rod_drive": {"item": ["reactor_rod_drive", "reactor_rod_yoke", "reactor_vent", "reactor_vent@y90", "reactor_vent@y180",
                                   "reactor_vent@y270"]},
    "field_reactor_console": {"item": ["field_reactor_console", "reactor_scram_handle"]},
    "reactor_fuel_injector": {"item": ["reactor_fuel_injector", "reactor_injector_ram"]},
    "reactor_circulator": {"item": ["reactor_circulator", "reactor_impeller"]},
    "reactor_field_coupling": {"item": ["reactor_field_coupling", "reactor_coupling_glow_item"]},
}


def display_for(kind):
    if kind is None:
        return None
    f, dy = {"tall2": (0.62, -8.0), "wide3x2": (0.40, -8.0), "cube3": (0.36, 0.0)}[kind]
    base = {"gui": ([30, 225, 0], [0, 0, 0], 0.625), "ground": ([0, 0, 0], [0, 3, 0], 0.25),
            "fixed": ([0, 0, 0], [0, 0, 0], 0.5), "head": ([0, 0, 0], [0, 0, 0], 1.0),
            "thirdperson_righthand": ([75, 45, 0], [0, 2.5, 0], 0.375),
            "thirdperson_lefthand": ([75, 45, 0], [0, 2.5, 0], 0.375),
            "firstperson_righthand": ([0, 45, 0], [0, 0, 0], 0.40),
            "firstperson_lefthand": ([0, 225, 0], [0, 0, 0], 0.40)}
    out = {}
    for k, (rot, tr, sc) in base.items():
        s = round(sc * f, 4)
        out[k] = {"rotation": rot, "translation": [tr[0], round(tr[1] + dy * s, 3), tr[2]], "scale": [s, s, s]}
    return out


def texture_path(name):
    ns, path = name.split(":", 1)
    return ns, path


def load_bbmodel(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def group_models(doc):
    models = bb_groups.export(doc)
    for m in models.values():
        for key in ("format_version", "credit"):
            m.pop(key, None)
    return models


def particle_of(doc):
    return doc["textures"][0]["name"]


def finish(model, particle_ref, credit, render_type=None):
    out = bb_export.finish(model, "x", render_type)
    out["credit"] = credit
    out["textures"]["particle"] = particle_ref
    return out


def lamp_off(root):
    path = os.path.join(root, "assets", NS, "models", "block", "status_lamp_off.json")
    if not os.path.exists(path):
        path = os.path.join(HERE, "..", "src", "main", "resources", "assets", NS, "models", "block", "status_lamp_off.json")
    with open(path, encoding="utf-8") as f:
        m = json.load(f)
    return {"textures": {k: v for k, v in m["textures"].items() if k != "particle"}, "elements": m["elements"]}


LAMP_STATES = ("off", "standby", "active", "strained", "critical", "lockout")


def moved_lamp(state, lamp):
    path = os.path.join(HERE, "..", "src", "main", "resources", "assets", NS, "models", "block", "status_lamp_%s.json" % state)
    with open(path, encoding="utf-8") as f:
        m = json.load(f)
    dy, k = lamp["top"] - 16, lamp.get("inset", 0)
    for e in m["elements"]:
        side = e["name"][-1]
        dx, dz = {"n": (0, k), "s": (0, -k), "w": (k, 0), "e": (-k, 0)}[side]
        for key in ("from", "to"):
            e[key] = [e[key][0] + dx, e[key][1] + dy, e[key][2] + dz]
        front = e["faces"][{"n": "north", "s": "south", "w": "west", "e": "east"}[side]]
        u0, v0, u1, v1 = front["uv"]
        for end in ("east", "west") if side in "ns" else ("north", "south"):
            e["faces"][end] = {"uv": [u1 - (u1 - u0) / 6, v0, u1, v1], "texture": front["texture"]}
    return m


def item_part(spec, groups, root, lamp=None):
    if spec == "@lamp_off":
        if lamp:
            m = moved_lamp("off", lamp)
            return {"textures": {k: v for k, v in m["textures"].items() if k != "particle"}, "elements": m["elements"]}
        return lamp_off(root)
    name, _, mod = spec.partition("@")
    m = bb_export.copy(groups[name])
    if mod.startswith("y"):
        m["elements"] = [bb_export.turn_y(e, int(mod[1:])) for e in m["elements"]]
    elif mod.startswith("x"):
        m = bb_export.shift_x(m, float(mod[1:]))
    return m


def merge(parts, particle_ref, credit):
    textures, elements = {}, []
    for i, m in enumerate(parts):
        remap = {}
        for k, v in m.get("textures", {}).items():
            if k == "particle":
                continue
            nk = "%d_%s" % (i, k)
            remap["#" + k] = "#" + nk
            textures[nk] = v
        for e in m["elements"]:
            e = bb_export.copy(e)
            for f in e["faces"].values():
                f["texture"] = remap.get(f["texture"], f["texture"])
            elements.append(e)
    out = bb_export.finish({"textures": textures, "elements": elements}, "x")
    out["credit"] = credit
    out["textures"]["particle"] = particle_ref
    return out


def main(argv):
    only = None
    if "--only" in argv:
        i = argv.index("--only")
        only = set(argv[i + 1].split(","))
        del argv[i:i + 2]
    root = argv[0] if argv else os.path.join(HERE, "..", "src", "main", "resources")
    written = []
    if os.path.exists(MANIFEST):
        with open(MANIFEST, encoding="utf-8") as f:
            previous = json.load(f).get("files", [])
    else:
        previous = []

    def put_json(rel, obj):
        path = os.path.join(root, "assets", NS, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(obj, f, indent=2, ensure_ascii=False)
            f.write("\n")
        written.append("assets/%s/%s" % (NS, rel.replace(os.sep, "/")))

    def put_png(ns, rel, data):
        path = os.path.join(root, "assets", ns, "textures", rel + ".png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(data)
        written.append("assets/%s/textures/%s.png" % (ns, rel))

    names = sorted(n[:-8] for n in os.listdir(SRC) if n.endswith(".bbmodel"))
    for name in names:
        if only and name not in only:
            continue
        cfg = MACHINES.get(name)
        if cfg is None:
            sys.exit("bb_machines: %s.bbmodel has no entry in MACHINES" % name)
        doc = load_bbmodel(os.path.join(SRC, name + ".bbmodel"))
        credit = CREDIT % name
        for t in doc["textures"]:
            ns, rel = texture_path(t["name"])
            put_png(ns, rel, base64.b64decode(t["source"].split(",", 1)[1]))
        particle = particle_of(doc)
        groups = group_models(doc)
        for g, model in groups.items():
            empty = [e["name"] for e in model["elements"] if not e["faces"]]
            if empty:
                sys.exit("bb_machines: %s/%s has elements without faces: %s" % (name, g, ", ".join(empty)))
            if g in cfg.get("item_only", ()):
                continue
            out = finish(model, particle, credit, cfg.get("render", {}).get(g))
            if not doc.get("ambientocclusion", True):
                out["ambientocclusion"] = False
            put_json("models/block/%s.json" % g, out)
        if cfg.get("lamp"):
            for state in LAMP_STATES:
                put_json("models/block/%s_lamp_%s.json" % (name, state), moved_lamp(state, cfg["lamp"]))
        parts = [item_part(s, groups, root, cfg.get("lamp")) for s in cfg["item"]]
        item = merge(parts, particle, credit)
        display = display_for(cfg.get("display"))
        if display:
            item["display"] = display
        put_json("models/item/%s.json" % name, item)

    files = sorted(set(written) | (set(previous) if only else set()))
    with open(MANIFEST, "w", encoding="utf-8", newline="\n") as f:
        json.dump({"source": "art/blockbench/machines/*.bbmodel", "tool": "tools/bb_machines.py",
                   "note": "tools/gen_assets.py skips these files; re-export from the .bbmodel instead of editing them.",
                   "files": files}, f, indent=2)
        f.write("\n")
    print("bb_machines: wrote %d files; manifest %s" % (len(written), os.path.normpath(MANIFEST)))


if __name__ == "__main__":
    main(sys.argv[1:])
