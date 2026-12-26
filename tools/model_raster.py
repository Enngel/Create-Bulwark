import json
import math
import os
import sys

from PIL import Image, ImageDraw

SHADE = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}


def load(res, name):
    ns, path = ("create_bulwark", name) if ":" not in name else name.split(":", 1)
    with open(os.path.join(res, "assets", ns, "models", path + ".json"), encoding="utf-8") as f:
        m = json.load(f)
    return m


def texture(res, ref, textures, cache):
    while ref.startswith("#"):
        ref = textures.get(ref[1:], "")
    if ref in cache:
        return cache[ref]
    ns, path = ref.split(":", 1)
    im = Image.open(os.path.join(res, "assets", ns, "textures", path + ".png")).convert("RGBA")
    cache[ref] = im
    return im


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


NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def rot_y(p, deg):
    if not deg:
        return p
    a = math.radians(deg)
    x, y, z = p[0] - 8, p[1], p[2] - 8
    return (8 + x * math.cos(a) - z * math.sin(a), y, 8 + x * math.sin(a) + z * math.cos(a))


class Camera:
    def __init__(self, yaw=-35.0, pitch=30.0, scale=12.0, size=(320, 320)):
        self.cy, self.sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
        self.cp, self.sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
        self.scale = scale
        self.w, self.h = size

    def view(self, p):
        x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
        xr = x * self.cy + z * self.sy
        zr = -x * self.sy + z * self.cy
        yr = y * self.cp - zr * self.sp
        depth = y * self.sp + zr * self.cp
        return xr, yr, depth

    def screen(self, p):
        xr, yr, d = self.view(p)
        return (self.w / 2 + xr * self.scale, self.h / 2 - yr * self.scale, d)

    def facing_camera(self, n):
        return self.view((n[0] + 8, n[1] + 8, n[2] + 8))[2] > 1e-6


def render(res, parts, night=False, scale=12.0, marks=(), size=(320, 320), cam=None):
    cam = cam or Camera(scale=scale, size=size)
    img = Image.new("RGBA", size, (34, 36, 40, 255) if not night else (8, 9, 12, 255))
    draw = ImageDraw.Draw(img)
    cache = {}
    quads = []
    for name, ydeg in parts:
        m = load(res, name)
        textures = dict(m.get("textures", {}))
        for e in m.get("elements", []):
            emissive = "neoforge_data" in e and e["neoforge_data"].get("block_light", 0) > 0
            for d, face in e["faces"].items():
                n = rot_y(tuple(8 + c for c in NORMALS[d]), ydeg)
                n = (n[0] - 8, n[1], n[2] - 8)
                if not cam.facing_camera(n):
                    continue
                tex = texture(res, face["texture"], textures, cache)
                tw, th = tex.size
                u1, v1, u2, v2 = face.get("uv", [0, 0, 16, 16])
                nu = max(1, int(round(abs(u2 - u1))))
                nv = max(1, int(round(abs(v2 - v1))))
                shade = 1.0 if emissive else SHADE[d] * (0.25 if night else 1.0)
                for j in range(nv):
                    for i in range(nu):
                        tu = u1 + (u2 - u1) * (i + 0.5) / nu
                        tv = v1 + (v2 - v1) * (j + 0.5) / nv
                        c = tex.getpixel((min(tw - 1, int(tu * tw / 16)), min(th - 1, int(tv * th / 16))))
                        if c[3] < 8:
                            continue
                        corners = [rot_y(face_point(d, e["from"], e["to"], (i + a) / nu, (j + b) / nv), ydeg)
                                   for a, b in ((0, 0), (1, 0), (1, 1), (0, 1))]
                        pts = [cam.screen(p) for p in corners]
                        depth = sum(p[2] for p in pts) / 4
                        col = tuple(int(ch * shade) for ch in c[:3]) + (255,)
                        quads.append((depth, [(p[0], p[1]) for p in pts], col))
    quads.sort(key=lambda q: q[0])
    for _, pts, col in quads:
        draw.polygon(pts, fill=col)
    for mk in marks:
        sx, sy, _ = cam.screen(mk)
        r = max(2, scale * 0.35)
        draw.ellipse((sx - r, sy - r, sx + r, sy + r), outline=(255, 40, 200, 255), width=2)
    return img


def main(argv):
    res, out, spec = argv[0], argv[1], argv[2]
    night = "--night" in argv
    scale = float(argv[argv.index("--scale") + 1]) if "--scale" in argv else 12.0
    marks = []
    if "--mark" in argv:
        vals = [float(v) for v in argv[argv.index("--mark") + 1].split(",")]
        marks = [tuple(vals[i:i + 3]) for i in range(0, len(vals), 3)]
    parts = []
    for p in spec.split(","):
        name, _, y = p.partition("@")
        parts.append((name, int(y) if y else 0))
    size = (int(26 * scale), int(26 * scale))
    render(res, parts, night, scale, marks, size).save(out)
    print("wrote", out)


if __name__ == "__main__":
    main(sys.argv[1:])
