import json
import os
import sys

NS = "create_bulwark"
ROOT = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
OUT = os.path.join(ROOT, "assets", NS, NS, "identity")
WEAK = "#FFC46B"
n = 0


def L(t, **kw):
    d = {"type": "%s:%s" % (NS, t)}
    d.update(kw)
    return d


def weak_tint(base=0.06, rise=0.32):
    return L("fill", id="weak_zone", color=WEAK, blend="additive", mask="zone", mask_min=0.15, mask_max=0.9,
             opacity="%s + %s * (1 - integrity_pct)" % (base, rise), emissive=0.9,
             pulse={"speed": 0.35, "amplitude": 0.15})


def weak_hit(radius=2.2, extra=()):
    fx = [{"type": "hex_flash", "radius": radius, "color": WEAK, "duration": 8, "intensity": 1.6},
          {"type": "ripple", "radius": radius * 1.6, "speed": 9, "thickness": 0.5, "color": WEAK, "duration": 12,
           "intensity": 1.1}]
    fx.extend(extra)
    return {"on": "weak_zone_hit", "effects": fx}


def heal(coord, duration=26, reverse=False, width=0.09, color="#D8FFF0"):
    return {"on": "recharge_start", "effects": [
        {"type": "coord_wave", "coord": coord, "duration": duration, "width": width, "color": color,
         "intensity": 0.75, "reverse": reverse}]}


def full(coord, duration=12, color="#FFFFFF"):
    return {"on": "recharge_full", "effects": [
        {"type": "coord_wave", "coord": coord, "duration": duration, "width": 0.16, "color": color, "intensity": 0.55}]}


EDGE = {"color": "style", "opacity": 0.85, "ground": 0.9, "emissive": 1.0}

PERK = {k: i for i, k in enumerate([
    "none", "rebound", "hit_cap", "deep_skirt", "sentry", "hearth", "second_dawn", "cool_hits", "elastic", "memory", "feather",
    "chain_blast", "ram_energy", "slipstream", "dock", "silent"])}


def P(ability, t, rest, work, **kw):
    when = "perk == %d" % PERK[ability]
    if not rest:
        when += " && perk_level > 0.02"
    return L(t, id="perk_" + ability, visible_when=when, opacity="%s + %s * perk_level" % (rest, work), **kw)


DOME_PERKS = [
    P("hit_cap", "ribs", 0.3, 0.6, color="style", mapping="axial", count=32, line_width=0.09, cell_size=3.0,
      mask="contact", mask_min=0.55, mask_max=0.8, emissive=0.9),
    P("deep_skirt", "brick_plates", 0.45, 0.5, color="#C9A77A", cell_size=1.6, line_width=0.07, mask="contact", mask_min=0.45,
      mask_max=0.75, emissive=0.7),
    P("sentry", "scanline", 0, 0.38, color="#FFF2B0", coord="azimuth", speed=0.22, width=0.035, emissive=1.0),
    P("hearth", "caustics", 0.03, 0.15, color="#FFB066", cell_size=5.0, scroll=[0.0, -0.012], emissive=0.9),
    P("second_dawn", "ribs", 0, 0.6, color="#FFD36B", mapping="axial", count=16, line_width=0.12, cell_size=3.0,
      band="polar", band_center=0.1, band_width=0.16, emissive=1.0),
]
BUBBLE_PERKS = [
    P("rebound", "specular", 0.4, 0.6, color="#E8F0FF", power=18, emissive=1.0),
    P("cool_hits", "bands", 0.1, 0.55, color="#8FE6FF", mapping="axial", count=1, line_width=0.03, cell_size=2.2,
      scroll=[0, 0.12], emissive=0.9),
    P("elastic", "noise_flow", 0, 0.8, color="#C08BFF", cell_size=3.2, scroll=[0.03, 0.05], emissive=1.0),
    P("memory", "tri_lattice", 0, 0.25, color="#7DFFB8", cell_size=1.8, line_width=0.05, emissive=0.9),
    P("feather", "caustics", 0.05, 0.3, color="#FFFFFF", cell_size=2.4, scroll=[0.004, 0.02], emissive=0.7),
]
HULL_PERKS = [
    P("chain_blast", "hex_lattice", 0, 0.75, color="#FFB04D", cell_size=1.6, line_width=0.09, emissive=1.0),
    P("ram_energy", "brick_plates", 0.13, 0.85, color="#7FA8FF", cell_size=2.4, line_width=0.08, emissive=0.8),
    P("slipstream", "bands", 0, 0.5, color="#BFE9FF", line_width=0.05, cell_size=1.3, scroll=[0, 0.7], emissive=1.0),
    P("dock", "bands", 0, 0.42, color="#7DF0A0", line_width=0.08, cell_size=4.0, scroll=[0, 0.1], emissive=0.9),
]

IDENTITIES = {
    "dome": {
        "description": "Familiar hemisphere: the style's cells, a finished glowing ground line, a quiet seam grid; the rim agitates as integrity falls.",
        "reveal": {"coord": "polar", "duration": 24, "ease": "ease_out_cubic"},
        "layers": [
            L("ribs", id="meridians", color="style", mapping="axial", count=8, line_width=0.04, cell_size=3.0,
              opacity=0.18, mask="polar", mask_min=0.12, mask_max=0.4, emissive=0.8),
            L("fresnel_rim", id="base_glow", color="style", power=2.6, opacity=0.14, mask="contact", mask_min=0.0,
              mask_max=0.8),
            weak_tint(),
            *DOME_PERKS,
        ],
        "edge": {"color": "style", "opacity": 0.64, "ground": 0.5, "emissive": 0.9},
        "weak_zone": {"flare": 1.6},
        "reactions": [weak_hit(), heal("polar", 30), full("polar")],
    },
    "bubble": {
        "description": "Closed sphere: smooth body, a soft double rim with a cool inner tint and a warm outer halo; boots by expanding evenly.",
        "reveal": {"coord": "polar", "duration": 16, "scale_from": 0.55, "ease": "ease_out_back"},
        "style_opacity": 0.85,
        "layers": [
            L("fresnel_rim", id="film_violet", color="#D9CDE7", power=4.0, opacity=0.18, emissive=0.8),
            L("fresnel_rim", id="film_green", color="#B5E2D7", power=6.0, opacity=0.15, emissive=0.8),
            L("fresnel_rim", id="inner_rim", color="style", power=8.0, opacity=0.30, emissive=1.0),
            L("caustics", id="sheen", color="#FFFFFF", cell_size=4.0, opacity=0.07, scroll=[0.012, 0.006]),
            *BUBBLE_PERKS,
        ],
        "edge": {"color": "style", "opacity": 0.85, "ground": 0.45, "emissive": 1.0},
        "reactions": [
            {"on": "hit", "effects": [{"type": "dent", "radius": 3.0, "depth": "clamp(strength * 0.006, 0.08, 0.45)",
                                       "duration": 22}]},
            heal("polar", 22), full("polar"),
        ],
    },
    "hull_skin": {
        "rim_sharpen": 1.6,
        "description": "Tight film on the hull: a cool transparent coating, a bright silhouette, panel seams and a slow glint that shows it is running. Hits reveal a local patch.",
        "reveal": {"coord": "height", "duration": 18},
        "style_opacity": 0.8,
        "base_opacity": 0.13,
        "layers": [
            L("fresnel_rim", id="silhouette", color="#A4CAD8", power=4.2, opacity=0.46),
            L("grid", id="seams", color="style", cell_size=2.4, line_width=0.034, opacity=0.21, emissive=0.8, far=0),
            L("bands", id="glint", color="style", cell_size=11.0, line_width=0.045, opacity=0.2, scroll=[0, 0.035], emissive=0.9),
            L("ripple_field", id="contact_wave", color="#C9DBE7", opacity=0.45, far=0),
            *HULL_PERKS,
        ],
        "edge": EDGE,
        "reactions": [
            {"on": "hit", "effects": [{"type": "ripple", "radius": 4.6, "speed": 6.5, "thickness": 0.55,
                                       "color": "#CADCE5", "duration": 18, "intensity": 1.0}]},
            heal("height", 22), full("height"),
        ],
    },
    "bastion_wall": {
        "rim_sharpen": 2.0,
        "description": "Aimed flat panel: strong frame, two pylon beams at the sides, wide slow scanlines, brighter base; builds from the pylons inward.",
        "reveal": {"coord": "polar", "duration": 22, "ease": "ease_in_out_cubic"},
        "layers": [
            L("ribs", id="pylons", color="style", mapping="axial", count=1, line_width=0.035, cell_size=1.0,
              opacity=0.45, emissive=0.88),
            L("bands", id="courses", color="#A0BBC4", mapping="axial", count=1, line_width=0.055, cell_size=1.7,
              opacity=0.17, scroll=[0, 0.06], emissive=0.7),
            L("fill", id="footing", color="style", blend="additive", opacity=0.15, mask="contact", mask_min=0.0,
              mask_max=1.0),
            weak_tint(0.05, 0.28),
        ],
        "edge": {"color": "style", "opacity": 0.81, "ground": 0.59, "emissive": 0.95},
        "weak_zone": {"flare": 1.8},
        "reactions": [
            {"on": "hit", "effects": [{"type": "dent", "radius": 3.5, "depth": "clamp(strength * 0.004, 0.06, 0.4)",
                                       "duration": 20},
                                      {"type": "scorch", "radius": 2.3, "duration": 36, "color": "#C4AB83", "intensity": 0.38}]},
            weak_hit(2.6), heal("polar", 26), full("polar"),
        ],
    },
    "lance": {
        "description": "Forward spear: spines converging on the tip, dense near the emitter and thinning forward, pulses flowing to the tip; weak base rim.",
        "reveal": {"coord": "axial", "duration": 18, "ease": "ease_out_cubic"},
        "layers": [
            L("ribs", id="spines", color="style", mapping="axial", count=8, line_width=0.052, cell_size=1.0,
              opacity=0.29, emissive=0.89),
            L("bands", id="flow", color="style", mapping="axial", count=1, line_width=0.06, cell_size=1.4,
              opacity=0.18, scroll=[0, -0.5], mask="polar", mask_min=0.05, mask_max=0.6, emissive=0.82),
            L("fill", id="root", color="style", blend="additive", opacity=0.1, mask="polar", mask_min=0.45, mask_max=1.0),
            weak_tint(),
        ],
        "edge": {"color": "style", "opacity": 0.68, "ground": 0.55, "emissive": 0.9},
        "weak_zone": {"flare": 1.7},
        "reactions": [
            {"on": "hit", "effects": [{"type": "coord_wave", "coord": "axial", "duration": 12, "width": 0.1,
                                       "color": "#B9CEDA", "intensity": 0.48, "reverse": True}]},
            weak_hit(), heal("axial", 22), full("axial"),
        ],
    },
    "capsule": {
        "description": "Long capsule: longitudinal rails on the body, a ring where each end cap starts, amber caps when damaged; lengthwise activation.",
        "reveal": {"coord": "axial", "duration": 26, "ease": "ease_in_out_sine"},
        "layers": [
            L("ribs", id="rails", color="style", mapping="axial", count=6, line_width=0.05, cell_size=1.0,
              opacity=0.27, mask="zone", mask_min=0.1, mask_max=0.6, mask_invert=1, emissive=0.9),
            L("scanline", id="cap_rings", color="#B6CDCF", coord="zone", speed=0, offset=0.18, width=0.082, opacity=0.31),
            L("scanline", id="travel", color="style", coord="axial", speed=0.095, width=0.075, opacity=0.16),
            weak_tint(),
        ],
        "edge": EDGE,
        "weak_zone": {"flare": 1.8},
        "reactions": [weak_hit(2.6),
                      {"on": "weak_zone_hit", "effects": [
                          {"type": "dent", "radius": 2.2, "depth": 0.10, "duration": 13}]},
                      heal("axial", 30), full("axial")],
    },
    "aegis_umbrella": {
        "description": "Upward canopy: radial ribs from the crown, the open lower rim as the brightest finished line, open sides; opens from the centre out.",
        "reveal": {"coord": "polar", "duration": 22, "ease": "ease_out_cubic"},
        "layers": [
            L("ribs", id="ribs", color="style", mapping="axial", count=12, line_width=0.045, cell_size=1.0,
              opacity=0.30, mask="polar", mask_min=0.06, mask_max=0.3, emissive=0.9),
            L("scanline", id="crown", color="#D7C8AA", coord="polar", speed=0, offset=0.02, width=0.083, opacity=0.24),
            weak_tint(0.05, 0.3),
        ],
        "edge": {"color": "style", "opacity": 0.78, "ground": 0.59, "emissive": 0.9},
        "weak_zone": {"flare": 1.7},
        "reactions": [weak_hit(), heal("polar", 28), full("polar")],
    },
    "ring_barrier": {
        "description": "Ground-level band: a palisade of vertical strands that fade toward the open top, a bright ground line, a pulse running round.",
        "reveal": {"coord": "axial", "duration": 20, "ease": "ease_out_cubic"},
        "layers": [
            L("ribs", id="strands", color="style", mapping="axial", count=20, line_width=0.073, cell_size=1.0,
              opacity=0.34, mask="axial", mask_min=0.55, mask_max=1.0, mask_invert=1, emissive=0.9),
            L("scanline", id="patrol", color="#C5ADB0", coord="azimuth", speed=0.11, width=0.063, opacity=0.22),
            weak_tint(0.05, 0.28),
        ],
        "edge": {"color": "style", "opacity": 0.70, "ground": 0.68, "emissive": 0.94},
        "weak_zone": {"flare": 1.7},
        "reactions": [weak_hit(), heal("axial", 26), full("azimuth", 18)],
    },
    "layered_shell": {
        "description": "Two nested shells: an outer one with large framed openings, a dimmer finer inner one drifting the other way; the outer one breaks away on layer loss.",
        "reveal": {"coord": "emitter", "duration": 28, "ease": "ease_out_cubic"},
        "inner_shell": {"opacity": 0.6},
        "style_opacity": 0.8,
        "layers": [
            L("grid", id="outer_frames", color="style", cell_size=3.5, line_width=0.045, opacity=0.27, shell=0,
              emissive=0.9),
            L("hex_lattice", id="inner_mesh", color="#AFC9C6", cell_size=0.85, line_width=0.06, opacity=0.19, shell=1,
              scroll=[-0.03, 0.02]),
        ],
        "edge": EDGE,
        "reactions": [
            {"on": "layer_lost", "effects": [
                {"type": "ripple", "radius": 12, "speed": 14, "thickness": 0.9, "color": "#FFFFFF", "duration": 20,
                 "intensity": 0.5},
                {"type": "shatter", "fragments": 40}]},
            heal("emitter", 30), full("emitter"),
        ],
    },
    "mirror_shell": {
        "description": "Reflective shell: a calm body with hard specular highlights and a slow horizon band sliding round; a reflect gathers into a point and streaks back.",
        "reveal": {"coord": "polar", "duration": 18},
        "style_opacity": 0.55,
        "layers": [
            L("specular", id="chrome", color="#CDD7DF", power=38, opacity=0.56, emissive=1.0, speed=0.78),
            L("fresnel_rim", id="dark_edge", color="style", power=7.0, opacity=0.21),
        ],
        "edge": EDGE,
        "reactions": [
            {"on": "reflect", "effects": [
                {"type": "hex_flash", "radius": 0.86, "color": "#E8F3FA", "duration": 6, "intensity": 1.3},
                {"type": "ripple", "radius": 3.3, "speed": 11, "thickness": 0.35, "color": "#DDEAF3", "duration": 11},
                {"type": "streak", "length": 4.1, "count": 9, "speed": 0.64, "particle": "minecraft:end_rod"}]},
            heal("polar", 24), full("polar"),
        ],
    },
    "lattice_cage": {
        "style_opacity": 0.5,
        "rim_sharpen": 2.6,
        "description": "Rounded box: framed planar panels, a silhouette line on the edges and bright corners (the weak zone); assembles corners first, then the faces.",
        "reveal": {"coord": "zone", "duration": 24, "invert": True, "ease": "ease_in_out_cubic"},
        "layers": [
            L("grid", id="panels", color="#A8BDC3", cell_size=2.6, line_width=0.042, opacity=0.2, emissive=0.83),
            L("fill", id="corners", color="style", blend="additive", opacity="0.05 + 0.13 * (1 - integrity_pct)", mask="zone", mask_min=0.45,
              mask_max=0.98),
            weak_tint(0.03, 0.3),
        ],
        "edge": EDGE,
        "weak_zone": {"flare": 2.0},
        "reactions": [weak_hit(2.4), heal("zone", 26, reverse=True), full("zone")],
    },
    "mesh_net": {
        "description": "Open woven net: strands and knots with plain gaps, no solid film; a light shot slips through a gap, a heavy hit flexes the net.",
        "reveal": {"coord": "polar", "duration": 24},
        "style_opacity": 0.28,
        "base_opacity": 0.0,
        "layers": [
            L("weave", id="net", color="style", blend="alpha", cell_size=2.1, line_width=0.078, opacity=0.89, emissive=0.93),
            L("weave", id="net_glow", color="style", cell_size=2.1, line_width=0.078, opacity=0.18, emissive=0.9),
            L("fresnel_rim", id="frame", color="style", power=3.0, opacity=0.3),
        ],
        "edge": EDGE,
        "reactions": [
            {"on": "leak", "effects": [
                {"type": "ripple", "radius": 1.2, "speed": 4, "thickness": 0.3, "color": "#D8FFE6", "duration": 8,
                 "intensity": 0.6},
                {"type": "streak", "length": 3, "count": 8, "speed": 0.5, "particle": "minecraft:crit"},
                {"type": "sound", "sound": "@leak", "volume": 0.5, "pitch": [0.9, 1.2]}]},
            {"on": "hit", "effects": [
                {"type": "dent", "radius": 4.0, "depth": "clamp(strength * 0.005, 0.1, 0.55)", "duration": 26},
                {"type": "ripple", "radius": 6, "speed": 7, "thickness": 0.9, "color": "#FFFFFF", "duration": 18,
                 "intensity": 0.6}]},
            heal("polar", 26), full("polar"),
        ],
    },
    "point_bulwark": {
        "description": "Small dense sphere close around the generator: brighter film and rim, snaps on fast and pulses back quickly after hits.",
        "reveal": {"coord": "emitter", "duration": 7, "scale_from": 0.3, "ease": "ease_out_back"},
        "style_opacity": 1.25,
        "base_opacity": 0.12,
        "layers": [
            L("fresnel_rim", id="dense_rim", color="style", power=3.0, opacity=0.40),
            L("dots", id="charge", color="#C8E4E2", cell_size=0.48, opacity=0.16, scroll=[0.032, 0.072], emissive=0.92),
        ],
        "edge": EDGE,
        "reactions": [
            heal("polar", 8, width=0.18), full("polar", 6),
            {"on": "hit", "effects": [{"type": "coord_wave", "coord": "polar", "duration": 9, "width": 0.2,
                                       "color": "#FFFFFF", "intensity": 0.5}]},
        ],
    },
    "default": {
        "description": "Any shield type without its own identity: finished edges and ground contact, reveal from the ground up.",
        "reveal": {"coord": "height", "duration": 20},
        "layers": [],
        "edge": EDGE,
        "reactions": [heal("height", 26), full("height")],
    },
    "none": {
        "description": "A field without a Bulwark shield type (the base mod's dome): only the finished ground contact and a reveal from the emitter.",
        "reveal": {"coord": "height", "duration": 22},
        "layers": [],
        "edge": {"color": "style", "opacity": 0.7, "ground": 0.8, "emissive": 1.0},
        "reactions": [heal("height", 26), full("height")],
    },
}

os.makedirs(OUT, exist_ok=True)
for name, ident in IDENTITIES.items():
    doc = {"schema": 1}
    doc.update(ident)
    with open(os.path.join(OUT, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(doc, f, indent=2, ensure_ascii=False)
        f.write("\n")
    n += 1
print("wrote %d identity files" % n)
