import json
import os
import re
import sys

from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "create_bulwark")
JAVA = os.path.join(HERE, "..", "src", "main", "java", "com", "en001", "bulwark", "core", "CardIcons.java")
INK = "121417"
CARD = {"perk": ("C9A6F0", "8E5BD0", "5A2D73", "24122E"), "shape": ("C9F2FF", "47B3D9", "1B4E66", "101C22")}

COL = {
    "C": "C9F2FF", "c": "47B3D9", "n": "2E8FB8", "W": "FFFFFF", "w": "E4DCC8", "q": "A39B8A",
    "B": "F7D488", "b": "E8B85A", "a": "B57E33", "S": "C3CCD1", "s": "8C969D", "t": "5E666D",
    "Y": "FFF0A0", "y": "FFD24A", "O": "FF8A3A", "o": "C04A1A", "R": "FF7A55", "r": "E8432E", "d": "A3261C",
    "G": "9BF5A0", "g": "4FBF5F", "e": "2F7A3F", "k": "121417", "u": "7A4E22", "U": "4A2A14",
    "V": "C9A6F0", "v": "8E5BD0",
}

ARCH = [(5, 10), (3, 12), (2, 13), (1, 14), (1, 14)]
SHAPE = {
    "dome": ARCH + [(0, 15)] * 11,
    "bubble": ARCH + [(0, 15)] * 6 + ARCH[::-1],
    "plain": [(2, 13)] + [(1, 14)] * 14 + [(2, 13)],
    "hull": [(0, 15)] * 10 + [(1, 14), (2, 13), (3, 12), (4, 11), (5, 10), (6, 9)],
}

ICONS = {
    "rim_bracing": ("dome", """
...cCCc...
.cC....Cc.
.C......c.
C........c
c........n
c........n
BBBBBBBBBB
aaaaaaaaaa
.Bb.Bb.Bb.
.aa.aa.aa."""),
    "blast_skirt": ("dome", """
.O..YY..O.
..OYWWYO..
.OYWWWWYO.
..OYWWYO..
GGgGGgGGgG
uCuuuuuuCu
uCuuuuuuCu
uUcuuuucUu
UUUccccUUU
UUUUUUUUUU"""),
    "sentry_light": ("dome", """
......YYYY
.....yYWYY
....yYWYYy
...yYWYYy.
.SSyYYYy..
SssSyYy...
SsttSy....
sSttss....
.ssss.....
.tttt....."""),
    "hearth": ("dome", """
.rr....rr.
rRRr..rRRr
RWRrrrrRrr
RRrrOOrrrr
rrrOYYOrrd
rrrOYYOrrd
.rrrOOrrd.
..rrrrrd..
...rrrd...
....rd...."""),
    "second_dawn": ("dome", """
....yy....
.y..yy..y.
..y....y..
...YYYY...
..YWWYYY..
y.YWYYYy.y
..YYYYyy..
CCCCCCCCCC
.nnnnnnnn.
...nnnn..."""),
    "rebound": ("bubble", """
O.......Cc
OO......Cc
.OO.....Cc
..OOO...Cc
....OOO.Cc
.....WWWCc
W..WWW..Cc
WWWW....Cc
WWW.....Cc
WWWW....Cc"""),
    "thermal_lining": ("bubble", """
....O.....
...OO.....
..OOYO.O..
..OYYOOO..
.OOYWYYO..
.OYWWWYO..
..OYYYO...
CCCCCCCCCC
nnnnnnnnnn
SsSsSsSsSs"""),
    "elastic_shell": ("bubble", """
SSSSSSSSSS
..gGGGGg..
.......Gg.
..gGGGGg..
.gG.......
..gGGGGg..
.......Gg.
..gGGGGg..
.gG.......
ssssssssss"""),
    "resonant_memory": ("bubble", """
C.Ss..Ss.C
c.Ss..Ss.c
c.Ss..Ss.c
n.Ss..Ss.n
..Ss..Ss..
..SSssss..
...Ssst...
....Ss....
....Bb....
....ba...."""),
    "feather_field": ("bubble", """
.......WWw
.....WWWsw
....WWWsWw
...WWWsWw.
..WWWsWWw.
..WWsWWw..
.WWsWWw...
.WsWww....
.qw.......
q........."""),
    "blast_baffles": ("hull", """
.SSSSSSSS.
.tttttttt.
.O........
OYO.......
YWYOSSSSSS
OYO.tttttt
.O........
.SSSSSSSS.
.tttttttt.
.........."""),
    "ram_plating": ("hull", """
SS.....y..
SsSS..y...
StssSS....
SsssssSS..
SssssssSSY
SsssssstOY
Ssssstt...
Sttttt....
stt...y...
.......y.."""),
    "slipstream": ("hull", """
......WW..
.....W..W.
........W.
WWWWWWWW..
..........
cccccccccc
..........
.nnnnnnn..
........n.
.....nnn.."""),
    "dock_crew": ("hull", """
.S..s.....
SS..Ss.g..
SS..SsgGg.
SSSSSs.g..
.SSSs.....
..Ss......
..Ss......
..Ss......
..Bb......
..ba......"""),
    "silent_running": ("hull", """
.......kRr
..WWWWkRr.
.WwwnkRrW.
WwwnkRrcwW
WwnkRrkcwW
WwkRrkccwW
.kRrcccwW.
kRrWWWWW..
Rr........
.........."""),
}

SHAPES = {
    "dome": ("dome", """
...CCCC...
.CCnnnnCC.
.CnnnnnnC.
CnnnnnnnnC
CnnnnnnnnC
cnnnBBnnnc
cnnnabnnnc
GGgGGgGGgG
uuuuuuuuuu
UUUUUUUUUU"""),
    "bubble": ("bubble", """
...CCCC...
.CCnnnnCC.
.CWWnnnnC.
CnWnnnnnnC
CnnnBBnnnC
cnnnabnnnc
cnnnnnnnnc
.cnnnnnnc.
.ccnnnncc.
...cccc..."""),
    "hull_skin": ("hull", """
..........
.....CC...
....CSSC..
.CCCCSSCC.
CSSSSSSSSC
CSBsBsBssC
cssssssssc
.cttttttc.
..cccccc..
.........."""),
}
PLAIN = {
    "perk": ("plain", """
VV......VV
V........v
..........
....VV....
...VvvV...
...VvvV...
....vv....
..........
v........v
vv......vv"""),
    "shape": ("plain", """
CC......CC
C........c
..........
..........
....CC....
....cc....
..........
..........
c........c
cc......cc"""),
}
SETS = {"perk": ICONS, "shape": SHAPES}


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def icon(kind, name):
    family, art = SETS[kind].get(name) or PLAIN[kind]
    edge_hi, edge_mid, edge_lo, body = CARD[kind]
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    spans = SHAPE[family]
    inside = {(x, y) for y, (a, b) in enumerate(spans) for x in range(a, b + 1)}

    def ring(cells):
        return {(x, y) for x, y in cells if {(x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)} - cells}
    outer = ring(inside)
    edge = ring(inside - outer)
    for x, y in inside:
        px[x, y] = rgb(INK if (x, y) in outer else body)
    for x, y in edge:
        px[x, y] = rgb(edge_hi if x + y < 9 else edge_lo if x + y > 21 else edge_mid)
    top = 2 if family == "hull" else 3
    for r, line in enumerate(art.strip("\n").split("\n")):
        assert len(line) == 10, (name, r, line)
        for c, ch in enumerate(line):
            p = (3 + c, top + r)
            if ch != "." and p in inside and p not in outer and p not in edge:
                px[p] = rgb(COL[ch])
    return im


def order(kind):
    with open(JAVA, encoding="utf-8") as f:
        block = re.search(r"%sS = List\.of\((.*?)\);" % kind.upper(), f.read(), re.S).group(1)
    ids = re.findall(r'"create_bulwark:(\w+)"', block)
    assert sorted(ids) == sorted(SETS[kind]), "CardIcons.java and this file differ: %s" % (set(ids) ^ set(SETS[kind]))
    return ids


def save(path, data):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def sheet(path):
    cards = [(k, n) for k in SETS for n in [*SETS[k], "plain"]]
    im = Image.new("RGB", (5 * 190, 4 * 170), (139, 139, 139))
    d = ImageDraw.Draw(im)
    for i, (kind, n) in enumerate(cards):
        x, y = 10 + (i % 5) * 190, 8 + (i // 5) * 170
        a = icon(kind, n)
        for s, ox in ((8, 0), (2, 134), (1, 170)):
            b = a.resize((16 * s, 16 * s), Image.NEAREST)
            im.paste(b, (x + ox, y), b)
        d.text((x, y + 132), "%s: %s" % (kind, n), fill=(20, 20, 20))
    im.save(path)


def main():
    if len(sys.argv) > 1:
        return sheet(sys.argv[1])
    for kind in SETS:
        tex, mod = os.path.join(ASSETS, "textures", "item", kind), os.path.join(ASSETS, "models", "card", kind)
        os.makedirs(tex, exist_ok=True)
        os.makedirs(mod, exist_ok=True)
        icon(kind, "plain").save(os.path.join(ASSETS, "textures", "item", kind + "_card.png"))
        overrides = []
        for i, n in enumerate(order(kind)):
            name = "create_bulwark:item/%s/%s" % (kind, n)
            icon(kind, n).save(os.path.join(tex, n + ".png"))
            save(os.path.join(mod, n + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": name}})
            overrides.append({"predicate": {"create_bulwark:" + kind: (i + 1) / 64}, "model": "create_bulwark:card/%s/%s" % (kind, n)})
        save(os.path.join(ASSETS, "models", "item", kind + "_card.json"),
             {"parent": "minecraft:item/generated", "textures": {"layer0": "create_bulwark:item/%s_card" % kind}, "overrides": overrides})
        print("wrote %d %s icons" % (len(overrides), kind))


if __name__ == "__main__":
    main()
