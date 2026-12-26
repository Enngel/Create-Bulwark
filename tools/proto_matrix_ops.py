import base64
import json
import os
import sys
import uuid

SIDE, TOP, BARS, GLASS, IRON, LAMP = 0, 1, 2, 3, 4, 5


def side_uv(face, f, t):
    (x0, y0, z0), (x1, y1, z1) = f, t
    v0, v1 = 16 - y1, 16 - y0
    return {"north": [16 - x1, v0, 16 - x0, v1], "south": [x0, v0, x1, v1],
            "west": [z0, v0, z1, v1], "east": [16 - z1, v0, 16 - z0, v1]}[face]


def box(name, f, t, side=SIDE, top=TOP, bottom=IRON, parent="integrity_matrix", only=None, rot=None):
    faces = {}
    for face in ("north", "east", "south", "west"):
        faces[face] = {"uv": side_uv(face, f, t), "texture": side}
    faces["up"] = {"uv": [f[0], f[2], t[0], t[2]], "texture": top}
    faces["down"] = {"uv": [f[0], 16 - t[2], t[0], 16 - f[2]], "texture": bottom}
    if only is not None:
        for face in list(faces):
            if face not in only:
                faces[face]["texture"] = None
    op = {"op": "add_cube", "name": name, "from": list(f), "to": list(t), "parent": parent, "faces": faces}
    if rot:
        op["origin"], op["rotation"] = rot
    return op


def bar(name, f, t, h, ends_iron=False):
    op = box(name, f, t, side=BARS, parent="integrity_matrix_bars")
    for face in ("north", "east", "south", "west"):
        u0, _, u1, _ = op["faces"][face]["uv"]
        op["faces"][face]["uv"] = [u0, 0, u1, h]
    for face in ("up", "down"):
        if ends_iron:
            op["faces"][face]["texture"] = IRON
        else:
            op["faces"][face] = {"uv": [f[0], 0, t[0], 1], "texture": BARS}
    return op


def frame():
    ops = [box("integrity_matrix__plinth", (0, 0, 0), (16, 2, 16), top=IRON)]
    for n, (x, z) in {"nw": (0, 0), "ne": (14, 0), "sw": (0, 14), "se": (14, 14)}.items():
        ops.append(box("integrity_matrix__post_" + n, (x, 2, z), (x + 2, 14, z + 2)))
    lip = [("n_w", (0, 14, 0), (5, 16, 2)), ("n_e", (11, 14, 0), (16, 16, 2)), ("n_socket", (5, 14, 1), (11, 16, 2)),
           ("s_w", (0, 14, 14), (5, 16, 16)), ("s_e", (11, 14, 14), (16, 16, 16)), ("s_socket", (5, 14, 14), (11, 16, 15)),
           ("w_n", (0, 14, 2), (2, 16, 5)), ("w_s", (0, 14, 11), (2, 16, 14)), ("w_socket", (1, 14, 5), (2, 16, 11)),
           ("e_n", (14, 14, 2), (16, 16, 5)), ("e_s", (14, 14, 11), (16, 16, 14)), ("e_socket", (14, 14, 5), (15, 16, 11))]
    for n, f, t in lip:
        ops.append(box("integrity_matrix__lip_" + n, f, t))
    return ops


def crystal():
    return box("integrity_matrix_bars__crystal0", (6, 14, 6), (10, 16, 10), side=GLASS, top=GLASS, bottom=GLASS,
               parent="integrity_matrix_bars", rot=([8, 15, 8], [0, 45, 0]))


def lower_slab():
    return box("integrity_matrix__lower_slab", (1, 2, 1), (15, 3, 15), top=IRON)


def variant_a():
    ops = frame()
    ops.append(lower_slab())
    for n, (x, z) in {"nw": (1, 1), "ne": (13, 1), "sw": (1, 13), "se": (13, 13)}.items():
        ops.append(box("integrity_matrix__jamb_" + n, (x, 3, z), (x + 2, 14, z + 2)))
    ops.append(box("integrity_matrix__core", (3, 3, 3), (13, 14, 13)))
    ops.append(crystal())
    for i, y in enumerate((4, 6, 8, 10, 12)):
        ops.append(bar("integrity_matrix_bars__bar%d" % i, (2, y, 2), (14, y + 1, 14), 1))
    return ops


def variant_b():
    ops = frame()
    ops.append(lower_slab())
    for n, (x, z) in {"nw": (1, 1), "ne": (11, 1), "sw": (1, 11), "se": (11, 11)}.items():
        ops.append(box("integrity_matrix__pillar_" + n, (x, 3, z), (x + 4, 14, z + 4)))
    ops.append(box("integrity_matrix__column_core", (6, 3, 6), (10, 13, 10), side=IRON, top=IRON))
    ops.append(box("integrity_matrix__cap", (5, 13, 5), (11, 14, 11)))
    ops.append(box("integrity_matrix_bars__dome0", (6, 14, 6), (10, 15, 10), side=GLASS, top=GLASS, bottom=GLASS,
                   parent="integrity_matrix_bars"))
    for i, y in enumerate((4, 6, 8, 10, 12)):
        ops.append(bar("integrity_matrix_bars__bar%d" % i, (5, y, 5), (11, y + 1, 11), 1))
    return ops


def variant_c():
    ops = frame()
    ops.append(lower_slab())
    ops.append(box("integrity_matrix__core", (3, 3, 3), (13, 14, 13)))
    ops.append(crystal())
    for i, y in enumerate((4, 6, 8, 10, 12)):
        ops.append(bar("integrity_matrix_bars__bar%d" % i, (0, y, 0), (16, y + 1, 16), 1, ends_iron=True))
    return ops


def lamp():
    ops = [{"op": "add_group", "name": "status_lamp"}]
    spec = [("n", (5, 14, 0), (11, 16, 1), "north"), ("s", (5, 14, 15), (11, 16, 16), "south"),
            ("w", (0, 14, 5), (1, 16, 11), "west"), ("e", (15, 14, 5), (16, 16, 11), "east")]
    for n, f, t, face in spec:
        ns = n in ("n", "s")
        faces = {k: {"uv": [0, 0, 1, 1], "texture": None} for k in ("north", "east", "south", "west", "up", "down")}
        faces[face] = {"uv": [0, 0, 6, 2], "texture": LAMP}
        faces["up"] = {"uv": [0, 0, 6, 1] if ns else [2, 0, 3, 1], "texture": LAMP}
        faces["down"] = {"uv": [0, 1, 6, 2] if ns else [2, 1, 3, 2], "texture": LAMP}
        ops.append({"op": "add_cube", "name": "status_lamp__" + n, "from": list(f), "to": list(t),
                    "parent": "status_lamp", "faces": faces})
    return ops


TEXTURES = ["integrity_matrix", "integrity_matrix_top", "integrity_matrix_bars", "field_glass", "module_iron",
            "status_lamp"]
EMISSION = {}


def _uid(*parts):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, "create_bulwark/proto/" + "/".join(parts)))


def write_bbmodel(variant, ops, out, tex_dir, lamp_png):
    textures = []
    for i, name in enumerate(TEXTURES):
        path = lamp_png if name == "status_lamp" else os.path.join(tex_dir, name + ".png")
        with open(path, "rb") as f:
            src = "data:image/png;base64," + base64.b64encode(f.read()).decode("ascii")
        textures.append({"uuid": _uid(variant, "tex", name), "name": "create_bulwark:block/" + name, "source": src,
                         "width": 16, "height": 16, "uv_width": 16, "uv_height": 16, "folder": "", "namespace": "",
                         "id": str(i), "particle": False, "use_as_default": False, "layers_enabled": False,
                         "sync_to_project": "", "render_mode": "default", "render_sides": "auto", "frame_time": 1,
                         "frame_order_type": "loop", "frame_order": "", "frame_interpolate": False, "visible": True,
                         "internal": True, "saved": False})
    groups, outliner, elements, by_name = [], [], [], {}
    for op in ops:
        if op["op"] == "add_group":
            g = {"name": op["name"], "uuid": _uid(variant, "group", op["name"]), "origin": [0, 0, 0],
                 "rotation": [0, 0, 0], "export": True, "visibility": True, "mirror_uv": False, "reset": False,
                 "color": 0, "autouv": 0, "shade": True, "locked": False}
            groups.append(g)
            node = {"uuid": g["uuid"], "isOpen": False, "children": []}
            outliner.append(node)
            by_name[op["name"]] = node
        else:
            f, t = op["from"], op["to"]
            e = {"name": op["name"], "box_uv": False, "rescale": False, "locked": False,
                 "light_emission": EMISSION.get(op["name"], 0), "render_order": "default",
                 "allow_mirror_modeling": True, "from": f, "to": t, "autouv": 0, "color": 0,
                 "origin": op.get("origin", [(f[0] + t[0]) / 2, (f[1] + t[1]) / 2, (f[2] + t[2]) / 2])}
            if "rotation" in op:
                e["rotation"] = op["rotation"]
            e["faces"] = op["faces"]
            e["type"] = "cube"
            e["uuid"] = _uid(variant, "cube", op["name"])
            elements.append(e)
            by_name[op["parent"]]["children"].append(e["uuid"])
    doc = {"meta": {"format_version": "5.0", "model_format": "java_block", "box_uv": False},
           "name": "integrity_matrix_" + variant, "model_identifier": "", "visible_box": [1, 1, 0],
           "resolution": {"width": 16, "height": 16}, "elements": elements, "groups": groups, "outliner": outliner,
           "textures": textures, "variable_placeholders": "", "variable_placeholder_buttons": [],
           "timeline_setups": [], "unhandled_root_fields": {}}
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    with open(out, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(doc, fh, separators=(",", ":"))
    print("wrote %s: %d cubes, %d groups" % (out, len(elements), len(groups)))


def build(variant):
    ops = [{"op": "add_group", "name": "integrity_matrix"}, {"op": "add_group", "name": "integrity_matrix_bars"}]
    ops += {"a": variant_a, "b": variant_b, "c": variant_c}[variant]()
    ops += lamp()
    return ops


def for_master(variant, index_map):
    ops = [{"op": "remove_node", "target": "integrity_matrix"}, {"op": "remove_node", "target": "integrity_matrix_bars"},
           {"op": "add_group", "name": "integrity_matrix"}, {"op": "add_group", "name": "integrity_matrix_bars"}]
    for op in {"a": variant_a, "b": variant_b, "c": variant_c}[variant]():
        op = json.loads(json.dumps(op))
        for face in op.get("faces", {}).values():
            if face.get("texture") is not None:
                face["texture"] = index_map[face["texture"]]
        ops.append(op)
    return ops


def main(argv):
    variant = argv[0]
    ops = build(variant)
    if "--master" in argv:
        idx = [int(v) for v in argv[argv.index("--master") + 1].split(",")]
        print(json.dumps(for_master(variant, dict(enumerate(idx))), separators=(",", ":")))
        return
    if "--write" in argv:
        i = argv.index("--write")
        write_bbmodel(variant, ops, argv[i + 1], argv[i + 2], argv[i + 3])
    else:
        print(json.dumps(ops, separators=(",", ":")))


if __name__ == "__main__":
    main(sys.argv[1:])
