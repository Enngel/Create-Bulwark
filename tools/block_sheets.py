"""Contact sheets of the block models exactly as exported (offline visual regression and review; needs Pillow + numpy).

Reads the runtime JSON and atlases of one or two resource roots and draws them with Minecraft's face shading, nearest
texels and a real perspective from 10 blocks away (1080p, 70 degrees). It does not start the game: shaders, smooth
light and the field itself are not covered.

  python tools/block_sheets.py audit out.png [--only a,b] [--root resources]
        front | iso | iso lit at night | silhouette | from 10 blocks, one strip per block
  python tools/block_sheets.py compare out.png --before <resources of the old version> --only a,b
        the same strips, old above new
  python tools/block_sheets.py views out.png --only a [--lit]
        front, back, sides, top, bottom, iso, night and silhouettes of one block
  python tools/block_sheets.py diff --before <resources>
        lists the blocks whose drawn pixels changed (exit code 1 when any did)
BLOCKS says which models and partials make up each block at rest and lit; add a line for a new block.
"""
import argparse
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "src", "main", "resources").replace("\\", "/")
VIEWS = {"front": (0, 0, -1), "back": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "top": (0, 1, -1e-4), "bottom": (0, -1, -1e-4),
         "iso": (-1, 1.0, -1), "iso_e": (1, 1.0, -1), "iso_back": (1, 1.0, 1), "low": (-.6, .35, -1)}
_tex, _mod = {}, {}


def clear():
    _tex.clear(); _mod.clear()


def tex(ref, roots):
    k = (ref, roots)
    if k not in _tex:
        ns, p = ref.split(":", 1) if ":" in ref else ("minecraft", ref)
        for r in roots:
            f = "%s/assets/%s/textures/%s.png" % (r, ns, p)
            if os.path.exists(f):
                a = np.asarray(Image.open(f).convert("RGBA"), dtype=np.float32)
                _tex[k] = a[:a.shape[1]] if a.shape[0] > a.shape[1] and a.shape[0] % a.shape[1] == 0 and "machine" not in p else a
                break
        else:
            _tex[k] = np.full((16, 16, 4), 128, np.float32)
    return _tex[k]


def rotv(p, axis, deg, o):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    x, y, z = (p[i] - o[i] for i in range(3))
    if axis == "x": y, z = y * c - z * s, y * s + z * c
    elif axis == "y": x, z = x * c + z * s, -x * s + z * c
    else: x, y = x * c - y * s, x * s + y * c
    return [x + o[0], y + o[1], z + o[2]]


def quads(model, roots):
    k = (model, roots)
    if k in _mod: return _mod[k]
    for r in roots:
        f = "%s/assets/create_bulwark/models/%s.json" % (r, model)
        if os.path.exists(f): break
    m = json.load(open(f, encoding="utf-8")); T = m.get("textures", {})
    out = []
    for e in m.get("elements", []):
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        F = {"north": [(x1, y1, z0), (x0, y1, z0), (x1, y0, z0)], "south": [(x0, y1, z1), (x1, y1, z1), (x0, y0, z1)],
             "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z0)], "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z1)],
             "up": [(x0, y1, z0), (x1, y1, z0), (x0, y1, z1)], "down": [(x0, y0, z1), (x1, y0, z1), (x0, y0, z0)]}
        for d, fc in e["faces"].items():
            t = fc["texture"]
            while t.startswith("#"): t = T.get(t[1:], "minecraft:missingno")
            P = [list(p) for p in F[d]]
            if "rotation" in e:
                r = e["rotation"]; P = [rotv(p, r["axis"], r["angle"], r["origin"]) for p in P]
            out.append((P, tex(t, roots), fc.get("uv", [0, 0, 16, 16]), fc.get("rotation", 0), "neoforge_data" in e, fc.get("tintindex", -1)))
    _mod[k] = out
    return out


def shot(parts, view="iso", size=300, scale=24, night=False, roots=(RES,), target=(8, 8, 8), bg=None, persp=None, ss=2, flat=None):
    W = size * ss
    rgb = np.zeros((W, W, 3), np.float32); rgb[:] = bg or ((16, 17, 22) if night else (104, 108, 116))
    zb = np.full((W, W), 1e9, np.float32)
    T = np.array(target, float)
    if persp:
        eye = np.array(persp[0], float); f = T - eye
    else:
        f = -np.array(VIEWS[view] if isinstance(view, str) else view, float)
    f /= np.linalg.norm(f); r = np.cross(f, (0, 1, 0)); r /= np.linalg.norm(r); u = np.cross(r, f)
    g = (np.arange(W) + .5) / W * 2 - 1; sx, sy = np.meshgrid(g, -g)
    if persp:
        k = math.tan(math.radians(persp[1] / 2)); O = eye
        D = f + sx[..., None] * k * r + sy[..., None] * k * u
        def proj(p):
            v = np.array(p) - eye; w = v @ f; return (v @ r) / w / k, (v @ u) / w / k
    else:
        h = scale / 2; O = T - f * 300 + sx[..., None] * h * r + sy[..., None] * h * u; D = np.broadcast_to(f, (W, W, 3))
        def proj(p):
            v = np.array(p) - T; return (v @ r) / h, (v @ u) / h
    for name, o in parts:
        for P, tx, uv, ur, em, ti in quads(name, roots):
            P = [list(p) for p in P]
            if o.get("scale"):
                P = [[(p[i] - o["scale"][1][i]) * o["scale"][0][i] + o["scale"][1][i] for i in range(3)] for p in P]
            for rr in o.get("rots", []): P = [rotv(p, rr[0], rr[1], rr[2]) for p in P]
            off = o.get("off")
            if o.get("rot"): P = [rotv(p, *o["rot"]) for p in P]
            if off: P = [[p[i] + off[i] for i in range(3)] for p in P]
            if o.get("y"): P = [rotv(p, "y", -o["y"], (8, 8, 8)) for p in P]
            P = np.array(P, float); p0 = P[0]; e1 = P[1] - p0; e2 = P[2] - p0
            n = -np.cross(e1, e2); ln = np.linalg.norm(n)
            if ln < 1e-9: continue
            n /= ln
            c = [proj(q) for q in (p0, p0 + e1, p0 + e2, p0 + e1 + e2)]
            xs = [(a[0] + 1) / 2 * W for a in c]; ys = [(1 - a[1]) / 2 * W for a in c]
            xa, xb = max(0, int(min(xs)) - 1), min(W, int(max(xs)) + 2); ya, yb = max(0, int(min(ys)) - 1), min(W, int(max(ys)) + 2)
            if xa >= xb or ya >= yb: continue
            d = D[ya:yb, xa:xb]; oo = O if persp else O[ya:yb, xa:xb]
            dn = d @ n
            with np.errstate(all="ignore"):
                t = ((p0 - oo) @ n) / dn
                H = oo + t[..., None] * d - p0
                a = (H @ e1) / (e1 @ e1); b = (H @ e2) / (e2 @ e2)
                M = (dn < 0) & (a >= 0) & (a <= 1) & (b >= 0) & (b <= 1) & (t > 0) & (t < zb[ya:yb, xa:xb])
            if not M.any(): continue
            for _ in range((ur // 90) % 4): a, b = b, 1 - a
            th, tw = tx.shape[:2]
            ui = np.clip(((uv[0] + (uv[2] - uv[0]) * a[M]) / 16 * tw).astype(int), 0, tw - 1)
            vi = np.clip(((uv[1] + (uv[3] - uv[1]) * b[M]) / 16 * th).astype(int), 0, th - 1)
            px = tx[vi, ui]; ok = px[:, 3] > 25
            i = np.argmax(np.abs(n)); sh = (.6, (1.0 if n[1] > 0 else .5), .8)[i]
            k2 = 1.0 if em or o.get("glow") or o.get("tint") is not None else sh * (.14 if night else 1)
            col = px[:, :3] * k2
            if o.get("tint") is not None: col = col * np.array(o["tint"])
            if flat is not None: col = np.zeros_like(col) + flat
            yy, xx = np.nonzero(M); yy, xx = yy[ok] + ya, xx[ok] + xa
            rgb[yy, xx] = col[ok]; zb[yy, xx] = t[M][ok]
    im = Image.fromarray(np.clip(rgb, 0, 255).astype(np.uint8))
    return im.resize((size, size), Image.BOX if ss > 1 else Image.NEAREST)


def ten(parts, size=150, ang=35, night=False, roots=(RES,), dist=10, target=(8, 8, 8), fov=70):
    a = math.radians(ang); d = dist * 16
    eye = (8 - math.sin(a) * d, 26, 8 - math.cos(a) * d)
    vf = 2 * math.degrees(math.atan(math.tan(math.radians(fov / 2)) * size / 1080))
    return shot(parts, size=size, night=night, roots=roots, target=target, persp=(eye, vf), bg=(14, 15, 22) if night else (150, 180, 220), ss=2)


def silhouette(parts, view="front", size=140, scale=24, roots=(RES,), target=(8, 8, 8)):
    return shot(parts, view, size, scale, roots=roots, target=target, bg=(235, 236, 238), flat=20)


try:
    F1, F2 = ImageFont.truetype("arial.ttf", 13), ImageFont.truetype("arialbd.ttf", 18)
except OSError:
    F1 = F2 = ImageFont.load_default()


def grid(rows, out, title="", gap=6):
    W = max(sum(i.width + gap for _, i in r) for r in rows) + gap
    H = (30 if title else 4) + sum(max(i.height for _, i in r) + 22 for r in rows)
    s = Image.new("RGB", (W, H), (24, 25, 29)); d = ImageDraw.Draw(s); y = 4
    if title: d.text((8, 5), title, font=F2, fill=(232, 214, 160)); y = 30
    for r in rows:
        x = gap; h = max(i.height for _, i in r)
        for l, i in r:
            s.paste(i, (x, y + (h - i.height) // 2)); d.text((x + 2, y + h + 3), l, font=F1, fill=(180, 184, 190)); x += i.width + gap
        y += h + 22
    s.save(out, quality=90); print(out, s.size)
    return s


def b(n, **k): return ("block/" + n, k)
def lens(state, top):
    return b("status_lamp_" + state, off=(0, top - 15.98, 0), scale=((1.0025, 1, 1.0025), (8, 0, 8)))
def dials(): return [b("frequency_modulator_dial"), b("frequency_modulator_dial", off=(7, 0, 0)), b("frequency_modulator_needle")]
LOUV = [b("radiator_fins_louvre", off=(0, y, 0), y=q) for y in (3.5, 5.65, 7.8, 9.95) for q in (0, 180)]
BLOCKS = {
 "field_bus": ([b("field_bus_core"), b("field_bus_arm", y=90), b("field_bus_arm", y=270)],) * 2,
 "field_dynamo": ([b("field_dynamo"), lens("standby", 16)], [b("field_dynamo"), lens("active", 16), b("field_dynamo_glass_lit", glow=True)]),
 "field_energy_port": ([b("field_energy_port"), lens("standby", 12)],
                       [b("field_energy_port"), lens("active", 12)] + [b("field_energy_port_cap_lit", off=(x, 0, 0), glow=True) for x in (4.4, 0)]),
 "flywheel_capacitor": ([b("flywheel_capacitor_0"), b("flywheel_capacitor_ring")], [b("flywheel_capacitor_4"), b("flywheel_capacitor_ring")]),
 "lightning_collector": ([b("lightning_collector"), lens("standby", 3)],
                         [b("lightning_collector"), lens("active", 3)] + [b("lightning_collector_arc", off=(x, 0, 0), glow=True) for x in (0, -13.5)]),
 "integrity_matrix": ([b("integrity_matrix"), b("integrity_matrix_bars_0"), b("status_lamp_off")], [b("integrity_matrix"), b("integrity_matrix_bars_5"), b("status_lamp_active")]),
 "regenerator_coil": ([b("regenerator_coil"), b("regenerator_coil_windings_0")], [b("regenerator_coil"), b("regenerator_coil_windings_4")]),
 "radiator_fins": ([b("radiator_fins")] + LOUV, [b("radiator_fins"), b("radiator_fins_coil_hot")] + LOUV),
 "overcharge_coil": ([b("overcharge_coil"), lens("standby", 2)], [b("overcharge_coil"), lens("active", 2), b("overcharge_coil_charge", glow=True), b("overcharge_coil_tip", glow=True)]),
 "frequency_modulator": ([b("frequency_modulator"), b("status_lamp_off")] + dials(), [b("frequency_modulator"), b("status_lamp_active"), b("frequency_modulator_screen")] + dials()),
 "sector_distributor": ([b("sector_distributor"), b("sector_distributor_lamp_off")], [b("sector_distributor"), b("sector_distributor_lamp_active")]),
 "pattern_projector": ([b("pattern_projector"), b("pattern_projector_lamp_off"), b("pattern_projector_lens")], [b("pattern_projector"), b("pattern_projector_lamp_active"), b("pattern_projector_lens")]),
 "shape_lens": ([b("shape_lens")],) * 2,
 "field_architect_table": ([b("field_architect_table")], [b("field_architect_table"), b("field_architect_table_holo")]),
 "signal_interface": ([b("signal_interface"), b("signal_interface_lamp_off")], [b("signal_interface"), b("signal_interface_lamp_active")]),
 "threat_relay": ([b("threat_relay"), b("threat_relay_lamp_off"), b("threat_relay_dish")],
                  [b("threat_relay"), b("threat_relay_scope_lit"), b("threat_relay_lamp_active"), b("threat_relay_dish")]),
 "field_link": ([b("field_link"), b("field_link_off")], [b("field_link"), b("field_link_on")]),
 "field_impact_sensor": ([b("field_impact_sensor")], [b("field_impact_sensor_on")]),
 "field_analyzer": ([b("field_analyzer")],) * 2,
 "creative_field_cell": ([b("creative_field_cell"), b("creative_field_cell_lamp_off")], [b("creative_field_cell"), b("creative_field_cell_lamp_active")]),
 "mooring_coupler": ([b("mooring_coupler"), b("mooring_coupler_head"), b("mooring_coupler_glow", tint=(.3, .35, .4))],
                     [b("mooring_coupler"), b("mooring_coupler_head", off=(0, 0, -3)), b("mooring_coupler_glow", tint=(.61, .96, .63))]),
 "service_meter": ([b("service_meter"), b("service_meter_needle"), b("service_meter_flag"), b("service_meter_lamp", tint=(.94, .71, .12))],
                   [b("service_meter"), b("service_meter_needle", rot=("z", 75, (10, 8, 0))), b("service_meter_flag", rot=("x", -90, (8, 11.5, 5))),
                    b("service_meter_lamp", tint=(.31, .75, .37))]),
 "ward_plate": ([b("ward_plate"), b("ward_plate_glow", tint=(.11, .16, .2))],
                [b("ward_plate"), b("ward_plate_glow", tint=(.37, .85, 1)), b("ward_plate_fill", tint=(.37, .85, 1))]),
 "field_anchor": ([b("field_anchor"), b("field_anchor_core"), b("field_anchor_beacon", tint=(.12, .16, .2))],
                  [b("field_anchor"), b("field_anchor_core", glow=True), b("field_anchor_lit", glow=True), b("field_anchor_beacon", tint=(.5, .94, 1))]),
 "emergency_rack": ([b("emergency_rack")] + [b("emergency_rack_cell", off=(4 * i, 0, 0)) for i in range(4)],
                    [b("emergency_rack")] + [b("emergency_rack_cell", off=(4 * i, 0, 0)) for i in range(4)] + [b("emergency_rack_charge", off=(4 * i, 0, 0), tint=(.37, .85, 1)) for i in range(4)]),
}


def _reactor():
    around = (0, 90, 180, 270)
    drive = lambda up, y=0: [b("reactor_rod_drive", off=(0, y, 0)), b("reactor_rod_yoke", off=(0, y + up, 0))] + [b("reactor_vent", off=(0, y, 0), y=q) for q in around]
    cold, hot = (.16, .14, .13), (.88, .34, .11)
    core = lambda up: [b("reactor_fuel_channel"), b("reactor_fuel_pins", tint=(.95, .5, .2) if up else (.3, .26, .22)), b("reactor_core_glow", tint=hot if up else cold),
                       b("reactor_absorbers", off=(0, up, 0))]
    needle = lambda y, a, z=0: b("reactor_needle", rots=[("z", a, (8, 8, 8))], off=(4, y, -10.3 + z))
    console = lambda run, z=0: [b("field_reactor_console", off=(0, 0, z)), needle(3.4, 30 if run else -100, z), needle(-3.8, -40 if run else -100, z),
                                b("reactor_scram_handle", rots=[("x", 0 if run else 180, (8, 6, -1))], off=(0, 0, z)),
                                b("reactor_lamp", tint=(.31, .75, .37) if run else (.12, .14, .16), off=(0, 0, z))]
    def vessel(up):
        out = drive(up, 16) + [b("reactor_head_pipe", off=(0, 16, 0), y=q) for q in around] + core(up) + console(up > 0, -16)
        out += [b("reactor_window_light", y=q, tint=(.95, .5, .2) if up else cold) for q in around[1:]]
        for layer, y in (("base", -16), ("core", 0), ("head", 16)):
            out += [b("reactor_%s_corner" % layer, off=(-16, y, -16), y=q) for q in around]
            out += [b("reactor_%s_side" % layer, off=(0, y, -16), y=q) for q in around if layer != "core" or q]
        return out
    glow = lambda t: b("reactor_coupling_glow", tint=t)
    return {"reactor_casing": ([b("reactor_casing")], [b("reactor_casing")]), "field_reactor_console": (console(False), console(True)), "reactor_rod_drive": (drive(0), drive(7)), "reactor_fuel_channel": (core(0), core(7)),
            "reactor_fuel_injector": ([b("reactor_fuel_injector"), b("reactor_injector_ram")], [b("reactor_fuel_injector"), b("reactor_injector_ram", off=(0, 0, 3.5))]),
            "reactor_circulator": ([b("reactor_circulator"), b("reactor_impeller")], [b("reactor_circulator"), b("reactor_impeller", rots=[("x", 20, (8, 8, 8))])]),
            "reactor_field_coupling": ([b("reactor_field_coupling"), glow((.08, .14, .17))], [b("reactor_field_coupling"), glow((.37, .85, 1))]),
            "reactor_vessel": (vessel(0), vessel(5))}


BLOCKS.update(_reactor())
CENTER = {"medium_shield_generator": (8, 16, 8), "big_shield_generator": (8, 16, 8), "reactor_vessel": (8, 12, 8)}
ZOOM = {"reactor_vessel": 3.4, "medium_shield_generator": 1.7, "big_shield_generator": 2.3, "large_shield_generator": 2.6, "gigantic_shield_generator": 3.2}
for _n, _ring in (("small", 0), ("hull", 0), ("medium", 0), ("big", 1), ("large", 1), ("gigantic", 1)):
    _p = _n + "_shield_generator"
    _r = [b(_p), b(_p + "_core")] + ([b(_p + "_ring")] if _ring else [])
    BLOCKS[_p] = (_r, [_r[0], b(_p + "_core", glow=True)] + _r[2:] + [b(_p + "_lit", glow=True)])


def strip(name, roots, size=176):
    rest, lit = BLOCKS[name]
    target = CENTER.get(name, (8, 8, 8)); k = ZOOM.get(name, 1.0)
    n = sum(len(quads(m, roots)) for m, _ in rest)
    a = dict(roots=roots, target=target)
    return [("%s, %d quads" % (name, n), shot(rest, "front", int(size * .73), 20 * k, **a)), ("", shot(rest, "iso", size, 26 * k, **a)),
            ("", shot(lit, "iso_e", size, 26 * k, night=True, **a)), ("", silhouette(rest, "front", int(size * .57), 20 * k, **a)),
            ("", ten(rest, int(100 * k), **a))]


def views(name, roots, lit=False, size=230):
    p = BLOCKS[name][1 if lit else 0]
    a = dict(roots=roots, target=CENTER.get(name, (8, 8, 8))); k = 24 * ZOOM.get(name, 1.0)
    on = BLOCKS[name][1]
    return [[(v, shot(p, v, size, k, **a)) for v in ("front", "back", "west", "east", "top")],
            [(v, shot(p, v, size, k * 1.1, **a)) for v in ("iso", "iso_e", "iso_back", "low")] + [("bottom", shot(p, "bottom", size, k, **a))],
            [("night, lit", shot(on, "iso", size, k * 1.1, night=True, **a)), ("silhouette front", silhouette(p, "front", size, k, **a)),
             ("silhouette side", silhouette(p, "east", size, k, **a)), ("10 blocks", ten(p, 150, ang=20, **a)), ("10 blocks, corner", ten(p, 150, ang=45, **a)),
             ("10 blocks, night", ten(on, 150, night=True, **a))]]


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("mode", choices=("audit", "compare", "views", "diff"))
    ap.add_argument("out", nargs="?")
    ap.add_argument("--only", default="")
    ap.add_argument("--root", default=RES)
    ap.add_argument("--before")
    ap.add_argument("--lit", action="store_true")
    o = ap.parse_args(argv)
    names = [n for n in o.only.split(",") if n] or list(BLOCKS)
    new, old = (o.root,), (o.before,) if o.before else None
    if o.mode == "views":
        rows = views(names[0], new, o.lit)
    elif o.mode == "audit":
        s = [strip(n, new) for n in names]
        rows = [sum(s[i:i + 2], []) for i in range(0, len(s), 2)]
    else:
        if not old:
            ap.error("--before is needed")
        rows, changed = [], []
        for n in names:
            try:
                x = strip(n, old)
            except (FileNotFoundError, UnboundLocalError):
                print("new:", n)
                changed.append(n)
                continue
            y = strip(n, new)
            if any(np.any(np.asarray(i) != np.asarray(j)) for (_, i), (_, j) in zip(x, y)):
                changed.append(n)
            rows += [[("before: " + x[0][0], x[0][1])] + x[1:], [("after: " + y[0][0], y[0][1])] + y[1:]]
        if o.mode == "diff":
            print("changed:", ", ".join(changed) or "none")
            return 1 if changed else 0
    grid(rows, o.out)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
