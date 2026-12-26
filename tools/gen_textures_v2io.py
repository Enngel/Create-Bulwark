import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_textures as g


def slot(t, x0, y0):
    t.rect(x0, y0, x0 + 3, y0 + 3, g.DARK[0])
    for i in range(4):
        t.px(x0 + i, y0 + 3, g.DARK[2])
        t.px(x0 + 3, y0 + i, g.DARK[2])
    t.px(x0, y0, "#0B0C0E")


def front():
    t = g.casing(g.BRASS, g.DARK, 31)
    for x in range(3, 14):
        t.px(x, 3, g.BRASS[5])
        t.px(x, 8, g.BRASS[2])
    for y in range(3, 9):
        t.px(3, y, g.BRASS[5])
        t.px(8, y, g.BRASS[3])
        t.px(13, y, g.BRASS[2])
    slot(t, 4, 4)
    slot(t, 9, 4)
    t.px(8, 9, g.COPPER[3])
    t.rect(5, 10, 10, 13, "#2A1F1A")
    for x in range(5, 11):
        t.px(x, 10, "#44322A")
        t.px(x, 13, "#604B40")
    t.px(7, 11, g.CYAN[3])
    t.px(8, 11, g.CYAN[2])
    t.px(8, 12, g.CYAN[1])
    return t


def side():
    t = g.casing(g.BRASS, g.DARK, 32)
    for x in range(4, 12):
        t.px(x, 7, g.COPPER[4])
        t.px(x, 8, g.COPPER[1])
    for x in (4, 7, 10):
        t.px(x, 6, g.COPPER[5])
        t.px(x + 1, 6, g.COPPER[3])
    return t


def top():
    t = g.casing(g.BRASS, g.DARK, 33)
    cx, cy = 7.5, 7.5
    for y in range(4, 12):
        for x in range(4, 12):
            dx, dy = x - cx, y - cy
            r = (dx * dx + dy * dy) ** 0.5
            if 3.0 <= r < 3.9:
                t.px(x, y, g.COPPER[5] if dx + dy < 0 else g.COPPER[2])
            elif 1.5 <= r < 2.2:
                t.px(x, y, g.COPPER[3] if dx + dy < 0 else g.COPPER[1])
    t.rect(7, 7, 8, 8, g.BRASS[4])
    t.px(7, 7, g.BRASS[6])
    return t


def energy_port_front():
    t = g.casing(g.BRASS, g.DARK, 34)
    t.rect(4, 3, 11, 12, "#25211D")
    for y in (4, 7, 10):
        t.px(5, y, g.COPPER[5])
        t.px(6, y, g.COPPER[3])
        t.px(9, y, g.CYAN[4])
        t.px(10, y, g.CYAN[2])
    t.px(7, 5, g.BRASS[5])
    t.px(8, 6, g.BRASS[3])
    t.px(7, 7, g.BRASS[2])
    t.px(8, 8, g.BRASS[4])
    t.px(7, 9, g.BRASS[5])
    t.px(8, 10, g.BRASS[3])
    return t


def energy_port_side():
    t = g.casing(g.BRASS, g.DARK, 35)
    for y in (5, 8, 11):
        t.rect(3, y, 12, y + 1, "#33251E")
        for x in (4, 7, 10):
            t.px(x, y, g.COPPER[5])
            t.px(x + 1, y + 1, g.COPPER[2])
    return t


def energy_port_top():
    t = g.casing(g.BRASS, g.DARK, 36)
    t.rect(4, 4, 11, 11, "#27211D")
    for x in range(5, 11):
        t.px(x, 5, g.COPPER[5])
        t.px(x, 10, g.COPPER[2])
    for y in range(6, 10):
        t.px(5, y, g.COPPER[5])
        t.px(10, y, g.COPPER[2])
    t.px(7, 7, g.CYAN[4])
    t.px(8, 7, g.CYAN[3])
    t.px(7, 8, g.CYAN[3])
    t.px(8, 8, g.CYAN[1])
    return t


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
    b = os.path.join(root, "assets", "create_bulwark", "textures", "block")
    out = {
        os.path.join(b, "field_link_front.png"): front(),
        os.path.join(b, "field_link.png"): side(),
        os.path.join(b, "field_link_top.png"): top(),
        os.path.join(b, "field_energy_port_front.png"): energy_port_front(),
        os.path.join(b, "field_energy_port.png"): energy_port_side(),
        os.path.join(b, "field_energy_port_top.png"): energy_port_top(),
    }
    for path, tex in out.items():
        tex.save(path)
    print("wrote %d textures" % len(out))


if __name__ == "__main__":
    main()
