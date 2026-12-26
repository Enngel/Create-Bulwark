import json
import os
import sys

FACE_ORDER = ("north", "east", "south", "west", "up", "down")
AXES = ("x", "y", "z")


def num(v):
    return int(v) if float(v).is_integer() else v


def element_json(e, su=1.0, sv=1.0):
    out = {"name": e["name"], "from": [num(v) for v in e["from"]], "to": [num(v) for v in e["to"]]}
    if e.get("light_emission", 0):
        out["light_emission"] = e["light_emission"]
    rot = e.get("rotation") or [0, 0, 0]
    turned = [(a, r) for a, r in zip(AXES, rot) if r]
    if len(turned) > 1:
        raise ValueError("%s: rotation on more than one axis (1.21.1 models allow one)" % e["name"])
    if turned:
        out["rotation"] = {"angle": num(turned[0][1]), "axis": turned[0][0], "origin": [num(v) for v in e["origin"]]}
    faces = {}
    for side in FACE_ORDER:
        f = e["faces"].get(side)
        if not f or f.get("texture") is None:
            continue
        u1, v1, u2, v2 = f["uv"]
        face = {"uv": [num(round(u1 * su, 6)), num(round(v1 * sv, 6)), num(round(u2 * su, 6)), num(round(v2 * sv, 6))]}
        if f.get("rotation"):
            face["rotation"] = f["rotation"]
        face["texture"] = "#%d" % f["texture"]
        if f.get("cullface"):
            face["cullface"] = f["cullface"]
        faces[side] = face
    out["faces"] = faces
    return out


def groups_of(doc):
    by_uuid = {e["uuid"]: e for e in doc["elements"]}

    def walk(node, acc):
        for child in node.get("children", []):
            if isinstance(child, dict):
                walk(child, acc)
            elif child in by_uuid:
                acc.append(by_uuid[child])
        return acc

    names = {g["uuid"]: g["name"] for g in doc.get("groups", [])}
    result = []
    for node in doc["outliner"]:
        if isinstance(node, dict):
            result.append((names[node["uuid"]], walk(node, [])))
    return result


def export(doc):
    tex_names = {i: t["name"] for i, t in enumerate(doc["textures"])}
    res = doc.get("resolution") or {"width": 16, "height": 16}
    su, sv = 16.0 / res.get("width", 16), 16.0 / res.get("height", 16)
    models = {}
    for name, elements in groups_of(doc):
        els = [element_json(e, su, sv) for e in elements if e.get("export", True) is not False]
        used = sorted({int(f["texture"][1:]) for e in els for f in e["faces"].values()})
        models[name] = {"format_version": "1.21.6", "credit": "Made with Blockbench",
                        "textures": {str(i): tex_names[i] for i in used}, "elements": els}
    return models


def main(argv):
    src, out_dir = argv[0], argv[1]
    with open(src, encoding="utf-8") as f:
        doc = json.load(f)
    models = export(doc)
    os.makedirs(out_dir, exist_ok=True)
    for name, model in models.items():
        with open(os.path.join(out_dir, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump(model, f, indent=2)
            f.write("\n")
    print("bb_groups: %d groups -> %s" % (len(models), out_dir))
    if "--check" in argv:
        with open(argv[argv.index("--check") + 1], encoding="utf-8") as f:
            ref = json.load(f)
        mine = [e for m in models.values() for e in m["elements"]]
        if mine != ref["elements"]:
            for a, b in zip(mine, ref["elements"]):
                if a != b:
                    print("first difference:\n mine %s\n  mcp %s" % (json.dumps(a), json.dumps(b)))
                    break
            sys.exit("bb_groups: CHECK FAILED (%d vs %d elements)" % (len(mine), len(ref["elements"])))
        tex_union = {k: v for m in models.values() for k, v in m["textures"].items()}
        if tex_union != ref["textures"]:
            sys.exit("bb_groups: CHECK FAILED (textures %s vs %s)" % (tex_union, ref["textures"]))
        print("bb_groups: check OK, identical to the MCP export (%d elements)" % len(mine))


if __name__ == "__main__":
    main(sys.argv[1:])
