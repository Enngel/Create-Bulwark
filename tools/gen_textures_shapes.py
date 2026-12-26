import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_textures as g


def lens_side():
    t = g.casing(g.BRASS, g.DARK, 11)
    t.rect(3, 3, 12, 12, g.DARK[0])
    for x in range(4, 12):
        dx = (x - 7.5) / 4.0
        y = int(round(10 - 5 * math.sqrt(max(0.0, 1 - dx * dx))))
        t.px(x, y, g.CYAN[3])
    for x in range(4, 12):
        t.px(x, 10, g.CYAN[1])
    t.px(7, 11, g.CYAN[4]); t.px(8, 11, g.CYAN[4])
    t.px(7, 7, g.CYAN[2]); t.px(8, 7, g.CYAN[2])
    return t


def lens_front():
    t = g.casing(g.BRASS, g.DARK, 12)
    c = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - c, y - c)
            if d <= 5.6:
                if d > 4.6:
                    t.px(x, y, g.BRASS[5] if (x + y) < 15 else g.BRASS[2])
                else:
                    v = 0.5 + 0.5 * (-(x - c) - (y - c)) / 6.5
                    t.px(x, y, g.CYAN[min(4, max(1, int(1 + v * 3.2)))])
    for (x, y) in ((5, 5), (6, 5), (5, 6)):
        t.px(x, y, g.CYAN[4])
    t.px(7, 7, "#FFFFFF")
    return t


def lens_top():
    t = g.casing(g.BRASS, g.DARK, 13)
    t.rect(5, 5, 10, 10, g.DARK[1])
    for i in range(5, 11):
        t.px(i, 5, g.CYAN[2]); t.px(i, 10, g.CYAN[1]); t.px(5, i, g.CYAN[2]); t.px(10, i, g.CYAN[1])
    return t


WOOD = ["#3B2414", "#4F3218", "#6B4423", "#8A5A2E", "#A8723C"]
BLUEPRINT = ["#0F2A44", "#1B4E7A", "#2C7FA3", "#7FD8F5", "#C9F2FF"]


def architect_top():
    t = g.Tex()
    for y in range(16):
        for x in range(16):
            t.px(x, y, BLUEPRINT[1] if (x % 4 and y % 4) else BLUEPRINT[2])
    for i in range(16):
        t.px(i, 0, WOOD[1]); t.px(i, 15, WOOD[0]); t.px(0, i, WOOD[1]); t.px(15, i, WOOD[0])
    for x in range(3, 13):
        dx = (x - 7.5) / 4.5
        y = int(round(11 - 6 * math.sqrt(max(0.0, 1 - dx * dx))))
        t.px(x, y, BLUEPRINT[4])
    for x in range(3, 13):
        t.px(x, 11, BLUEPRINT[3])
    t.px(7, 12, g.BRASS[5]); t.px(8, 12, g.BRASS[5])
    for (x, y) in ((1, 1), (14, 1), (1, 14), (14, 14)):
        t.px(x, y, g.BRASS[6])
    return t


def architect_side():
    t = g.Tex()
    for y in range(16):
        for x in range(16):
            v = g.noise(x, y, 21)
            t.px(x, y, WOOD[3] if v < 0.5 else (WOOD[2] if v < 0.85 else WOOD[4]))
    for x in range(16):
        t.px(x, 0, g.BRASS[5]); t.px(x, 1, g.BRASS[3]); t.px(x, 15, WOOD[0])
    for y in range(2, 15):
        if y % 4 == 0:
            for x in range(16):
                t.px(x, y, WOOD[1])
    return t


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
    b = os.path.join(root, "assets", "create_bulwark", "textures", "block")
    out = {
        os.path.join(b, "shape_lens.png"): lens_side(),
        os.path.join(b, "shape_lens_front.png"): lens_front(),
        os.path.join(b, "shape_lens_top.png"): lens_top(),
        os.path.join(b, "field_architect_table_top.png"): architect_top(),
        os.path.join(b, "field_architect_table_side.png"): architect_side(),
    }
    for path, tex in out.items():
        tex.save(path)
    print("wrote %d textures" % len(out))


if __name__ == "__main__":
    main()
