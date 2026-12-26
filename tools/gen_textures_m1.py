import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gen_textures import Tex, BRASS, DARK, CYAN, PURPLE, COPPER


def _draw(rows, pal):
    t = Tex()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                t.px(x, y, pal[ch])
    return t


CELL = [
    "......OOOO......",
    ".....OBBBBO.....",
    ".....OHHHHO.....",
    "....OOOOOOOO....",
    "....OgkkkkgO....",
    "....OgkpPkgO....",
    "....OgkPpkgO....",
    "....OgkkkkgO....",
    "....OgkpPkgO....",
    "....OgkPpkgO....",
    "....OgkkkkgO....",
    "....OgkkkkgO....",
    "....OOOOOOOO....",
    ".....OHHHHO.....",
    ".....OBBBBO.....",
    "......OOOO......",
]


def emergency_cell():
    return _draw(CELL, {"O": DARK[0], "B": BRASS[4], "H": BRASS[2], "g": "#BFD9E0", "k": CYAN[2], "p": PURPLE[4], "P": CYAN[4]})


def incomplete_emergency_cell():
    return _draw(CELL, {"O": DARK[0], "B": BRASS[4], "H": BRASS[2], "g": "#BFD9E0", "k": DARK[4], "p": DARK[5], "P": DARK[6]})


COLLECTOR_SIDE = [
    "OOOOOOOOOOOOOOOO",
    "OBBBBBBBBBBBBBBO",
    "OCccCccCccCccCcO",
    "OcCcdddddddCcCcO",
    "OCcCd....yd cCcO".replace(" ", "C"),
    "OcCcd...yyd.CcO".replace(".", ".") + "O",
    "OCcCd..yyd.cCcO" + "O",
    "OcCcd.yyyyd.CcO" + "O",
    "OCcCd...yyd.cCO" + "O",
    "OcCcd..yy.d.CcO" + "O",
    "OCcCd..y..d.cCO" + "O",
    "OcCcdddddddCcCcO",
    "OCccCccCccCccCcO",
    "OcCcCcCcCcCcCcCO",
    "OBBBBBBBBBBBBBBO",
    "OOOOOOOOOOOOOOOO",
]

COLLECTOR_TOP = [
    "OOOOOOOOOOOOOOOO",
    "OBBBBBBBBBBBBBBO",
    "OBCcCcCcCcCcCcBO",
    "OBcCcCcCcCcCcCBO",
    "OBCcCcOOOOcCcCBO",
    "OBcCcOkkkkOCcCBO",
    "OBCcOkkyykkOcCBO",
    "OBcCOkyyyykOCcBO",
    "OBCcOkyyyykOcCBO",
    "OBcCOkkyykkOCcBO",
    "OBCcCOkkkkOcCcBO",
    "OBcCcCOOOOCcCcBO",
    "OBCcCcCcCcCcCcBO",
    "OBcCcCcCcCcCcCBO",
    "OBBBBBBBBBBBBBBO",
    "OOOOOOOOOOOOOOOO",
]


def _fit(rows):
    return [(r + "O" * 16)[:16] for r in rows]


def lightning_collector(top=False):
    return _draw(_fit(COLLECTOR_TOP if top else COLLECTOR_SIDE),
                 {"O": DARK[0], "B": BRASS[3], "C": COPPER[4], "c": COPPER[2], "d": DARK[2], ".": DARK[3],
                  "y": CYAN[4], "k": CYAN[1]})


GEARS = [
    "................",
    "......OOO.......",
    "....O.OGO.O.....",
    "...OGOGGGOGO....",
    "....OGGgGGO.....",
    "..OOGGgOgGGOO...",
    "..OGGgO.OgGGO...",
    "..OOGGgOgGGOO...",
    "....OGGgGGO.OO..",
    "...OGOGGGOGOBBO.",
    "....O.OGO.OBbbBO",
    "......OOO..BbObB",
    "...........BbbBO",
    "...........OBBO.",
    "............OO..",
    "................",
]


def spare_parts():
    return _draw(GEARS, {"O": DARK[0], "G": "#9AA49D", "g": "#60635F", "B": BRASS[4], "b": BRASS[2]})


def overcharge_coil(top=False):
    rows = COLLECTOR_TOP if top else [
        "OOOOOOOOOOOOOOOO",
        "OBBBBBBBBBBBBBBO",
        "OCcCcCcCcCcCcCcO",
        "OcppppppppppppcO",
        "OCpCcCcCcCcCcpCO",
        "OcpcCcCcCcCcCpcO",
        "OCpCcCcCcCcCcpCO",
        "OcpcCcCcCcCcCpcO",
        "OCpCcCcCcCcCcpCO",
        "OcpcCcCcCcCcCpcO",
        "OCpCcCcCcCcCcpCO",
        "OcppppppppppppcO",
        "OCcCcCcCcCcCcCcO",
        "OcCcCcCcCcCcCcCO",
        "OBBBBBBBBBBBBBBO",
        "OOOOOOOOOOOOOOOO",
    ]
    return _draw(_fit(rows), {"O": DARK[0], "B": BRASS[3], "C": COPPER[4], "c": COPPER[2], "p": PURPLE[4], "y": PURPLE[5],
                              "k": PURPLE[2], "d": DARK[2], ".": DARK[3]})


ANALYZER_FRONT = [
    "OOOOOOOOOOOOOOOO",
    "OBBBBBBBBBBBBBBO",
    "OBggggggggggggBO",
    "OBgnnngnnngnnngO",
    "OBgnang nangnangO",
    "OBgnangnnangnangO",
    "OBgnnngnnngnnngO",
    "OBggggggggggggBO",
    "OBgggggggggggggO",
    "OBgaaaaaaaaaaagO",
    "OBggggggggggggBO",
    "OBBBBBBBBBBBBBBO",
    "OdkdkdkdkdkdkdkO",
    "OBBBBBBBBBBBBBBO",
    "OddddddddddddddO",
    "OOOOOOOOOOOOOOOO",
]
ANALYZER_SIDE = [
    "OOOOOOOOOOOOOOOO",
    "OBBBBBBBBBBBBBBO",
    "OBddddddddddddBO",
    "OBd..........dBO",
    "OBd.kkkkkkkk.dBO",
    "OBd..........dBO",
    "OBd.kkkkkkkk.dBO",
    "OBd..........dBO",
    "OBd.kkkkkkkk.dBO",
    "OBd..........dBO",
    "OBd.kkkkkkkk.dBO",
    "OBd..........dBO",
    "OBddddddddddddBO",
    "OBBBBBBBBBBBBBBO",
    "OddddddddddddddO",
    "OOOOOOOOOOOOOOOO",
]
ANALYZER_TOP = [
    "OOOOOOOOOOOOOOOO",
    "OBBBBBBBBBBBBBBO",
    "OBddddddddddddBO",
    "OBd.k.k.k.k.k.dO",
    "OBd..........dBO",
    "OBd.k.k.k.k.k.dO",
    "OBd..........dBO",
    "OBd.k.k.k.k.k.dO",
    "OBd..........dBO",
    "OBd.k.k.k.k.k.dO",
    "OBd..........dBO",
    "OBd.k.k.k.k.k.dO",
    "OBddddddddddddBO",
    "OBBBBBBBBBBBBBBO",
    "OddddddddddddddO",
    "OOOOOOOOOOOOOOOO",
]


def field_analyzer(part):
    rows = {"front": ANALYZER_FRONT, "side": ANALYZER_SIDE, "top": ANALYZER_TOP}[part]
    return _draw(_fit(rows), {"O": DARK[0], "B": BRASS[3], "d": DARK[2], ".": DARK[3], "k": DARK[5], "g": DARK[1],
                              "n": COPPER[1], "a": COPPER[4], " ": DARK[1]})


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
    i = os.path.join(root, "assets", "create_bulwark", "textures", "item")
    out = {
        os.path.join(i, "emergency_cell.png"): emergency_cell(),
        os.path.join(i, "incomplete_emergency_cell.png"): incomplete_emergency_cell(),
        os.path.join(i, "spare_parts.png"): spare_parts(),
        os.path.join(root, "assets", "create_bulwark", "textures", "block", "lightning_collector.png"): lightning_collector(),
        os.path.join(root, "assets", "create_bulwark", "textures", "block", "lightning_collector_top.png"): lightning_collector(True),
        os.path.join(root, "assets", "create_bulwark", "textures", "block", "overcharge_coil.png"): overcharge_coil(),
        os.path.join(root, "assets", "create_bulwark", "textures", "block", "overcharge_coil_top.png"): overcharge_coil(True),
        os.path.join(root, "assets", "create_bulwark", "textures", "block", "field_analyzer_front.png"): field_analyzer("front"),
        os.path.join(root, "assets", "create_bulwark", "textures", "block", "field_analyzer_side.png"): field_analyzer("side"),
        os.path.join(root, "assets", "create_bulwark", "textures", "block", "field_analyzer_top.png"): field_analyzer("top"),
    }
    for path, tex in out.items():
        tex.save(path)
    print("wrote %d textures" % len(out))


if __name__ == "__main__":
    main()
