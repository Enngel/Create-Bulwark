import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from gen_textures import BRASS, COPPER, CYAN, DARK, RED, Tex

STEEL = ["#23272B", "#2E3338", "#3B4147", "#4B5259", "#5E666D", "#767E85"]
GLASS_OFF = ["#14242C", "#1B3340", "#24465A"]
AMBER = ["#5A3A0A", "#9E6A12", "#E0A21E", "#FFD35A", "#FFF0B0"]
IRON = ["#16181B", "#1D2024", "#25292E", "#2E3338", "#3A4046", "#4A5157"]

BAR_STATES = {
    "lit": (CYAN[1], CYAN[2], CYAN[3], CYAN[4]),
    "off": (GLASS_OFF[0], GLASS_OFF[1], GLASS_OFF[1], GLASS_OFF[2]),
    "low": (AMBER[1], AMBER[2], AMBER[3], AMBER[4]),
    "last": (RED[1], RED[2], RED[3], "#FF9E86"),
}
BAR_ORDER = ["lit", "off", "low", "last"]


def frame(t, body=IRON):
    for x in range(16):
        t.px(x, 0, BRASS[5] if 0 < x < 15 else BRASS[3])
        t.px(x, 1, BRASS[3])
    t.px(0, 0, BRASS[4]); t.px(15, 1, BRASS[2])
    for x in range(5, 11):
        t.px(x, 0, BRASS[2]); t.px(x, 1, BRASS[1])
    for y in range(2, 14):
        t.px(0, y, BRASS[5]); t.px(1, y, BRASS[3])
        t.px(14, y, BRASS[4]); t.px(15, y, BRASS[2])
    for x in (0, 1, 14, 15):
        t.px(x, 2, BRASS[6] if x in (0, 14) else BRASS[4])
        t.px(x, 13, BRASS[2])
    for y in range(2, 14):
        for x in range(2, 14):
            t.px(x, y, body[2])
    for x in range(2, 14):
        t.px(x, 2, body[4])
        t.px(x, 13, body[1])
    for y in range(2, 14):
        t.px(2, y, body[3])
        t.px(13, y, body[1])
    for x in range(16):
        t.px(x, 14, body[4]); t.px(x, 15, body[1])
    for x in (0, 1, 14, 15):
        t.px(x, 14, BRASS[5] if x in (0, 14) else BRASS[3]); t.px(x, 15, BRASS[2])
    for bx in (4, 11):
        t.px(bx, 14, STEEL[5]); t.px(bx, 15, STEEL[2])
    return t


def frame_top(t, body=IRON):
    for y in range(16):
        for x in range(16):
            t.px(x, y, body[2])
    for i in range(16):
        for d in (0, 1):
            t.px(i, d, BRASS[5] if d == 0 else BRASS[3])
            t.px(i, 15 - d, BRASS[3] if d == 0 else BRASS[2])
            t.px(d, i, BRASS[5] if d == 0 else BRASS[4])
            t.px(15 - d, i, BRASS[3] if d == 0 else BRASS[2])
    for (cx, cy) in ((0, 0), (14, 0), (0, 14), (14, 14)):
        t.px(cx, cy, BRASS[6]); t.px(cx + 1, cy, BRASS[5]); t.px(cx, cy + 1, BRASS[5]); t.px(cx + 1, cy + 1, BRASS[4])
    for i in range(2, 14):
        t.px(i, 2, body[0]); t.px(2, i, body[0]); t.px(i, 13, body[1]); t.px(13, i, body[1])
    return t


def bars_texture():
    t = Tex()
    for i, state in enumerate(BAR_ORDER):
        shadow, end, body, centre = BAR_STATES[state]
        for x in range(16):
            edge = x <= 1 or x >= 14
            t.px(x, 2 * i, end if edge else (centre if 5 <= x <= 10 else body))
            t.px(x, 2 * i + 1, shadow if edge else end)
    for y in range(8, 16):
        for x in range(16):
            t.px(x, y, GLASS_OFF[1] if (x + y) % 5 else GLASS_OFF[0])
    return t


def matrix_a():
    t = frame(Tex())
    for y in range(2, 13):
        for x in range(3, 13):
            t.px(x, y, IRON[1] if y > 2 else IRON[0])
    for y in (4, 6, 8, 10, 12):
        for x in range(3, 13):
            t.px(x, y, IRON[0])
    return t


def module_iron():
    t = Tex()
    for y in range(16):
        for x in range(16):
            t.px(x, y, IRON[2])
    for i in range(16):
        t.px(i, 0, IRON[3]); t.px(0, i, IRON[3]); t.px(i, 15, IRON[1]); t.px(15, i, IRON[1])
    for (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)):
        t.px(x, y, STEEL[4]); t.px(x + 1, y + 1, IRON[0])
    return t


def matrix_b():
    t = frame(Tex())
    for y in range(3, 13):
        for x in range(5, 11):
            t.px(x, y, IRON[0])
    for y in range(3, 13):
        t.px(4, y, BRASS[3]); t.px(11, y, BRASS[2])
    for x in range(4, 12):
        t.px(x, 2, BRASS[5]); t.px(x, 13, BRASS[2])
    for (x, y) in ((3, 4), (12, 4), (3, 11), (12, 11)):
        t.px(x, y, STEEL[5])
    return t


def matrix_c():
    t = frame(Tex())
    for y in range(3, 13):
        for x in range(3, 13):
            t.px(x, y, IRON[1] if y % 2 else IRON[0])
    return t


def matrix_top(variant):
    t = frame_top(Tex())
    if variant == "b":
        for y in range(5, 11):
            for x in range(5, 11):
                t.px(x, y, BRASS[3])
        for y in range(6, 10):
            for x in range(6, 10):
                t.px(x, y, CYAN[1])
        t.px(6, 6, CYAN[3]); t.px(7, 6, CYAN[2])
    else:
        for y in range(5, 11):
            for x in range(5, 11):
                t.px(x, y, IRON[3])
        for y in range(6, 10):
            for x in range(6, 10):
                t.px(x, y, CYAN[2] if (x + y) % 2 else CYAN[1])
        t.px(6, 6, CYAN[4])
    return t


def crystal():
    t = Tex()
    for y in range(16):
        for x in range(16):
            d = x + y
            t.px(x, y, CYAN[4] if d < 6 else (CYAN[3] if d < 14 else (CYAN[2] if d < 22 else CYAN[1])))
    return t


VARIANTS = {"a": matrix_a, "b": matrix_b, "c": matrix_c}


def write_matrix(root, variant):
    blk = os.path.join(root, "assets", "create_bulwark", "textures", "block")
    VARIANTS[variant]().save(os.path.join(blk, "integrity_matrix.png"))
    matrix_top(variant).save(os.path.join(blk, "integrity_matrix_top.png"))
    bars_texture().save(os.path.join(blk, "integrity_matrix_bars.png"))
    crystal().save(os.path.join(blk, "field_glass.png"))
    module_iron().save(os.path.join(blk, "module_iron.png"))


MOD_MATRIX = "a"


def main(argv):
    if "--variants" in argv:
        out = argv[argv.index("--variants") + 1]
        for v in VARIANTS:
            write_matrix(os.path.join(out, v), v)
        print("gen_textures_s4: wrote matrix variants a, b, c under", out)
    root = argv[0] if argv and not argv[0].startswith("--") else os.path.join(HERE, "..", "src", "main", "resources")
    write_matrix(root, MOD_MATRIX)
    print("gen_textures_s4: wrote the Integrity Matrix textures (variant %s) into %s" % (MOD_MATRIX, root))


if __name__ == "__main__":
    main(sys.argv[1:])
