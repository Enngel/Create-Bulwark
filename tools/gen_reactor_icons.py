import os
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "src", "main", "resources", "assets", "create_bulwark", "textures", "item")
COL = {
    "k": "121417",
    "0": "1A1512", "1": "2A211C", "2": "40322A", "3": "5C4A3D", "4": "7D6857",
    "o": "C04A1A", "O": "FF7A2A", "y": "FF9A3C", "Y": "FFD27A", "W": "FFF4D8",
    "a": "7A3A24", "b": "A8553B", "c": "CC7353", "d": "EFA184",
    "e": "4A3A33", "f": "66514A", "g": "84695E",
    "u": "7A4E22", "v": "B57E33", "w": "E8B85A", "x": "F7D488",
    "l": "4D4030", "m": "6B5A41", "n": "8A7655",
    "p": "5A2D73", "q": "A65FD0", "r": "E79BE8", "s": "FFE3FB", "t": "8FE4FF",
    "G": "22252A", "H": "3A3E45", "I": "5A6068", "J": "7D858D",
    "A": "4B4642", "B": "6A6259", "C": "8C8274", "D": "ABA08F", "R": "7E3A22",
}

HEAP = """
................
................
................
.......kk.......
......k43k......
.....k4323k.....
.....k3yO2k.....
....k432213k....
...k43212O1k....
..k43O21321kk...
..k3221y2121k...
.k43212112O11k..
k4321O21211211k.
k321121112y1110k
.kk1110110110kk.
...kkkkkkkkkk..."""
BRICK = """
................
................
................
....kkkkkkkkk...
...k444444433k..
..k4333yO33332k.
.k4333yO333332k.
k433yOO3333321k.
k44444yO4443010k
k3322yO22221010k
k3222yOy2221010k
k22222yYO221000k
k222222yO22100k.
k11111111110kk..
.kkkkkkkkkkkk...
................"""
CLINKER = """
................
................
.......kkkkk....
......kDDCBBk...
..kkkkDCCBBBAk..
.kDDCkCBkBCBAk..
.kDCBBBBBBBRBAk.
kDCBkBCCBAAkBAk.
kCBBBBCBRBABBBAk
kBRBAABBBBBBkAAk
kBBAkABCBBAABAAk
kABBAABBBAkAAAk.
.kAAAAAAAAAAAk..
..kkkkkkkkkkk...
................
................"""
BUNDLE = """
....kk.kk.kk....
...kxukxukxuk...
..kkkkkkkkkkkk..
.kxxwwwwwwwwvvk.
.kwvvvvvvvvvvuk.
..kkLMkLMkLMkk..
...kLMkLMkLMk...
...kLMkLMkLMk...
..kxwwwwwwwwvk..
..kkMNkMNkMNkk..
...kMNkMNkMNk...
...kMNkMNkMNk...
..kkMNkMNkMNkk..
.kxxwwwwwwwwvvk.
.kwvvvvvvvvvvuk.
..kkkkkkkkkkkk.."""


def new():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def put(im, x, y, c):
    h = COL[c]
    im.putpixel((x, y), tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,))


def picture(art, swap=None):
    im, rows = new(), art.strip("\n").split("\n")
    assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            ch = (swap or {}).get(ch, ch)
            if ch != ".":
                put(im, x, y, ch)
    return im


def rod(body, core, cap):
    im = new()
    for y in range(16):
        for x in range(16):
            along, across = x + 15 - y, x + y - 15
            if not 3 <= along <= 27 or abs(across) > 3:
                continue
            if along in (3, 27) and abs(across) > 1:
                continue
            if abs(across) == 3 or along in (3, 27) or along in (4, 26) and abs(across) == 2:
                put(im, x, y, "k")
            elif along <= 7 or along >= 23:
                put(im, x, y, cap[across + 2])
            elif along in (8, 22):
                put(im, x, y, "k" if abs(across) < 2 else cap[across + 2])
            elif along in (12, 13, 17, 18):
                put(im, x, y, body[across + 2])
            else:
                put(im, x, y, body[across + 2] if abs(across) == 2 else core[across + 2])
    return im


def bundle(lit, core, dark, brass=None):
    return picture(BUNDLE, dict({"L": lit, "M": core, "N": dark}, **(brass or {})))


TARNISH = {"x": "n", "w": "m", "v": "m", "u": "l"}
ICONS = {
    "ember_mix": lambda: picture(HEAP),
    "ember_briquette": lambda: picture(BRICK),
    "incomplete_clad_fuel_rod": lambda: rod("ddcba", "GGGHG", "dccba"),
    "clad_fuel_rod": lambda: rod("ddcba", "WWYyO", "dccba"),
    "spent_fuel_rod": lambda: rod("gggfe", "2100o", "ggffe"),
    "incomplete_resonant_fuel_rod": lambda: bundle("H", "G", "G"),
    "resonant_fuel_rod": lambda: bundle("s", "r", "q"),
    "spent_resonant_rod": lambda: bundle("f", "1", "0", TARNISH),
    "clinker": lambda: picture(CLINKER),
}


def sheet(path):
    w = Image.new("RGB", (9 * 118, 170), (24, 24, 28))
    d = ImageDraw.Draw(w)
    for i, (n, f) in enumerate(ICONS.items()):
        im = f()
        d.rectangle([i * 118 + 3, 3, i * 118 + 115, 150], fill=(139, 139, 139))
        big = im.resize((96, 96), 0)
        w.paste(big, (i * 118 + 11, 8), big)
        two = im.resize((32, 32), 0)
        w.paste(two, (i * 118 + 20, 110), two)
        w.paste(im, (i * 118 + 75, 118), im)
        d.text((i * 118 + 4, 154), n.replace("incomplete", "inc.").replace("_", " ")[:19], fill=(210, 210, 210))
    w.save(path)


if __name__ == "__main__":
    if len(sys.argv) > 1:
        sheet(sys.argv[1])
    else:
        for name, draw in ICONS.items():
            draw().save(os.path.join(OUT, name + ".png"))
        print("gen_reactor_icons: wrote %d textures" % len(ICONS))
