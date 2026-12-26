import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_textures as g

LAMP_STATES = ("off", "standby", "active", "strained", "critical", "lockout")
GLYPHS = {
    "sphere": [".###.", "#####", "#####", "#####", ".###."],
    "dome": [".....", ".###.", "#####", "#####", "#####"],
    "capsule": [".....", ".###.", "#####", ".###.", "....."],
    "rounded_box": ["#####", "#...#", "#...#", "#...#", "#####"],
    "band": [".###.", "#...#", "#...#", "#...#", ".###."],
    "cap": [".###.", "#####", "..#..", "..#..", ".##.."],
    "wall": ["#####", "#.#.#", "#####", "#.#.#", "#####"],
    "hull": [".....", "..#..", "#####", ".###.", "....."],
    "cone": ["..#..", "..#..", ".###.", ".###.", "#####"],
}
HEAT = {1: ("#A8341F", 0.35), 2: ("#E2501A", 0.55), 3: ("#FF8C2A", 0.70), 4: ("#FFE59A", 0.82)}
AMBER = ["#5A3A0A", "#9E6A12", "#E0A21E", "#FFD35A", "#FFF0B0"]


def lamp_row(t, y, state):
    dark = [[g.DARK[4], g.DARK[3], g.DARK[3], g.DARK[3], g.DARK[3], g.DARK[2]],
            [g.DARK[3], g.DARK[2], g.DARK[2], g.DARK[2], g.DARK[2], g.DARK[1]]]
    for r in range(2):
        for x in range(6):
            t.px(x, y + r, dark[r][x])

    def lit(x, r, ramp):
        t.px(x, y + r, ramp[-1] if (r == 0 and x == 0) else (ramp[-2] if r == 0 else ramp[-3]))

    if state == "standby":
        for x in (2, 3):
            t.px(x, y, g.CYAN[3])
            t.px(x, y + 1, g.CYAN[2])
    elif state == "active":
        for x in range(6):
            for r in range(2):
                lit(x, r, g.GREEN + ["#D8FFD8"])
    elif state == "strained":
        for x in range(1, 5):
            for r in range(2):
                t.px(x, y + r, AMBER[4] if (r == 0 and x == 1) else (AMBER[3] if r == 0 else AMBER[2]))
    elif state == "critical":
        for x in range(6):
            for r in range(2):
                if (x + r) % 2 == 0:
                    t.px(x, y + r, g.RED[3] if r == 0 else g.RED[2])
    elif state == "lockout":
        for x in (0, 5):
            for r in range(2):
                t.px(x, y + r, g.RED[2] if r == 0 else g.RED[1])


def status_lamp():
    t = g.Tex()
    for i, s in enumerate(LAMP_STATES):
        lamp_row(t, i * 2, s)
    for x in range(6, 16):
        t.px(x, 0, "#F2FCFF" if x <= 7 else (g.CYAN[4] if x < 15 else g.CYAN[3]))
        t.px(x, 1, g.DARK[2] if x == 6 else g.DARK[1])
        t.px(x, 2, AMBER[4] if x <= 7 else (AMBER[3] if x < 15 else AMBER[2]))
        t.px(x, 3, g.RED[3] if x <= 7 else (g.RED[2] if x < 15 else g.RED[1]))
    for y in range(4, 10):
        for x in range(8, 14):
            d = (x - 8) + (y - 4)
            c = "#FFFFFF" if d <= 1 else ("#E6E6E6" if d <= 4 else ("#C8C8C8" if d <= 7 else "#A8A8A8"))
            t.px(x, y, c)
    for x in range(8, 14):
        t.px(x, 10, "#B4B4B4" if x < 13 else "#8C8C8C")
    for y in range(12, 16):
        for x in range(16):
            a = 235 if y % 2 == 0 else 120
            if (x + y) % 7 == 0:
                a = min(255, a + 20)
            t.px(x, y, (255, 255, 255, a))
    return t


def shape_glyphs():
    t = g.Tex()
    for i, rows in enumerate(GLYPHS.values()):
        ox, oy = (i % 3) * 5, (i // 3) * 5
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                t.px(ox + x, oy + y, "#FFFFFF" if ch == "#" else g.DARK[1])
    return t


def coil_heat(src, level):
    colour, amount = HEAT[level]
    hr, hg, hb, _ = g.rgba(colour)
    out = Image.new("RGBA", src.size)
    for y in range(src.height):
        for x in range(src.width):
            r, gg, b, a = src.getpixel((x, y))
            lum = (0.3 * r + 0.59 * gg + 0.11 * b) / 255.0
            k = 0.55 + 0.75 * lum
            tr, tg, tb = min(255, hr * k), min(255, hg * k), min(255, hb * k)
            out.putpixel((x, y), (int(round(r + (tr - r) * amount)), int(round(gg + (tg - gg) * amount)),
                                  int(round(b + (tb - b) * amount)), a))
    t = g.Tex()
    t.im = out
    return t


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
    b = os.path.join(root, "assets", "create_bulwark", "textures", "block")
    out = {
        os.path.join(b, "status_lamp.png"): status_lamp(),
        os.path.join(b, "shape_glyphs.png"): shape_glyphs(),
    }
    coil = Image.open(os.path.join(b, "regenerator_coil.png")).convert("RGBA")
    for lvl in HEAT:
        out[os.path.join(b, "regenerator_coil_heat_%d.png" % lvl)] = coil_heat(coil, lvl)
    for path, tex in out.items():
        tex.save(path)
    print("wrote %d textures" % len(out))


if __name__ == "__main__":
    main()
