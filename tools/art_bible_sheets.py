import os
import sys

from PIL import Image, ImageDraw

import block_sheets as bs

OUT = os.path.join(bs.HERE, "..", "docs", "art", "img")
PHOTOS = sys.argv[2] if sys.argv[1:2] == ["--photos"] else None
if len(sys.argv) > 1 and not PHOTOS:
    bs.RES = sys.argv[1]
ROOTS = (bs.RES,)
BG, INK, HEAD = (24, 25, 29), (180, 184, 190), (232, 214, 160)

PALETTE = [
    ("brass", "touched parts, instrument frames, ferrules", ["4A2A14", "7A4E22", "B57E33", "E8B85A", "F7D488"]),
    ("dark iron", "structure, housings, plinths", ["101215", "1A1C20", "22252A", "2A2D33", "3A3E45", "4A4F57", "5A6068"]),
    ("copper", "windings, bus bars, pipes", ["5E2F20", "904931", "B26247", "D67B5B", "EFA184"]),
    ("red-brown bracket", "corner brackets, bolted joints", ["5A2A20", "7A3A2A", "9A4E36"]),
    ("ceramic", "insulators, dial pointers", ["6E675A", "A39B8A", "C9C0AC", "E4DCC8", "F4EEE0"]),
    ("andesite", "kinetic housings (Create parts)", ["404543", "5A5F5B", "707570", "8A908B", "A3ABA5"]),
    ("glass, unlit", "windows and tubes without power", ["0B1418", "101C22", "1B3340", "2C5468", "5A8FA8"]),
    ("Pulse and field", "energy of the field, lit glass", ["1B4E66", "2E8FB8", "47B3D9", "7FD8F5", "C9F2FF"]),
    ("FE", "Forge energy inputs and gauges", ["1A2A5E", "2747A8", "3D6FE0", "7EA4FF", "D2E0FF"]),
    ("heat", "hot coils only", ["7A2A0C", "C04A1A", "FF8A3A", "FFC860", "FFD9A0"]),
    ("emergency red", "emergency handles, needles, redstone", ["4A0F0F", "7E1A16", "C0281E", "E8432E", "FF7A55"]),
    ("hazard amber", "2 px stripes with dark iron", ["6B4A0C", "B98516", "F0B41E", "FFD24A"]),
    ("phase purple", "patterns, looks, creative", ["24122E", "3B1D4D", "5A2D73", "8E5BD0", "C9A6F0"]),
]


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def palette():
    im = Image.new("RGB", (1010, 14 + 44 * len(PALETTE)), BG)
    d = ImageDraw.Draw(im)
    for r, (name, use, cols) in enumerate(PALETTE):
        y = 10 + 44 * r
        d.text((10, y + 2), name, font=bs.F2, fill=HEAD)
        d.text((10, y + 22), use, font=bs.F1, fill=INK)
        for i, c in enumerate(cols):
            x = 330 + 96 * i
            d.rectangle((x, y, x + 90, y + 22), fill=rgb(c))
            d.text((x + 14, y + 24), "#" + c, font=bs.F1, fill=INK)
    im.save(os.path.join(OUT, "palette.png"))


def lamps():
    rows = [[], []]
    for s in ("off", "standby", "active", "strained", "critical", "lockout"):
        part = [("block/status_lamp_" + s, {})]
        a = dict(size=150, scale=9, roots=ROOTS, target=(8, 15, 8))
        for row, night in zip(rows, (False, True)):
            row.append((s + (", night" if night else ""), bs.shot(part, "front", night=night, **a).crop((0, 45, 150, 105))))
    bs.grid(rows, os.path.join(OUT, "lamps.png"))


def silhouettes(name="silhouettes.png", names=None):
    names = names or [n for n in bs.BLOCKS if not n.endswith("shield_generator") and n != "reactor_casing"]
    cells = []
    for n in names:
        p = bs.BLOCKS[n][0]
        k = bs.ZOOM.get(n, 1.0)
        a = dict(size=128, roots=ROOTS, target=bs.CENTER.get(n, (8, 8, 8)))
        im = Image.new("RGB", (128, 260), BG)
        if n in ("reactor_rod_drive", "threat_relay", "field_link"):
            a["target"] = (8, 13, 8); k = 1.3
        im.paste(bs.silhouette(p, "front", scale=26 * k, **a), (0, 0))
        im.paste(bs.silhouette(p, "iso", scale=30 * k, **a), (0, 132))
        cells.append((n.replace("field_", "").replace("_", " "), im))
    bs.grid([cells[i:i + 7] for i in range(0, len(cells), 7)], os.path.join(OUT, name))


def family(name, blocks):
    bs.grid([bs.strip(n, ROOTS) for n in blocks], os.path.join(OUT, name + ".png"))


def icons(sub="", out="item_icons.png", row=10):
    d = os.path.join(bs.RES, "assets", "create_bulwark", "textures", "item", sub)
    cells = []
    for f in sorted(os.listdir(d)):
        if not f.endswith(".png") or f.endswith("_stripe.png"):
            continue
        i = Image.open(os.path.join(d, f)).convert("RGBA")
        if i.size != (16, 16):
            continue
        c = Image.new("RGB", (112, 134), (139, 139, 139))
        for k, p in ((6, (8, 4)), (2, (40, 101))):
            j = i.resize((16 * k, 16 * k), Image.NEAREST)
            c.paste(j, p, j)
        cells.append((f[:-4].replace("incomplete_", "part ").replace("_field_", " ").replace("_", " ")[:18], c))
    bs.grid([cells[i:i + row] for i in range(0, len(cells), row)], os.path.join(OUT, out))


SHOTS = {
    "ingame_lamps.jpg": [
        [("client/ph9/p9_dynamo_still", (327, 140, 680, 393), "Field Dynamo: stopped"),
         ("client/ph9/p9_dynamo_run", (327, 140, 680, 393), "makes Pulse"),
         ("client/ph9/p9_dynamo_slow", (360, 133, 713, 387), "too slow")],
        [("client/ph9/p9_port_low", (323, 153, 677, 407), "Field Energy Port: a little"),
         ("client/ph9/p9_port_half", (323, 153, 677, 407), "half of the set rate"),
         ("client/ph9/p9_port_full", (323, 153, 677, 407), "the set rate is used up")],
        [("client/ph3/p3_coil_wait", (293, 160, 687, 443), "Overcharge Coil: waits"),
         ("client/ph3/p3_coil_some", (293, 160, 687, 443), "some extra integrity"),
         ("client/ph3/p3_coil_more", (293, 160, 687, 443), "nearly all of it")],
        [("client/ph3/p3_rod_full", (250, 40, 767, 413), "Lightning Collector: no room for a bolt"),
         ("client/ph3/p3_rod_struck", (250, 40, 767, 413), "just struck"),
         ("client/ph3/p3_night_ward_meter", (183, 27, 917, 553), "night, nothing connected: nothing glows")]],
    "ingame_places.jpg": [
        [("client/ph10/p10_link", (133, 0, 853, 520), "Field Link by day"),
         ("client/ph10/p10_link_night", (133, 0, 853, 520), "the same at night"),
         ("client/ph3/p3_ward_side", (217, 83, 783, 490), "Ward Plate between two buses")],
        [("client/demo-expedition/g_anchor", (360, 167, 707, 417), "Field Anchor, fed by its generator"),
         ("client/demo-control/j_room", (433, 153, 1000, 560), "a control room"),
         ("client/demo-service/h_board", (233, 100, 867, 557), "a shelter that sells its shield")]],
    "ingame_reactor.jpg": [
        [("agents/reactor/client/re-last/l_three", (194, 107, 722, 487), "three reactors"),
         ("agents/reactor/client/re-last/l_resonant", (264, 28, 805, 417), "full output"),
         ("agents/reactor/client/re-last/l_vent_01", (167, 14, 764, 444), "emergency stop: rods down, vents open")],
        [("agents/reactor/client/re-form/f_console", (278, 120, 740, 452), "console"),
         ("agents/reactor/client/re-last/l_shaft", (264, 42, 805, 431), "circulator and coupling"),
         ("agents/reactor/client/re-last/l_night_back", (97, 28, 792, 528), "windows at night")]],
}


def photos(root):
    for name, rows in SHOTS.items():
        cells = []
        for row in rows:
            line = []
            for shot, box, text in row:
                run, _, pic = shot.rpartition("/")
                im = Image.open(os.path.join(root, run, "screenshots", pic + ".png")).convert("RGB")
                im = im.crop([round(v * im.width / 1000) for v in box])
                k = max(320 / im.width, 230 / im.height)
                im = im.resize((round(im.width * k), round(im.height * k)), Image.LANCZOS if k < 1 else Image.BICUBIC)
                x, y = (im.width - 320) // 2, (im.height - 230) // 2
                line.append((text, im.crop((x, y, x + 320, y + 230))))
            cells.append(line)
        bs.grid(cells, os.path.join(OUT, name))


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    if PHOTOS:
        photos(PHOTOS)
        sys.exit()
    palette()
    lamps()
    silhouettes()
    family("family_energy", ["emergency_rack", "flywheel_capacitor", "field_energy_port", "field_dynamo", "creative_field_cell"])
    family("family_coils", ["radiator_fins", "regenerator_coil", "overcharge_coil", "lightning_collector"])
    family("family_control", ["frequency_modulator", "signal_interface", "field_link", "threat_relay", "field_impact_sensor", "field_analyzer"])
    family("family_shape", ["shape_lens", "pattern_projector", "sector_distributor", "field_architect_table", "integrity_matrix"])
    family("family_generators", ["field_anchor"] + [n for n in bs.BLOCKS if n.endswith("shield_generator")])
    family("family_ships", ["mooring_coupler", "ward_plate", "service_meter"])
    family("family_reactor", ["reactor_vessel"] + [n for n in bs.BLOCKS if "reactor" in n and n != "reactor_vessel"])
    icons()
    icons("perk", "perk_cards.png", 5)
    icons("shape", "shape_cards.png", 3)
