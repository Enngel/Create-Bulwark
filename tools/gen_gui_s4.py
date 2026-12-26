import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from gen_textures import BRASS, CYAN, Tex
from gen_textures_s4 import AMBER, IRON, STEEL

OUTLINE = "#0B0C0E"
FE = ["#1A2A5E", "#2747A8", "#3D6FE0", "#7EA4FF", "#D2E0FF"]
HEAT = ["#5A1408", "#A8341F", "#E2501A", "#FF8C2A", "#FFE59A"]


class Sprite(Tex):
    def __init__(self, w, h):
        from PIL import Image
        self.im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.w, self.h = w, h

    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            from gen_textures import rgba
            self.im.putpixel((x, y), rgba(c) if isinstance(c, str) else c)


def bevel(s, ring, tl, br):
    w, h = s.w, s.h
    for x in range(ring, w - ring):
        s.px(x, ring, tl)
        s.px(x, h - 1 - ring, br)
    for y in range(ring, h - ring):
        s.px(ring, y, tl)
        s.px(w - 1 - ring, y, br)


def fill(s, inset, c):
    for y in range(inset, s.h - inset):
        for x in range(inset, s.w - inset):
            s.px(x, y, c)


def frame():
    s = Sprite(16, 16)
    fill(s, 0, IRON[2])
    bevel(s, 0, OUTLINE, OUTLINE)
    bevel(s, 1, BRASS[5], BRASS[2])
    bevel(s, 2, BRASS[4], BRASS[3])
    bevel(s, 3, IRON[0], IRON[4])
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        s.px(x, y, BRASS[6])
    for (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
        s.px(x, y, STEEL[5])
    return s, {"type": "nine_slice", "width": 16, "height": 16, "border": 4}


def panel():
    s = Sprite(16, 16)
    fill(s, 0, IRON[1])
    bevel(s, 0, OUTLINE, IRON[4])
    bevel(s, 1, IRON[0], IRON[3])
    return s, {"type": "nine_slice", "width": 16, "height": 16, "border": 2}


def well():
    s = Sprite(8, 8)
    fill(s, 0, "#101215")
    bevel(s, 0, OUTLINE, IRON[3])
    return s, {"type": "nine_slice", "width": 8, "height": 8, "border": 1}


def icon(rows, palette):
    s = Sprite(9, 9)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                s.px(x, y, palette[ch])
    return s, None


ICONS = {
    "icon_integrity": (["bbbbbbbbb", "b.......b", "bcccccccb", "b.......b", "bcccccccb", "b.......b", "bcccccccb",
                        "b.......b", "bbbbbbbbb"], {"b": BRASS[3], "c": CYAN[3]}),
    "icon_pulse": ([".........", ".....c...", "....cCc..", "c..cC.c..", "CccC...cc", "..cC....C", "...c.....",
                    ".........", "........."], {"c": CYAN[2], "C": CYAN[4]}),
    "icon_fe": (["....oFo..", "...oFo...", "..oFFo...", ".oFFFFFo.", "...oFFo..", "...oFo...", "..oFo....",
                 "..oo.....", "........."], {"o": FE[1], "F": FE[3]}),
    "icon_heat": (["....r....", "...rr....", "...rOr...", "..rOOr.r.", "..rOYOrr.", ".rOYYYOr.", ".rOYYYOr.",
                   "..rOOOr..", "...rrr..."], {"r": HEAT[1], "O": HEAT[3], "Y": HEAT[4]}),
    "icon_modules": (["...ttt...", ".tttTttt.", "tttTTTttt", "lttttttrr", "lllttrrrr", "lllllrrrr", "lllllrrrr",
                      ".llllrrr.", "...lrr..."], {"t": BRASS[4], "T": BRASS[6], "l": STEEL[4], "r": STEEL[2]}),
    "icon_warning": (["....a....", "...aAa...", "...aKa...", "..aAKAa..", "..aAKAa..", ".aAAAAAa.", ".aAAKAAa.",
                      "aAAAAAAAa", "aaaaaaaaa"], {"a": AMBER[1], "A": AMBER[3], "K": OUTLINE}),
    "icon_time": (["bbbbbbbbb", ".s.....s.", "..sGGGs..", "...sGs...", "....s....", "...s.s...", "..sGGGs..",
                   ".sGGGGGs.", "bbbbbbbbb"], {"b": BRASS[3], "s": STEEL[4], "G": AMBER[3]}),
}


def main(argv):
    root = argv[0] if argv else os.path.join(HERE, "..", "src", "main", "resources")
    out = os.path.join(root, "assets", "create_bulwark", "textures", "gui", "sprites", "s4")
    os.makedirs(out, exist_ok=True)
    sprites = {"frame": frame(), "panel": panel(), "well": well()}
    sprites.update({name: icon(*spec) for name, spec in ICONS.items()})
    for name, (sprite, scaling) in sprites.items():
        sprite.im.save(os.path.join(out, name + ".png"))
        meta = os.path.join(out, name + ".png.mcmeta")
        if scaling:
            with open(meta, "w", encoding="utf-8", newline="\n") as f:
                json.dump({"gui": {"scaling": scaling}}, f, indent=2)
                f.write("\n")
        elif os.path.exists(meta):
            os.remove(meta)
    print("gen_gui_s4: wrote %d sprites into %s" % (len(sprites), out))


if __name__ == "__main__":
    main(sys.argv[1:])
