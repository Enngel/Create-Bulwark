import os
import sys

from PIL import Image

BRASS = ["#592424", "#724731", "#9E6947", "#CEA05A", "#E4B763", "#F7CB6C", "#FFEB8C"]
BRASS_WOOD = ["#301E0E", "#3A2411", "#442B15", "#4F3218", "#5A3E1E"]
ANDESITE = ["#404543", "#505351", "#60635F", "#707570", "#828784", "#8F9691", "#9AA49D"]
ANDE_WOOD = ["#553A1F", "#614B2E", "#70522E", "#7A5A34", "#82613A"]
COPPER = ["#5E2F20", "#904931", "#A75A40", "#B26247", "#C87456", "#D67B5B", "#E3826C"]
DARK = ["#121417", "#17191C", "#1E2126", "#272B30", "#303639", "#3A4043", "#444B4C"]
CYAN = ["#1B4E66", "#2C7FA3", "#47B3D9", "#7FD8F5", "#C9F2FF"]
RED = ["#4A0F0F", "#8E1F1F", "#D23A2A", "#FF6A4A"]
PURPLE = ["#24122E", "#3B1D4D", "#5A2D73", "#7E44A0", "#A766CC", "#D29BF0"]
GREEN = ["#1F4A2A", "#2F7A3F", "#4FBF5F", "#9BF5A0"]


def rgba(h):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


class Tex:
    def __init__(self):
        self.im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    def px(self, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            self.im.putpixel((x, y), rgba(c) if isinstance(c, str) else c)

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        self.im.save(path)


def noise(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def casing(trim, fill, seed=0):
    t = Tex()
    for y in range(16):
        for x in range(16):
            v = noise(x, y, seed)
            t.px(x, y, fill[2] if v < 0.55 else (fill[3] if v < 0.85 else fill[1]))
    for i in range(16):
        t.px(i, 0, trim[0]); t.px(i, 15, trim[0]); t.px(0, i, trim[0]); t.px(15, i, trim[0])
    for i in range(1, 15):
        t.px(i, 1, trim[-1]); t.px(1, i, trim[-1])
        t.px(i, 14, trim[2]); t.px(14, i, trim[2])
        t.px(i, 2, trim[-2]); t.px(2, i, trim[-2])
        t.px(i, 13, trim[3]); t.px(13, i, trim[3])
    t.px(1, 14, trim[3]); t.px(14, 1, trim[3])
    for i in range(3, 13):
        t.px(i, 3, fill[0])
        t.px(3, i, fill[1])
    for bx, by in ((2, 2), (13, 2), (2, 13), (13, 13)):
        t.px(bx, by, trim[-1])
    for bx, by in ((3, 3), (12, 3), (3, 12), (12, 12)):
        t.px(bx, by, trim[1])
    return t


def lamp(t, x, y, ramp, lit=True):
    if lit:
        t.px(x, y, ramp[-1]); t.px(x + 1, y, ramp[-2]); t.px(x, y + 1, ramp[-2]); t.px(x + 1, y + 1, ramp[-3])
    else:
        t.px(x, y, DARK[3]); t.px(x + 1, y, DARK[2]); t.px(x, y + 1, DARK[2]); t.px(x + 1, y + 1, DARK[1])


def field_dynamo_side():
    t = casing(ANDESITE, ANDE_WOOD, 1)
    t.rect(4, 5, 11, 10, DARK[1])
    for y in range(5, 11):
        for x in range(4, 12):
            c = COPPER[5] if (y % 2 == 1) else COPPER[2]
            if x == 4 or y == 5:
                c = COPPER[6] if y % 2 == 1 else COPPER[3]
            if x == 11 or y == 10:
                c = COPPER[1]
            t.px(x, y, c)
    for x in range(3, 13):
        t.px(x, 4, DARK[0]); t.px(x, 11, ANDESITE[2])
    for y in range(4, 12):
        t.px(3, y, DARK[0]); t.px(12, y, ANDESITE[2])
    lamp(t, 7, 12, CYAN)
    return t


def field_dynamo_end():
    t = casing(ANDESITE, ANDE_WOOD, 2)
    ring = [(5, 4), (6, 4), (7, 4), (8, 4), (9, 4), (10, 4), (4, 5), (11, 5), (4, 6), (11, 6), (4, 7), (11, 7),
            (4, 8), (11, 8), (4, 9), (11, 9), (4, 10), (11, 10), (5, 11), (6, 11), (7, 11), (8, 11), (9, 11), (10, 11)]
    for (x, y) in ring:
        c = BRASS[5] if (y <= 6 or x <= 5) else BRASS[2]
        t.px(x, y, c)
    t.rect(5, 5, 10, 10, DARK[1])
    t.rect(6, 6, 9, 9, (0, 0, 0, 0))
    return t


def integrity_matrix(top=False):
    t = casing(BRASS, DARK, 3)
    t.rect(4, 4, 11, 11, DARK[0])
    for y in range(4, 12):
        for x in range(4, 12):
            d = (x + y) % 4
            e = (x - y) % 4
            if d == 0 or e == 0:
                c = CYAN[3] if (x + y) < 14 else CYAN[2]
                if d == 0 and e == 0:
                    c = CYAN[4]
                t.px(x, y, c)
            elif d == 2 and e == 2:
                t.px(x, y, CYAN[1])
    if not top:
        lamp(t, 7, 12, CYAN)
    return t


def regenerator_coil(top=False):
    t = casing(COPPER, BRASS_WOOD, 4)
    if top:
        for y in range(4, 12):
            for x in range(4, 12):
                r = max(abs(x - 7.5), abs(y - 7.5))
                c = COPPER[5] if int(r) % 2 == 0 else COPPER[2]
                if x + y < 12:
                    c = COPPER[6] if int(r) % 2 == 0 else COPPER[3]
                t.px(x, y, c)
        t.rect(7, 7, 8, 8, GREEN[2])
        return t
    for y in range(4, 12):
        for x in range(4, 12):
            c = COPPER[5] if x % 2 == 0 else COPPER[2]
            if y == 4:
                c = COPPER[6] if x % 2 == 0 else COPPER[3]
            if y == 11:
                c = COPPER[1]
            t.px(x, y, c)
    for x in range(4, 12):
        t.px(x, 7, BRASS[4]); t.px(x, 8, BRASS[2])
    lamp(t, 7, 12, GREEN)
    return t


def radiator_fins(top=False):
    t = casing(ANDESITE, ANDE_WOOD, 5)
    for y in range(3, 13):
        for x in range(3, 13):
            if top:
                c = ANDESITE[6] if (x % 2 == 1) else DARK[2]
                if y in (3, 12):
                    c = ANDESITE[3]
            else:
                c = ANDESITE[5] if x % 2 == 1 else ANDESITE[1]
                if x % 2 == 1 and y == 3:
                    c = ANDESITE[6]
                if x % 2 == 1 and y == 12:
                    c = ANDESITE[2]
            t.px(x, y, c)
    return t


def capacitor_front(level):
    t = casing(BRASS, BRASS_WOOD, 6)
    cx, cy = 8.0, 7.5
    for y in range(3, 12):
        for x in range(3, 13):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = (dx * dx + dy * dy) ** 0.5
            if r >= 4.6:
                continue
            if r >= 3.5:
                c = BRASS[5] if (dx + dy) < -0.5 else (BRASS[2] if (dx + dy) > 0.5 else BRASS[3])
            elif r < 1.3:
                c = BRASS[6] if (dx + dy) < 0 else BRASS[4]
            elif abs(dx - dy) < 0.8 or abs(dx + dy) < 0.8:
                c = BRASS[4] if dy < 0 else BRASS[3]
            else:
                c = BRASS_WOOD[0]
            t.px(x, y, c)
    for i in range(4):
        lamp(t, 3 + i * 3, 12, CYAN, lit=(i < level))
    return t


def capacitor_top():
    t = casing(BRASS, BRASS_WOOD, 7)
    t.rect(6, 6, 9, 9, BRASS[2])
    t.rect(7, 7, 8, 8, BRASS[5])
    return t


def signal_interface(top=False):
    t = casing(BRASS, DARK, 8)
    if top:
        t.rect(5, 5, 10, 10, DARK[0])
        t.rect(6, 6, 9, 9, RED[1])
        t.px(6, 6, RED[3])
        return t
    t.rect(4, 4, 11, 8, "#2A1F1A")
    for x in range(5, 11):
        t.px(x, 6, "#FF9A3C" if x < 9 else "#5A2E14")
    t.px(5, 5, "#FFC27A")
    for x in range(4, 12):
        t.px(x, 4, "#44322A"); t.px(x, 8, "#604B40")
    lamp(t, 4, 10, RED)
    lamp(t, 10, 10, CYAN)
    return t


def creative_cell(top=False):
    t = casing(PURPLE, DARK, 9)
    for y in range(4, 12):
        for x in range(4, 12):
            if (x + y) % 3 == 0:
                t.px(x, y, PURPLE[5] if x + y < 15 else PURPLE[4])
            else:
                t.px(x, y, PURPLE[1])
    if not top:
        lamp(t, 7, 12, PURPLE)
    return t


def threat_relay(top=False):
    t = casing(BRASS, DARK, 13)
    cx, cy = 8.0, 7.5 if not top else 8.0
    for y in range(3, 13):
        for x in range(3, 13):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            r = (dx * dx + dy * dy) ** 0.5
            if r >= 4.7:
                continue
            c = "#0E2A16"
            if 3.6 <= r < 4.7:
                c = GREEN[1] if (dx + dy) > 0 else GREEN[2]
            elif 1.6 <= r < 2.3:
                c = GREEN[0]
            if abs(dx - dy) < 0.6 and dx > 0 and r < 3.6:
                c = GREEN[3]
            t.px(x, y, c)
    t.px(5, 6, RED[3])
    if not top:
        lamp(t, 7, 12, RED)
    return t


def sector_distributor(top=False):
    t = casing(BRASS, DARK, 15)
    if top:
        cols = [CYAN[2], CYAN[3], GREEN[2], GREEN[3], BRASS[4], BRASS[5]]
        import math
        for y in range(3, 13):
            for x in range(3, 13):
                dx, dy = x + 0.5 - 8.0, y + 0.5 - 8.0
                r = (dx * dx + dy * dy) ** 0.5
                if r >= 4.8:
                    continue
                if r < 1.4:
                    t.px(x, y, BRASS[5] if dx + dy < 0 else BRASS[3])
                    continue
                a = (math.atan2(dy, dx) + math.pi) / (2 * math.pi)
                k = int(a * 6) % 6
                t.px(x, y, DARK[0] if abs(a * 6 - round(a * 6)) < 0.08 else cols[k])
        return t
    t.rect(3, 3, 12, 10, DARK[0])
    heights = [5, 3, 4, 6, 2, 4]
    cols = [CYAN[2], CYAN[3], GREEN[2], GREEN[3], BRASS[4], BRASS[5]]
    for i in range(6):
        x = 4 + i + (i // 2)
        if x > 11:
            x = 11
        for k in range(heights[i]):
            t.px(x, 9 - k, cols[i])
        t.px(x, 9 - heights[i] + 1 if heights[i] else 9, "#FFFFFF" if i == 3 else cols[i])
    for x in range(3, 13):
        t.px(x, 3, DARK[2]); t.px(x, 10, BRASS[2])
    lamp(t, 7, 12, CYAN)
    return t


def frequency_modulator(top=False):
    t = casing(BRASS, BRASS_WOOD, 14)
    for (y0, y1) in ((4, 6), (9, 11)):
        t.rect(4, y0, 11, y1, DARK[1])
        for x in range(4, 12):
            t.px(x, y0, DARK[0])
            t.px(x, y1, BRASS[2])
        t.rect(6, y0 + 1, 9, y1 - 1, BRASS_WOOD[0])
    for x in range(4, 12):
        t.px(x, 7, CYAN[2] if x % 2 == 0 else CYAN[3])
        t.px(x, 8, CYAN[1])
    if top:
        t.rect(6, 6, 9, 9, CYAN[2])
        t.px(6, 6, CYAN[4])
    return t


def pattern_projector(top=False):
    t = casing(BRASS, DARK, 15)
    cols = [CYAN[3], BRASS[5], PURPLE[4], GREEN[2]]
    for y in range(3, 13):
        for x in range(3, 13):
            dx, dy = x + 0.5 - 8.0, y + 0.5 - 8.0
            r = (dx * dx + dy * dy) ** 0.5
            if r >= 4.8:
                continue
            if r < 1.3:
                c = "#FFFFFF"
            else:
                c = cols[int(r) % 4]
                if dx + dy > 1:
                    c = DARK[3] if r >= 4.0 else c
            t.px(x, y, c)
    if not top:
        t.px(4, 12, CYAN[4]); t.px(11, 12, BRASS[6])
    return t


def style_card_base():
    t = Tex()
    rows = [
        "................",
        "................",
        "...OOOOOOOOOO...",
        "...OPPPPPPPPO...",
        "...OPHHHHHHPO...",
        "...OPHPPPPHPO...",
        "...OPHPPPPHPO...",
        "...OPHHHHHHPO...",
        "...OPPPPPPPPO...",
        "...OPDDDDDDPO...",
        "...OPPPPPPPPO...",
        "...OPDDDDPPPO...",
        "...OPPPPPPPPO...",
        "...OOOOOOOOOO...",
        "................",
        "................",
    ]
    pal = {"O": BRASS[1], "P": "#E9E1CF", "H": BRASS[4], "D": "#8C8577"}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                t.px(x, y, pal[ch])
    return t


def style_card_stripe():
    t = Tex()
    for x in range(4, 12):
        for y in (5, 6):
            t.px(x, y, "#FFFFFF" if y == 5 else "#C8C8C8")
    return t


def field_bus():
    t = Tex()
    for y in range(16):
        for x in range(16):
            v = noise(x, y, 11)
            band = y % 8
            base = [BRASS[5], BRASS[4], BRASS[4], BRASS[3], BRASS[3], BRASS[2], BRASS[2], BRASS[1]][band]
            if v > 0.92:
                base = BRASS[6]
            t.px(x, y, base)
    for x in range(16):
        t.px(x, 3, CYAN[3]); t.px(x, 11, CYAN[3])
    for x in (0, 5, 10, 15):
        for y in range(16):
            t.px(x, y, BRASS[1] if y % 8 > 3 else BRASS[2])
    return t


def field_bus_core():
    t = casing(BRASS, BRASS_WOOD, 12)
    t.rect(5, 5, 10, 10, DARK[1])
    t.rect(6, 6, 9, 9, CYAN[2])
    t.px(6, 6, CYAN[4]); t.px(7, 6, CYAN[3]); t.px(6, 7, CYAN[3])
    t.px(9, 9, CYAN[1])
    return t


def resonant_brass_ingot():
    t = Tex()
    rows = [
        "................",
        "................",
        "................",
        "................",
        "......OOOOOO....",
        ".....OLLLLLLO...",
        "....OLHHHMMMDO..",
        "...OLHHMMMMDDO..",
        "..OLHMMMcMMDDO..",
        "..OHMMMcMMDDO...",
        "..OMMMMMMDDO....",
        "..ODDDDDDDO.....",
        "...OOOOOOO......",
        "................",
        "................",
        "................",
    ]
    pal = {"O": BRASS[0], "L": BRASS[6], "H": BRASS[5], "M": BRASS[4], "D": BRASS[2], "c": PURPLE[4]}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                t.px(x, y, pal[ch])
    t.px(9, 6, CYAN[4]); t.px(6, 9, CYAN[3])
    return t


def field_coil():
    t = Tex()
    rows = [
        "................",
        "................",
        "...OOOOOOOOOO...",
        "...OBBBBBBBBO...",
        "....OCcCcCcO....",
        "....OcCcCcCO....",
        "....OCcCcCcO....",
        "....OcCkkcCO....",
        "....OCckkCcO....",
        "....OcCcCcCO....",
        "....OCcCcCcO....",
        "....OcCcCcCO....",
        "...OBBBBBBBBO...",
        "...OOOOOOOOOO...",
        "................",
        "................",
    ]
    pal = {"O": DARK[0], "B": BRASS[4], "C": COPPER[5], "c": COPPER[2], "k": CYAN[3]}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                t.px(x, y, pal[ch])
    for x in range(4, 12):
        t.px(x, 3, BRASS[6])
    return t


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
    b = os.path.join(root, "assets", "create_bulwark", "textures", "block")
    i = os.path.join(root, "assets", "create_bulwark", "textures", "item")
    out = {
        os.path.join(b, "field_dynamo_side.png"): field_dynamo_side(),
        os.path.join(b, "field_dynamo_end.png"): field_dynamo_end(),
        os.path.join(b, "regenerator_coil.png"): regenerator_coil(),
        os.path.join(b, "regenerator_coil_top.png"): regenerator_coil(True),
        os.path.join(b, "radiator_fins.png"): radiator_fins(),
        os.path.join(b, "radiator_fins_top.png"): radiator_fins(True),
        os.path.join(b, "flywheel_capacitor_top.png"): capacitor_top(),
        os.path.join(b, "signal_interface.png"): signal_interface(),
        os.path.join(b, "signal_interface_top.png"): signal_interface(True),
        os.path.join(b, "creative_field_cell.png"): creative_cell(),
        os.path.join(b, "creative_field_cell_top.png"): creative_cell(True),
        os.path.join(b, "threat_relay.png"): threat_relay(),
        os.path.join(b, "threat_relay_top.png"): threat_relay(True),
        os.path.join(b, "frequency_modulator.png"): frequency_modulator(),
        os.path.join(b, "frequency_modulator_top.png"): frequency_modulator(True),
        os.path.join(b, "sector_distributor.png"): sector_distributor(),
        os.path.join(b, "sector_distributor_top.png"): sector_distributor(True),
        os.path.join(b, "pattern_projector.png"): pattern_projector(),
        os.path.join(b, "pattern_projector_top.png"): pattern_projector(True),
        os.path.join(i, "style_card.png"): style_card_base(),
        os.path.join(i, "style_card_stripe.png"): style_card_stripe(),
        os.path.join(b, "field_bus.png"): field_bus(),
        os.path.join(b, "field_bus_core.png"): field_bus_core(),
        os.path.join(i, "resonant_brass_ingot.png"): resonant_brass_ingot(),
        os.path.join(i, "field_coil.png"): field_coil(),
    }
    for lvl in range(5):
        out[os.path.join(b, "flywheel_capacitor_%d.png" % lvl)] = capacitor_front(lvl)
    for path, tex in out.items():
        tex.save(path)
    print("wrote %d textures" % len(out))


if __name__ == "__main__":
    main()
