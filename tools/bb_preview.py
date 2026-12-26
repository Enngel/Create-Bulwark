import base64
import io
import json
import os
import sys
import uuid

from PIL import Image

RES, OUT = sys.argv[1], sys.argv[2]
HOLO = sys.argv[3] if len(sys.argv) > 3 else None
A = os.path.join(RES, "assets", "create_bulwark")
os.makedirs(OUT, exist_ok=True)
NIGHT = 0.2
SPACING = 22


def load_model(name):
    with open(os.path.join(A, "models", name + ".json"), encoding="utf-8") as f:
        return json.load(f)


def tex_png(ref):
    ns, path = ref.split(":", 1)
    return os.path.join(RES, "assets", ns, "textures", path + ".png")


class Sheet:
    def __init__(self, night):
        self.night = night
        self.textures = []
        self.tex_index = {}
        self.elements = []
        self.outliner = []

    def texture(self, ref, tint=None, emissive=False, alpha=None):
        key = (ref, tint, emissive and self.night, alpha)
        if key in self.tex_index:
            return self.tex_index[key]
        im = Image.open(tex_png(ref)).convert("RGBA")
        px = im.load()
        for y in range(im.height):
            for x in range(im.width):
                r, g, b, a = px[x, y]
                if tint is not None:
                    r, g, b = r * ((tint >> 16) & 255) // 255, g * ((tint >> 8) & 255) // 255, b * (tint & 255) // 255
                if self.night and not emissive:
                    r, g, b = int(r * NIGHT), int(g * NIGHT), int(b * NIGHT * 1.25)
                if alpha is not None and a > 0:
                    a = int(a * alpha)
                px[x, y] = (r, g, b, a)
        buf = io.BytesIO()
        im.save(buf, "PNG")
        idx = len(self.textures)
        self.textures.append({
            "name": "%s%s" % (ref.split("/")[-1], "" if tint is None else "_%06x" % tint), "uuid": str(uuid.uuid4()),
            "width": im.width, "height": im.height, "uv_width": 16, "uv_height": 16, "id": str(idx),
            "render_mode": "emissive" if (emissive and self.night) else "default", "internal": True, "saved": True,
            "visible": True, "folder": "block", "namespace": "create_bulwark", "particle": False,
            "source": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()})
        self.tex_index[key] = idx
        return idx

    def add_model(self, model, dx, dz=0, yaw=0.0, yaw_origin=(8, 8, 8), tints=None, alpha=None):
        textures = model.get("textures", {})

        def resolve(t):
            seen = 0
            while t.startswith("#") and seen < 8:
                t = textures.get(t[1:], "")
                seen += 1
            return t

        for e in model["elements"]:
            emissive = "neoforge_data" in e
            rot = [0.0, 0.0, 0.0]
            origin = list(e.get("rotation", {}).get("origin", yaw_origin))
            if "rotation" in e:
                rot["xyz".index(e["rotation"]["axis"])] = e["rotation"]["angle"]
            if yaw:
                if "rotation" in e and e["rotation"]["axis"] != "y":
                    assert abs(origin[0] - yaw_origin[0]) < 1e-6 and abs(origin[2] - yaw_origin[2]) < 1e-6
                elif "rotation" not in e:
                    origin = [yaw_origin[0], origin[1], yaw_origin[2]]
                rot[1] += yaw
            faces = {}
            for side in ("north", "east", "south", "west", "up", "down"):
                f = e["faces"].get(side)
                if not f:
                    faces[side] = {"uv": [0, 0, 0, 0], "texture": None}
                    continue
                ref = resolve(f["texture"])
                tint = (tints or {}).get(ref)
                faces[side] = {"uv": f["uv"], "texture": self.texture(ref, tint, emissive, alpha)}
                if f.get("rotation"):
                    faces[side]["rotation"] = f["rotation"]
            u = str(uuid.uuid4())
            self.elements.append({
                "uuid": u, "name": e.get("name", "e"), "type": "cube", "box_uv": False, "rescale": False,
                "from": [e["from"][0] + dx, e["from"][1], e["from"][2] + dz],
                "to": [e["to"][0] + dx, e["to"][1], e["to"][2] + dz],
                "origin": [origin[0] + dx, origin[1], origin[2] + dz], "rotation": rot, "faces": faces,
                "export": True, "visibility": True, "color": 0, "autouv": 0})
            self.outliner.append(u)

    def add_mesh(self, name, verts, shade, dx, color, dz=0):
        levels = {}
        vkeys, faces = {}, {}
        for t in range(len(shade)):
            lvl = round(shade[t] * 4) / 4
            if lvl not in levels:
                c = color
                r, g, b = [int(((c >> s) & 255) * lvl) for s in (16, 8, 0)]
                im = Image.new("RGBA", (16, 16), (r, g, b, 200))
                buf = io.BytesIO()
                im.save(buf, "PNG")
                idx = len(self.textures)
                self.textures.append({"name": "holo_%d" % int(lvl * 100), "uuid": str(uuid.uuid4()), "width": 16,
                                      "height": 16, "uv_width": 16, "uv_height": 16, "id": str(idx),
                                      "render_mode": "emissive", "internal": True, "saved": True, "visible": True,
                                      "folder": "", "namespace": "", "particle": False,
                                      "source": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()})
                levels[lvl] = idx
            keys = []
            for k in range(3):
                i = t * 3 + k
                key = "v%d" % i
                vkeys[key] = [verts[i * 3] * 16 + dx, verts[i * 3 + 1] * 16, verts[i * 3 + 2] * 16 + dz]
                keys.append(key)
            faces["f%d" % t] = {"vertices": keys, "uv": {k: [8, 8] for k in keys}, "texture": levels[lvl]}
        u = str(uuid.uuid4())
        self.elements.append({"uuid": u, "name": name, "type": "mesh", "origin": [0, 0, 0], "rotation": [0, 0, 0],
                              "vertices": vkeys, "faces": faces, "export": True, "visibility": True, "color": 0})
        self.outliner.append(u)

    def save(self, path):
        m = {"meta": {"format_version": "5.0", "model_format": "free", "box_uv": False}, "name": os.path.basename(path)[:-8],
             "resolution": {"width": 16, "height": 16}, "elements": self.elements, "outliner": self.outliner,
             "textures": self.textures}
        with open(path, "w", encoding="utf-8") as f:
            json.dump(m, f)


def multipart(block, props):
    with open(os.path.join(A, "blockstates", block + ".json"), encoding="utf-8") as f:
        d = json.load(f)
    out = []
    if "multipart" in d:
        for part in d["multipart"]:
            w = part.get("when")
            if w is None or all(str(props.get(k)) == str(v) for k, v in w.items()):
                out.append(part["apply"]["model"].split(":")[1])
    else:
        key = ",".join("%s=%s" % kv for kv in sorted(props.items()))
        out.append(d["variants"][key]["model"].split(":")[1])
    return out


def sheet(name, cells):
    for night in (False, True):
        s = Sheet(night)
        for i, parts in enumerate(cells):
            for model, kw in parts:
                if model.startswith("mesh:"):
                    s.add_mesh(model, kw["v"], kw["shade"], i * SPACING, kw["color"])
                else:
                    s.add_model(load_model(model), i * SPACING, **kw)
        s.save(os.path.join(OUT, "%s_%s.bbmodel" % (name, "night" if night else "day")))


LAMPS = ["off", "standby", "active", "strained", "critical", "lockout"]
sheet("capacitor_charge", [[("block/flywheel_capacitor_%d" % c, {}), ("block/flywheel_capacitor_ring", {"yaw": 0, "yaw_origin": (8, 8.5, 8)})]
                           for c in range(5)])
sheet("status_lamp", [[(m, {}) for m in multipart("signal_interface", {"status": s})] for s in LAMPS])
sheet("matrix_bars", [[(m, {}) for m in multipart("integrity_matrix", {"status": "active" if k else "critical", "bars": k})]
                      for k in range(6)])
sheet("coil_heat", [[(m, {}) for m in multipart("regenerator_coil", {"heat": k})] for k in range(5)])
sheet("lamp_modules", [[(m, {}) for m in multipart(b, {"status": "active", "bars": 4})] for b in
                       ("integrity_matrix", "signal_interface", "threat_relay", "pattern_projector", "frequency_modulator",
                        "creative_field_cell")])
fly = [[("block/flywheel_capacitor_%d" % c, {}), ("block/flywheel_capacitor_ring", {"yaw": a, "yaw_origin": (8, 8.5, 8)})]
       for c, a in ((0, 0), (2, 33.75), (4, 67.5))]
dish = [[(m, {}) for m in multipart("threat_relay", {"status": "active"})] + [("block/threat_relay_dish", {"yaw": a, "yaw_origin": (8, 15.5, 8)})]
        for a in (0, 45, -90)]
sheet("moving_parts", fly + dish)
for night in (False, True):
    s_ = Sheet(night)
    for i, (a, b) in enumerate(((0, 0), (90, 45), (202.5, 315), (135, 135))):
        for mname in multipart("frequency_modulator", {"status": "active"}):
            s_.add_model(load_model(mname), i * SPACING)
        dial = load_model("block/frequency_modulator_dial")
        s_.add_model(dial, i * SPACING, yaw=a, yaw_origin=(4.5, 15, 8))
        s_.add_model(dial, i * SPACING + 7, yaw=b, yaw_origin=(4.5, 15, 8))
    s_.save(os.path.join(OUT, "modulator_dials_%s.bbmodel" % ("night" if night else "day")))

sheet("projector_lens", [[(m, {}) for m in multipart("pattern_projector", {"status": "active"})]
                         + [("block/pattern_projector_lens", {"tints": {"create_bulwark:block/status_lamp": c}})]
                         for c in (0xE4B763, 0x5FD3FF, 0xC86CFF)])

GLYPH_KINDS = ["sphere", "dome", "capsule", "rounded_box", "band", "cap", "wall", "hull", "cone"]
for night in (False, True):
    s = Sheet(night)
    for i, kind in enumerate(GLYPH_KINDS):
        u0, v0 = (i % 3) * 5, (i // 3) * 5
        quad = {"textures": {"g": "create_bulwark:block/shape_glyphs"}, "elements": [{
            "name": "glyph_" + kind, "from": [5.5, 5.5, -0.05], "to": [10.5, 10.5, 0.02],
            "neoforge_data": {"block_light": 15},
            "faces": {"north": {"uv": [u0, v0, u0 + 5, v0 + 5], "texture": "#g"}}}]}
        s.add_model(load_model("block/shape_lens"), i * SPACING)
        s.add_model(quad, i * SPACING, tints={"create_bulwark:block/shape_glyphs": 0x7FD8F5})
    s.save(os.path.join(OUT, "lens_glyphs_%s.bbmodel" % ("night" if night else "day")))

if HOLO and os.path.isdir(HOLO):
    holo_cells = [[("block/field_architect_table", {}), ("block/field_architect_table_holo", {})]]
    for f in sorted(os.listdir(HOLO)):
        d = json.load(open(os.path.join(HOLO, f)))
        holo_cells.append([("block/field_architect_table", {}),
                           ("mesh:" + d["kind"], {"v": d["v"], "shade": d["shade"], "color": 0x5FD3FF})])
    sheet("hologram", holo_cells)
print("previews in", OUT)

if len(sys.argv) > 4:
    OLD = os.path.join(sys.argv[4], "assets", "create_bulwark")
    def old_model(name):
        with open(os.path.join(OLD, "models", name + ".json"), encoding="utf-8") as f:
            m = json.load(f)
        while "parent" in m and m["parent"].startswith("create_bulwark:") and "elements" not in m:
            with open(os.path.join(OLD, "models", m["parent"].split(":")[1] + ".json"), encoding="utf-8") as f:
                p = json.load(f)
            p["textures"] = dict(p.get("textures", {}), **m.get("textures", {}))
            m = p
        return m
    pairs = [
        (["block/integrity_matrix"], [(m, {}) for m in multipart("integrity_matrix", {"status": "active", "bars": 4})]),
        (["block/regenerator_coil"], [(m, {}) for m in multipart("regenerator_coil", {"heat": 2})]),
        (["block/signal_interface"], [(m, {}) for m in multipart("signal_interface", {"status": "strained"})]),
        (["block/threat_relay"], [(m, {}) for m in multipart("threat_relay", {"status": "active"})]
         + [("block/threat_relay_dish", {"yaw": 35, "yaw_origin": (8, 15.5, 8)})]),
        (["block/pattern_projector"], [(m, {}) for m in multipart("pattern_projector", {"status": "active"})]
         + [("block/pattern_projector_lens", {"tints": {"create_bulwark:block/status_lamp": 0x5FD3FF}})]),
        (["block/flywheel_capacitor_3"], [("block/flywheel_capacitor_3", {}), ("block/flywheel_capacitor_ring", {"yaw": 20, "yaw_origin": (8, 8.5, 8)})]),
        (["block/frequency_modulator"], [(m, {}) for m in multipart("frequency_modulator", {"status": "standby"})]),
    ]
    for night in (False, True):
        sb, sa = Sheet(night), Sheet(night)
        for i, (old, new) in enumerate(pairs):
            for m in old:
                sb.add_model(old_model(m), i * SPACING)
            for m, kw in new:
                sa.add_model(load_model(m), i * SPACING, **kw)
        sb.save(os.path.join(OUT, "before_%s.bbmodel" % ("night" if night else "day")))
        sa.save(os.path.join(OUT, "after_%s.bbmodel" % ("night" if night else "day")))
    print("before/after written")
