import json
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFont

NS = "create_bulwark"
SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}
NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0),
           "down": (0, -1, 0)}
BG_DAY = (38, 40, 45, 255)
BG_NIGHT = (9, 10, 13, 255)
INK = (232, 214, 160, 255)
INK2 = (160, 164, 172, 255)

VIEWS = {
    "front": ((0, 0, 1), (0, 1, 0)),
    "back": ((0, 0, -1), (0, 1, 0)),
    "left": ((-1, 0, 0), (0, 1, 0)),
    "right": ((1, 0, 0), (0, 1, 0)),
    "top": ((0, -1, 0), (0, 0, -1)),
    "bottom": ((0, 1, 0), (0, 0, 1)),
}


def _norm(v):
    n = math.sqrt(sum(c * c for c in v))
    return tuple(c / n for c in v)


def _cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def _dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def camera(name):
    if name in VIEWS:
        d, u = VIEWS[name]
        if name == "left":
            d = (1, 0, 0)
        elif name == "right":
            d = (-1, 0, 0)
    else:
        if name == "iso":
            yaw, pitch = 45.0, 35.264
        elif name == "three-quarter":
            yaw, pitch = 30.0, 25.0
        else:
            yaw, pitch = (float(v) for v in name.split(","))
        y, p = math.radians(yaw), math.radians(pitch)
        d = (math.sin(y) * math.cos(p), -math.sin(p), math.cos(y) * math.cos(p))
        u = (math.sin(y) * math.sin(p), math.cos(p), math.cos(y) * math.sin(p))
    d, u = _norm(d), _norm(u)
    return d, u, _cross(d, u)


class Models:
    def __init__(self, roots):
        self.roots = roots
        self.tex_cache = {}

    def _find(self, rel):
        for r in self.roots:
            p = os.path.join(r, rel)
            if os.path.exists(p):
                return p
        raise FileNotFoundError(rel)

    def model(self, name):
        ns, path = (NS, name) if ":" not in name else name.split(":", 1)
        with open(self._find(os.path.join("assets", ns, "models", path + ".json")), encoding="utf-8") as f:
            m = json.load(f)
        parent = m.get("parent", "")
        if "elements" not in m and parent.startswith(NS + ":"):
            p = self.model(parent)
            tex = dict(p.get("textures", {}))
            tex.update(m.get("textures", {}))
            p["textures"] = tex
            return p
        return m

    def texture(self, ref, textures):
        seen = 0
        while ref.startswith("#") and seen < 8:
            ref = textures.get(ref[1:], "")
            seen += 1
        if ref not in self.tex_cache:
            ns, path = ref.split(":", 1)
            im = Image.open(self._find(os.path.join("assets", ns, "textures", path + ".png"))).convert("RGBA")
            w = im.size[0]
            self.tex_cache[ref] = im.crop((0, 0, w, w))
        return self.tex_cache[ref]


def face_point(d, f, t, u, v):
    x0, y0, z0 = f
    x1, y1, z1 = t
    if d == "north":
        return (x1 + (x0 - x1) * u, y1 + (y0 - y1) * v, z0)
    if d == "south":
        return (x0 + (x1 - x0) * u, y1 + (y0 - y1) * v, z1)
    if d == "west":
        return (x0, y1 + (y0 - y1) * v, z0 + (z1 - z0) * u)
    if d == "east":
        return (x1, y1 + (y0 - y1) * v, z1 + (z0 - z1) * u)
    if d == "up":
        return (x0 + (x1 - x0) * u, y1, z0 + (z1 - z0) * v)
    return (x0 + (x1 - x0) * u, y0, z1 + (z0 - z1) * v)


def rotate(p, rot):
    if not rot:
        return p
    a = math.radians(rot["angle"])
    o = rot["origin"]
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    c, s = math.cos(a), math.sin(a)
    if rot["axis"] == "y":
        x, z = x * c + z * s, -x * s + z * c
    elif rot["axis"] == "x":
        y, z = y * c - z * s, y * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def quads(models, parts, explode=0.0):
    out = []
    for name in parts:
        m = models.model(name)
        textures = dict(m.get("textures", {}))
        for e in m.get("elements", []):
            emissive = e.get("neoforge_data", {}).get("block_light", 0) > 0
            rot = e.get("rotation")
            off = (0, 0, 0)
            if explode:
                c = [(a + b) / 2 - 8 for a, b in zip(e["from"], e["to"])]
                off = tuple(v * explode for v in c)
            for d, face in e["faces"].items():
                tex = models.texture(face["texture"], textures)
                tw, th = tex.size
                u1, v1, u2, v2 = face.get("uv", [0, 0, 16, 16])
                frot = face.get("rotation", 0)
                nu = max(1, int(round(abs(u2 - u1))))
                nv = max(1, int(round(abs(v2 - v1))))
                for j in range(nv):
                    for i in range(nu):
                        fu, fv = (i + 0.5) / nu, (j + 0.5) / nv
                        for _ in range(frot // 90):
                            fu, fv = fv, 1 - fu
                        tu = u1 + (u2 - u1) * fu
                        tv = v1 + (v2 - v1) * fv
                        col = tex.getpixel((min(tw - 1, int(tu * tw / 16)), min(th - 1, int(tv * th / 16))))
                        if col[3] < 8:
                            continue
                        pts = [face_point(d, e["from"], e["to"], (i + a) / nu, (j + b) / nv)
                               for a, b in ((0, 0), (1, 0), (1, 1), (0, 1))]
                        pts = [tuple(c + o for c, o in zip(rotate(p, rot), off)) for p in pts]
                        out.append((pts, col, d, emissive, rot))
    return out


def render(models, parts, view, size=240, night=False, explode=0.0, zoom=1.0, center=(8, 8, 8)):
    d, u, r = camera(view)
    img = Image.new("RGBA", (size, size), BG_NIGHT if night else BG_DAY)
    draw = ImageDraw.Draw(img)
    scale = size / (28.0 if explode else 22.0) * zoom
    prims = []
    for pts, col, face, emissive, rot in quads(models, parts, explode):
        n = rotate(tuple(8 + c for c in NORMALS[face]), {"angle": rot["angle"], "axis": rot["axis"],
                                                          "origin": [8, 8, 8]} if rot else None)
        n = (n[0] - 8, n[1] - 8, n[2] - 8)
        if _dot(n, d) >= -1e-6:
            continue
        shade = 1.0 if emissive else SHADE[face] * (0.22 if night else 1.0)
        scr = []
        depth = 0.0
        for p in pts:
            q = (p[0] - center[0], p[1] - center[1], p[2] - center[2])
            scr.append((size / 2 + _dot(q, r) * scale, size / 2 - _dot(q, u) * scale))
            depth += -_dot(q, d)
        prims.append((depth / 4, scr, tuple(int(ch * shade) for ch in col[:3]) + (255,)))
    prims.sort(key=lambda q: q[0])
    for _, scr, col in prims:
        draw.polygon(scr, fill=col)
    return img


def overlay_front(img, rects, values, size):
    scale = size / 22.0
    px = img.load()
    for (x0, x1, y0, y1), (a, rgb) in zip(rects, values):
        if a <= 0.01:
            continue
        r, g, b = int(rgb[0:2], 16), int(rgb[2:4], 16), int(rgb[4:6], 16)
        sx0 = int(round(size / 2 - (x1 - 8) * scale))
        sx1 = int(round(size / 2 - (x0 - 8) * scale))
        sy0 = int(round(size / 2 - (y1 - 8) * scale))
        sy1 = int(round(size / 2 - (y0 - 8) * scale))
        for yy in range(max(0, sy0), min(size, sy1)):
            for xx in range(max(0, sx0), min(size, sx1)):
                c = px[xx, yy]
                px[xx, yy] = (min(255, c[0] + int(r * a)), min(255, c[1] + int(g * a)), min(255, c[2] + int(b * a)), 255)
    return img


def animation_strip(models, anim, f_small):
    import csv
    with open(anim["csv"], encoding="utf-8") as fh:
        rows = {int(r["tick"]): r for r in csv.DictReader(fh)}
    frames = []
    for t in anim["frames"]:
        r = rows[t]
        img = render(models, anim["parts"], "front", 120, night=anim.get("night", False))
        vals = [(float(r["s%d" % i]), r["c%d" % i]) for i in range(len(anim["slots"]))]
        rects = list(anim["slots"])
        if anim.get("crystal"):
            rects.append(anim["crystal"])
            vals.append((float(r["crystal"]), r["crystal_c"]))
        frames.append(labelled(overlay_front(img, rects, vals, 120), "t=%d" % t, f_small))
    return row(frames)


def font(size):
    try:
        return ImageFont.load_default(size)
    except TypeError:
        return ImageFont.load_default()


def labelled(img, text, f):
    out = Image.new("RGBA", (img.width, img.height + 18), (0, 0, 0, 0))
    out.paste(img, (0, 0))
    ImageDraw.Draw(out).text((4, img.height + 2), text, fill=INK2, font=f)
    return out


def row(images, gap=8, bg=(24, 25, 29, 255)):
    w = sum(i.width for i in images) + gap * (len(images) + 1)
    h = max(i.height for i in images) + gap * 2
    out = Image.new("RGBA", (w, h), bg)
    x = gap
    for i in images:
        out.alpha_composite(i, (x, gap))
        x += i.width + gap
    return out


def sheet(spec):
    models = Models(spec["roots"])
    f_small, f_big = font(13), font(22)
    parts = spec["parts"]
    sections = []
    ortho = [labelled(render(models, parts, v, 200), v, f_small)
             for v in ("front", "back", "left", "right", "top", "bottom")]
    sections.append(("Orthographic views (front = north face, -Z)", row(ortho)))
    persp = [labelled(render(models, parts, "iso", 300), "isometric", f_small),
             labelled(render(models, parts, "three-quarter", 300), "three-quarter", f_small),
             labelled(render(models, parts, "iso", 300, explode=0.9), "exploded (elements pushed from the centre)",
                      f_small),
             labelled(render(models, parts, "three-quarter", 300, zoom=2.2, center=(4, 9, 4)),
                      "close-up", f_small)]
    sections.append(("Isometric, three-quarter, exploded, close-up", row(persp)))
    if spec.get("states"):
        day = [labelled(render(models, s["parts"], "three-quarter", 170), s["label"], f_small) for s in spec["states"]]
        night = [labelled(render(models, s["parts"], "three-quarter", 170, night=True), s["label"], f_small)
                 for s in spec["states"]]
        sections.append(("States by day", row(day)))
        sections.append(("States by night (only emissive faces keep their colour; no bloom, as in game)", row(night)))
    for anim in spec.get("animations", []):
        sections.append((anim["label"], animation_strip(models, anim, f_small)))
    width = max(s[1].width for s in sections) + 32
    notes = spec.get("notes", [])
    height = 70 + 18 * len(notes) + sum(s[1].height + 34 for s in sections) + 16
    out = Image.new("RGBA", (width, height), (18, 19, 22, 255))
    dr = ImageDraw.Draw(out)
    dr.text((16, 14), spec["title"], fill=INK, font=f_big)
    y = 50
    for line in notes:
        dr.text((16, y), line, fill=INK2, font=f_small)
        y += 18
    y += 12
    for title, img in sections:
        dr.text((16, y), title, fill=INK, font=f_small)
        out.alpha_composite(img, (16, y + 20))
        y += img.height + 34
    os.makedirs(os.path.dirname(os.path.abspath(spec["out"])), exist_ok=True)
    out.convert("RGB").save(spec["out"], optimize=True)
    print("ref_sheet:", spec["out"], out.size)


if __name__ == "__main__":
    with open(sys.argv[1], encoding="utf-8") as fh:
        sheet(json.load(fh))
