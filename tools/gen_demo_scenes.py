import math
from pathlib import Path

OUT = Path(__file__).resolve().parent / "client_lab" / "scenes"
B = "create_bulwark:"
G = -60
HEAD = ["hud off", "render 12", "fov 60", "cmd time set 5000", "cmd gamemode creative", "cmd gamerule doMobSpawning false",
        "cmd gamerule doDaylightCycle false", "cmd gamerule fallDamage false"]


def put(x, y, z, block):
    return f"cmd setblock {x} {y} {z} {block}"


def fill(a, b, block, mode=""):
    return f"cmd fill {a[0]} {a[1]} {a[2]} {b[0]} {b[1]} {b[2]} {block} {mode}".rstrip()


def look(name, eye, at, wait=30):
    return ["cam " + " ".join(map(str, eye + at)), f"wait {wait}", f"snap {name}"]


def boom(x, y, z):
    return f"cmd summon minecraft:tnt {x} {y} {z} {{fuse:1}}"


def perk(x, y, z, name):
    return f'cmd data merge block {x} {y} {z} {{PerkCard:{{id:"{B}perk_card",count:1,components:{{"{B}shield_perk":"{B}{name}"}}}}}}'


def factory():
    s = HEAD + [fill((-12, G - 1, -9), (12, G - 1, 9), "minecraft:polished_andesite"),
                fill((-12, G - 1, -9), (12, G - 1, -9), "minecraft:cut_copper"), fill((-12, G - 1, 9), (12, G - 1, 9), "minecraft:cut_copper")]
    s += [put(-11, G + 2, -5, "create:creative_motor[facing=east]"),
          fill((-10, G + 2, -5), (9, G + 2, -5), "create:shaft[axis=x]")]
    for x in (-8, -4, 0, 4, 8):
        s += [put(x, G + 2, -5, "create:cogwheel[axis=x]"), fill((x, G, -7), (x, G + 2, -7), "create:andesite_casing"),
              put(x, G, -3, "create:basin"), put(x, G + 2, -3, "create:mechanical_press")]
    s += [fill((-11, G, 3), (-9, G + 4, 5), "create:fluid_tank"), fill((9, G, 3), (11, G + 2, 5), "create:item_vault[axis=x]"),
          fill((-3, G, 7), (5, G, 7), "create:brass_casing"), put(-2, G + 1, 7, "create:cuckoo_clock[facing=north]")]
    s += [put(0, G, 2, B + "medium_shield_generator"), put(0, G - 1, 2, "minecraft:redstone_block"),
          fill((1, G, 2), (7, G, 2), B + "field_bus"), fill((-6, G, 2), (-1, G, 2), B + "field_bus"),
          put(2, G + 1, 2, B + "regenerator_coil"), put(4, G + 1, 2, B + "flywheel_capacitor"), put(6, G + 1, 2, B + "integrity_matrix"),
          put(-2, G, 3, B + "field_architect_table[facing=south]"), put(-4, G, 3, B + "field_analyzer[facing=south]"),
          put(-5, G, 1, B + "sector_distributor"), put(4, G, 3, B + "emergency_rack[facing=south]"), put(-3, G, 1, B + "field_impact_sensor"),
          f"fe 0 {G} 2 5000000", "wait 320", "cmd bulwark setintegrity 100"]
    s += look("a_plant", (9, G + 5, 11), (0, G, 1), 40) + look("a_outside", (26, G + 9, 24), (0, G + 4, 0), 40)
    s += [boom(12, G + 9, 6), "wait 5", "snap a_hit"]
    return s


def settlement():
    s = list(HEAD)
    homes = [("village/plains/houses/plains_small_house_1", -20, -4), ("village/plains/houses/plains_medium_house_1", -14, 9),
             ("village/plains/houses/plains_library_1", 9, -16), ("village/plains/houses/plains_temple_3", 12, 6),
             ("village/plains/houses/plains_small_house_4", -8, -20), ("village/plains/houses/plains_large_farm_1", -26, 6),
             ("village/plains/houses/plains_tannery_1", 2, 16), ("village/plains/houses/plains_armorer_house_1", 22, -6)]
    for name, x, z in homes:
        s.append(f"cmd place template minecraft:{name} {x} {G - 1} {z}")
    s += [fill((-2, G - 1, -24), (1, G - 1, 26), "minecraft:dirt_path"), fill((-26, G - 1, -2), (28, G - 1, 0), "minecraft:dirt_path"),
          *(fill((-32, y, -30), (34, y + 6, 30), "minecraft:oak_planks", "replace minecraft:jigsaw") for y in (G - 1, G + 6)),
          fill((-4, G - 1, -4), (4, G - 1, 4), "minecraft:stone_bricks"), "wait 5",
          f"cam 2.6 {G + 1.5} 2.6 0 {G} 0", "wait 6", f"cmd item replace entity @s weapon.mainhand with {B}big_shield_generator", "wait 3",
          f"use 0 {G - 1} 0 up", "wait 6", "cmd item replace entity @s weapon.mainhand with minecraft:air",
          put(0, G - 1, 0, "minecraft:redstone_block"), f"cmd bulwark shape {B}dome", f"fe 0 {G} 0 50000000", "wait 400", "cmd bulwark setintegrity 100", "cmd bulwark setpulse 100"]
    s += look("b_square", (10, G + 5, 12), (0, G + 2, 0), 40) + look("b_dome", (52, G + 26, 50), (0, G + 4, 0), 60)
    s += ["cam 47 %d 36 22 %d 16" % (G + 18, G + 12), "wait 30", boom(24, G + 16, 18), boom(26, G + 10, 20), "wait 6", "snap b_attack", "wait 40",
          "cmd bulwark setintegrity 100", "cmd time set 18000"] + look("b_night", (46, G + 14, 40), (0, G + 6, 0), 60)
    return s


def ribs(length, beam, power):
    return {z: round(beam * (1 - abs(z / (length + 0.5)) ** power)) for z in range(-length, length + 1)}


def ship():
    s = HEAD + [fill((-26, G - 3, -34), (26, G - 3, 34), "minecraft:sand"), fill((-26, G - 2, -34), (26, G - 1, 34), "minecraft:air")]
    y0 = G - 2
    for z, w in ribs(15, 4, 3).items():
        for dy, cut in enumerate((2, 1, 0, 0)):
            h = max(0, w - cut)
            s.append(fill((-h, y0 + dy, z), (h, y0 + dy, z), ("minecraft:dark_oak_planks", "minecraft:spruce_planks", "minecraft:spruce_planks",
                                                              "minecraft:stripped_dark_oak_wood")[dy]))
        if w > 1:
            s.append(fill((-w + 1, y0 + 2, z), (w - 1, y0 + 3, z), "minecraft:air"))
            s.append(fill((-w + 1, y0 + 1, z), (w - 1, y0 + 1, z), "minecraft:oak_planks"))
    d = y0 + 2
    s += [fill((-2, d, 7), (2, d + 3, 11), "minecraft:spruce_planks", "hollow"), fill((-1, d + 2, 7), (1, d + 2, 7), "minecraft:glass"),
          put(0, d, 7, "minecraft:air"), put(0, d + 1, 7, "minecraft:air"), fill((0, d, -3), (0, d + 11, -3), "minecraft:stripped_spruce_log"),
          fill((-4, d + 10, -3), (4, d + 10, -3), "minecraft:stripped_spruce_log[axis=x]"), fill((-4, d + 4, -4), (4, d + 9, -4), "minecraft:white_wool"),
          fill((-4, d + 6, -4), (4, d + 6, -4), "minecraft:light_blue_wool"), put(2, d + 4, 9, "minecraft:lantern"), put(-2, d + 4, 9, "minecraft:lantern"),
          put(0, d, 2, B + "hull_shield_generator[facing=south]"), put(0, d, 3, "minecraft:redstone_block"), put(1, d, 2, B + "field_bus"),
          put(2, d, 2, B + "shape_lens"), put(1, d, 1, B + "integrity_matrix"), put(0, d + 1, 2, B + "creative_field_cell"),
          perk(2, d, 2, "ram_plating"), f"fuel 0 {d} 2 minecraft:coal_block 64", "wait 40", "cam 14 -48 -20 0 -56 0",
          f"cmd sable assemble area -5 {y0} -15 5 {d + 11} 15", "wait 10",
          fill((-26, G - 2, -34), (26, G - 1, 34), "minecraft:water", "keep"), "wait 240", "cmd bulwark setintegrity 100"]
    s += look("d_ship", (17, G + 7, -23), (0, G + 3, 0), 50) + look("d_deck", (5, G + 6, 12), (0, G + 1, 0), 30)
    s += look("d_side", (-17, G + 5, -19), (0, G + 3, 0), 30) + [boom(-5, G + 3, -4), "wait 9", "snap d_hit", "wait 40", "cmd bulwark setintegrity 100", "wait 5"]
    return s


def airship():
    s = list(HEAD)
    y0 = G + 14
    s.append(fill((-2, y0 - 1, -4), (2, y0 - 1, 4), "minecraft:barrier"))
    c = y0 + 12
    for z in range(-15, 16):
        k = math.sqrt(max(0, 1 - (z / 15.5) ** 2))
        rx, ry = 6.4 * k, 5.4 * k
        colour = "minecraft:orange_wool" if abs(z) in (4, 5, 11) else "minecraft:white_wool"
        for dy in range(-6, 7):
            if abs(dy) <= ry:
                w = round(rx * math.sqrt(max(0, 1 - (dy / max(ry, 0.1)) ** 2)))
                s.append(fill((-w, c + dy, z), (w, c + dy, z), colour))
    s += [fill((-2, y0, -7), (2, y0, 7), "minecraft:dark_oak_planks"), fill((-2, y0 + 1, -7), (2, y0 + 1, 7), "minecraft:spruce_planks"),
          fill((-1, y0 + 1, -6), (1, y0 + 1, 6), "minecraft:air"), fill((-1, y0 + 4, -7), (1, y0 + 4, 7), "minecraft:dark_oak_slab")]
    for x in (-2, 2):
        for z in (-7, 0, 7):
            s.append(fill((x, y0 + 1, z), (x, c - 4, z), "minecraft:dark_oak_fence"))
    s += [put(0, y0 + 1, 3, B + "hull_shield_generator[facing=south]"), put(0, y0 + 1, 4, "minecraft:redstone_block"),
          put(1, y0 + 1, 3, B + "field_bus"), put(1, y0 + 1, 2, B + "shape_lens"), put(0, y0 + 2, 3, B + "creative_field_cell"),
          f"fuel 0 {y0 + 1} 3 minecraft:coal_block 64", "wait 40", f"cam 20 {y0 + 4} -20 0 {y0 + 6} 0",
          f"cmd sable assemble area -7 {y0} -15 7 {c + 6} 15", "wait 200", f"cmd bulwark shape {B}bubble", "wait 60", "cmd bulwark setintegrity 100"]
    s += look("f_airship", (24, y0 + 2, -26), (0, y0 + 7, 0), 60) + look("f_below", (12, G + 1, 14), (0, y0 + 6, 0), 40)
    s += [boom(14, y0 + 8, 4), "wait 5", "snap f_hit", "cmd time set 18000"] + look("f_night", (-24, y0 + 6, 24), (0, y0 + 7, 0), 60)
    return s


def hull_plant(x, y, z, extra=()):
    return [put(x, y, z, B + "hull_shield_generator[facing=south]"), put(x, y - 1, z, "minecraft:redstone_block"),
            put(x + 1, y, z, B + "field_bus"), put(x + 1, y, z - 1, B + "shape_lens"), put(x - 1, y, z, B + "field_bus"),
            put(x - 1, y, z - 1, B + "emergency_rack[facing=north]"), *extra, f"fuel {x} {y} {z} minecraft:coal_block 64"]


def truck():
    s = HEAD + [fill((-14, G - 1, -60), (14, G - 1, 60), "minecraft:gravel"), fill((-5, G - 1, -60), (5, G - 1, 60), "minecraft:gray_concrete"),
                fill((0, G - 1, -60), (0, G - 1, 60), "minecraft:white_concrete")]
    y = G + 1
    s += [fill((-2, y, -8), (2, y, 8), "create:industrial_iron_block"), fill((-2, y + 1, -8), (2, y + 1, -8), "minecraft:orange_concrete"),
          fill((-2, y + 1, -7), (2, y + 4, -4), "minecraft:orange_concrete", "hollow"), fill((-1, y + 2, -7), (1, y + 3, -7), "minecraft:glass"),
          fill((-2, y + 3, -6), (-2, y + 3, -5), "minecraft:glass"), fill((2, y + 3, -6), (2, y + 3, -5), "minecraft:glass"),
          put(-1, y + 1, -8, "minecraft:pearlescent_froglight"), put(1, y + 1, -8, "minecraft:pearlescent_froglight"),
          fill((-2, y + 1, -2), (2, y + 1, 8), "create:andesite_casing"), fill((-2, y + 2, -2), (-2, y + 2, 8), "create:andesite_bars"),
          fill((2, y + 2, -2), (2, y + 2, 8), "create:andesite_bars"), fill((-1, y + 2, 4), (0, y + 3, 6), "create:item_vault[axis=z]"),
          fill((-1, y + 2, 7), (1, y + 2, 7), "minecraft:barrel"), put(1, y + 2, 5, "minecraft:barrel"), put(1, y + 3, 7, "minecraft:barrel")]
    for z in (-6, 3, 6):
        s += [fill((-2, y, z), (2, y, z), "create:shaft[axis=x]"), put(-3, y, z, "create:crushing_wheel[axis=x]"), put(3, y, z, "create:crushing_wheel[axis=x]")]
    s += hull_plant(0, y + 2, 0, [put(0, y + 3, 0, B + "creative_field_cell")])
    s += ["wait 40", f"cam 12 {G + 8} -20 0 {G + 2} 0", f"cmd sable assemble area -4 {y - 1} -9 4 {y + 6} 9", "wait 240", "cmd bulwark setintegrity 100"]
    s += look("c_truck", (11, G + 6, -15), (0, G + 2, 0), 50) + look("c_bed", (5, G + 7, 12), (0, G + 3, 0), 30)
    s += [boom(-5, G + 3, -7), "wait 4"] + look("c_hit", (-12, G + 5, -14), (0, G + 2, 0), 3)
    s += ["wait 40", "cam 14 -55 -26 0 -58 -16", "cmd sable physics translation @e add 0 0 -8 global", "wait 12", "snap c_moving", "wait 10",
          boom(4, G + 3, -20), "wait 4", "snap c_moving_hit", "wait 40", "cmd sable info @e"]
    return s


def submarine():
    s = HEAD + [fill((-17, G - 1, -23), (17, G - 1, 23), "minecraft:sand"), fill((-17, G, -23), (17, G + 14, 23), "minecraft:glass", "hollow"),
                fill((-16, G + 14, -22), (16, G + 14, 22), "minecraft:air"), fill((-16, G, -22), (16, G, 22), "minecraft:sand")]
    c = G + 7
    for z in range(-11, 12):
        k = math.sqrt(max(0, 1 - (z / 11.6) ** 2))
        r = 3.4 * k
        for dy in range(-3, 4):
            if abs(dy) <= r:
                w = round(math.sqrt(max(0, r * r - dy * dy)))
                s.append(fill((-w, c + dy, z), (w, c + dy, z), "minecraft:waxed_cut_copper" if dy > -2 else "minecraft:waxed_exposed_cut_copper"))
        if r > 2.4:
            s.append(fill((-1, c - 1, z), (1, c + 1, z), "minecraft:air"))
            s.append(fill((-2, c, z), (2, c, z), "minecraft:air"))
    s += [fill((-1, c - 2, -7), (1, c - 2, 7), "minecraft:spruce_planks"), fill((-1, c, -10), (1, c + 1, -9), "minecraft:glass"),
          fill((0, c, 12), (0, c, 12), "create:shaft[axis=z]"), put(0, c, 13, "create:mechanical_crafter"), put(0, c, 13, "create:encased_fan[facing=south]"),
          fill((-1, c + 3, -2), (1, c + 5, 2), "minecraft:waxed_cut_copper", "hollow"), fill((0, c + 6, 0), (0, c + 8, 0), "create:brass_bars"),
          put(3, c, 4, "minecraft:glass"), put(3, c, 0, "minecraft:glass"), put(3, c, -4, "minecraft:glass"),
          put(-3, c, 4, "minecraft:glass"), put(-3, c, 0, "minecraft:glass"), put(-3, c, -4, "minecraft:glass"),
          put(0, c - 1, 6, "minecraft:lantern"), put(0, c - 1, -6, "minecraft:lantern")]
    s += hull_plant(0, c - 1, 3, [put(0, c, 3, B + "creative_field_cell")])
    s += ["wait 20", f"cam 15 {c + 2} -20 0 {c} 0", f"cmd sable assemble area -4 {c - 3} -12 4 {c + 8} 13", "wait 10",
          fill((-16, G + 1, -22), (16, G + 13, 22), "minecraft:water", "keep"), "wait 240", "cmd bulwark setintegrity 100"]
    s += look("e_tank", (34, G + 12, -34), (0, c, 0), 60) + look("e_near", (12, c + 2, -14), (0, c, 0), 40)
    s += look("e_inside", (0.5, c - 2.6, -4), (0, c - 3.6, 4), 40)
    s += [f"cam 13 {c + 2} -14 0 {c} 0", "wait 20", boom(-6, c, -5), boom(7, c, -6), "wait 4", "snap e_hit", "wait 30",
          "cmd sable physics translation @e add 0 0 -4 global", "wait 14", "snap e_moving", "cmd sable info @e"]
    return s


def link(x, y, z, facing, source, target, line=0, label=""):
    name = f",Label:\"{label}\"" if label else ""
    return put(x, y, z, f"create:display_link[facing={facing}]{{Source:{{Id:\"{source}\"{name}}},TargetOffset:[I;"
                        f"{target[0] - x},{target[1] - y},{target[2] - z}],TargetLine:{line}}}")


def hand(x, y, z, side, item):
    return [f"cmd item replace entity @s weapon.mainhand with {item}", "wait 3", f"use {x} {y} {z} {side}", "wait 5"]


def service():
    s = HEAD + [fill((-9, G - 1, -7), (9, G - 1, 7), "minecraft:polished_andesite"), fill((-9, G - 1, 7), (9, G - 1, 7), "minecraft:waxed_cut_copper"),
                fill((-5, G, -4), (5, G + 4, -4), "minecraft:deepslate_bricks"), fill((-5, G + 4, -4), (5, G + 4, 0), "minecraft:waxed_cut_copper_slab"),
                fill((-5, G, -4), (-5, G + 3, -1), "minecraft:deepslate_bricks"), fill((5, G, -4), (5, G + 3, -1), "minecraft:deepslate_bricks"),
                put(-3, G + 3, -1, "minecraft:lantern[hanging=true]"), put(3, G + 3, -1, "minecraft:lantern[hanging=true]"),
                put(0, G, -2, B + "medium_shield_generator[facing=south]"), "wait 4", put(1, G, -2, B + "service_meter[facing=south]"),
                fill((2, G, -2), (3, G, -2), B + "field_bus"), put(3, G, -1, B + "emergency_rack[facing=south]"),
                put(-1, G, -2, B + "field_bus"), put(-2, G, -2, B + "field_bus"), put(-2, G, -1, B + "field_analyzer[facing=south]"),
                put(-1, G, -1, "minecraft:waxed_copper_grate"), put(2, G, -1, "minecraft:waxed_copper_grate"),
                put(1, G + 1, -2, "minecraft:stone_button[face=floor,facing=south]"),
                fill((-2, G + 3, -3), (2, G + 3, -3), "create:display_board[facing=south]"), put(3, G + 3, -3, "create:cogwheel[axis=z]"),
                put(3, G + 3, -4, "create:creative_motor[facing=south]{ScrollValue:64}"),
                link(1, G - 1, -2, "down", B + "paid_time", (0, G + 3, -3)), put(1, G - 1, -1, "minecraft:polished_andesite"),
                f"fe 0 {G} -2 5000000",
                f"cmd data merge block 3 {G} -1 {{Cell0:40000.0d,Cell1:18000.0d}}", "wait 120", f"cam 1.5 {G + 2.6} 2.5 1 {G} -2", "wait 10", "snap h_closed",
                "cmd item replace entity @s weapon.mainhand with minecraft:air", "wait 3", f"use 1 {G + 1} -2 up", "wait 30", f"use 1 {G + 1} -2 up", "wait 200",
                "cmd bulwark setintegrity 100", "wait 60", f"ask data get block 1 {G} -2 Left"]
    s += look("h_paid", (1.5, G + 2.6, 2.5), (1, G, -2), 40) + look("h_board", (0.5, G + 2.2, 2.2), (0.5, G + 3, -3), 20) + look("h_field", (20, G + 8, 20), (0, G + 3, 0), 60)
    s += [boom(9, G + 6, 6), "wait 5", "snap h_hit", "wait 40", f"cmd data merge block 1 {G} -2 {{Left:40L}}", "wait 80"]
    s += look("h_over", (20, G + 8, 20), (0, G + 3, 0), 20)
    return s


def control():
    s = HEAD + [fill((-9, G - 1, -5), (9, G - 1, 6), "minecraft:polished_andesite"), fill((-9, G, -5), (9, G + 6, -5), "minecraft:smooth_stone"),
                fill((-9, G, -5), (-9, G + 6, 6), "minecraft:smooth_stone"), fill((9, G, -5), (9, G + 6, 6), "minecraft:smooth_stone"),
                fill((-9, G + 6, -5), (9, G + 6, 6), "minecraft:smooth_stone"), fill((-7, G + 6, -2), (7, G + 6, -2), "minecraft:pearlescent_froglight"), fill((-7, G + 6, 2), (7, G + 6, 2), "minecraft:pearlescent_froglight"),
                fill((-9, G, 6), (9, G + 1, 6), "minecraft:smooth_stone"), fill((-9, G + 2, 6), (9, G + 5, 6), "minecraft:tinted_glass"),
                put(8, G, -4, "minecraft:redstone_block"), put(7, G, -4, B + "medium_shield_generator[facing=south]"), "wait 4",
                fill((-1, G, -4), (6, G, -4), B + "field_bus"),
                put(6, G, -3, B + "emergency_rack[facing=south]"), put(5, G, -3, B + "field_analyzer[facing=south]"),
                put(4, G, -3, B + "field_architect_table[facing=south]"), put(3, G, -3, B + "signal_interface"), put(3, G + 1, -3, "minecraft:lever[face=floor,facing=south]"),
                put(2, G, -3, B + "field_impact_sensor"), put(2, G, -2, "minecraft:redstone_lamp"), put(1, G, -3, "minecraft:smooth_stone"),
                put(5, G + 1, -4, B + "regenerator_coil"), put(4, G + 1, -4, B + "flywheel_capacitor"), put(6, G + 1, -4, B + "integrity_matrix"),
                put(-1, G, -5, B + "signal_interface"), fill((-1, G + 2, -6), (1, G + 3, -6), "minecraft:smooth_stone"),
                fill((-1, G + 2, -5), (1, G + 3, -5), "minecraft:air"),
                fill((-8, G + 2, -4), (-3, G + 4, -4), "create:display_board[facing=south]"), put(-2, G + 3, -4, "create:cogwheel[axis=z]"),
                put(-2, G + 3, -5, "create:andesite_encased_shaft[axis=z]"), put(-2, G + 3, -6, "create:creative_motor[facing=south]{ScrollValue:64}"),
                put(0, G, -3, B + "threat_relay"), link(0, G + 1, -3, "up", B + "field_report", (-5, G + 4, -4)),
                f"fe 7 {G} -4 5000000",
                f"cam 0 {G + 1.6} -1.6 0 {G + 2} -5", "wait 10"]
    for x in (-1, 0, 1):
        s += hand(x, G + 2, -6, "south", "computercraft:monitor_advanced")
    for x in (-1, 0, 1):
        s += hand(x, G + 3, -6, "south", "computercraft:monitor_advanced")
    s += ["cmd item replace entity @s weapon.mainhand with minecraft:air", put(-1, G + 1, -5, "computercraft:computer_advanced[facing=south]{ComputerId:5,On:1b}"),
          "wait 300", "cmd bulwark setintegrity 100",
          f"cmd data merge block 6 {G} -3 {{Cell0:40000.0d,Cell1:40000.0d,Cell2:12000.0d}}", "wait 100"]
    s += look("j_room", (3, G + 3.2, 4.6), (-0.5, G + 1.6, -4), 40) + look("j_screen", (0.4, G + 2.4, -1.4), (0, G + 2.4, -5), 20)
    s += look("j_board", (-5, G + 3.2, 0), (-5.5, G + 3, -4), 20)
    s += [f"cam 3 {G + 3.2} 4.6 -0.5 {G + 1.6} -4", "wait 10", boom(2, G + 14, 12), "wait 10", "snap j_alarm", "wait 30", "snap j_after", f"use 3 {G + 1} -3 up", "wait 60",
          "snap j_standby"]
    return s


def expedition():
    s = HEAD + ["render 10"]
    s += [fill((-4, G - 1, -4), (4, G - 1, 4), "minecraft:stone_bricks"), fill((-4, G, -4), (4, G + 3, -4), "minecraft:spruce_planks"),
          fill((-4, G, -4), (-4, G + 3, 2), "minecraft:spruce_planks"), fill((-4, G + 4, -4), (4, G + 4, 3), "minecraft:spruce_slab"),
          fill((4, G, 3), (4, G + 3, 3), "minecraft:spruce_log"), fill((-4, G, 3), (-4, G + 3, 3), "minecraft:spruce_log"),
          f"cam 4 {G + 2.5} 5 0 {G} 0", "wait 6", *hand(0, G - 1, 0, "up", B + "medium_shield_generator"),
          put(0, G - 1, 0, "minecraft:redstone_block"), put(-1, G, 0, B + "field_bus"), put(-2, G, 0, B + "emergency_rack[facing=south]"),
          f"fe 0 {G} 0 5000000", "wait 260", "cmd bulwark setintegrity 100",
          "cmd item replace entity @s weapon.mainhand with " + B + "field_anchor", "wait 3", f"use 0 {G} 0 south", "wait 10"]
    x = 60
    s += [f"cam {x + 3} {G + 3} 6 {x} {G} 0", "wait 60", fill((x - 7, G - 1, -7), (x + 7, G - 1, 7), "minecraft:coarse_dirt", "replace minecraft:grass_block"),
          fill((x - 7, G, -9), (x + 7, G + 4, -6), "minecraft:stone"), fill((x - 5, G + 5, -9), (x + 5, G + 6, -7), "minecraft:stone"),
          fill((x - 1, G, -9), (x + 1, G + 2, -6), "minecraft:air"), fill((x - 2, G, -6), (x - 2, G + 2, -6), "minecraft:oak_log"),
          fill((x + 2, G, -6), (x + 2, G + 2, -6), "minecraft:oak_log"), fill((x - 2, G + 3, -6), (x + 2, G + 3, -6), "minecraft:oak_log[axis=x]"),
          fill((x, G, -9), (x, G, 3), "minecraft:rail"), put(x - 4, G + 2, -6, "minecraft:iron_ore"), put(x + 4, G + 1, -6, "minecraft:copper_ore"),
          put(x + 5, G + 3, -6, "minecraft:coal_ore"),
          *[fill((x + 4 + i, G + 2 - abs(i), 1), (x + 4 + i, G + 2 - abs(i), 4), "minecraft:white_wool") for i in range(-2, 3)],
          put(x - 3, G, 3, "minecraft:campfire"), put(x - 5, G, 0, "minecraft:barrel"), put(x - 5, G, 1, "minecraft:barrel"), put(x - 5, G + 1, 0, "minecraft:barrel"),
          put(x - 4, G, 5, "minecraft:lantern"), f"cam {x + 1} {G + 3} 4 {x - 2} {G} 0", "wait 10",
          f"use {x - 2} {G - 1} 0 up", "wait 100", "cmd item replace entity @s weapon.mainhand with minecraft:air",
          f"ask data get block {x - 2} {G} 0 Shown", "wait 60"]
    s += look("g_camp", (x + 11, G + 6, 14), (x - 1, G + 2, -1), 60) + look("g_anchor", (x - 0.2, G + 1.6, 2.4), (x - 2, G + 0.4, 0), 30)
    s += [f"stores 0 {G} 0 {x - 2} {G} 0", "wait 40", f"stores 0 {G} 0 {x - 2} {G} 0", boom(x + 3, G + 4, 6), "wait 5", *look("g_hit", (x + 11, G + 6, 14), (x - 1, G + 2, -1), 1),
          put(0, G - 1, 0, "minecraft:stone"), "wait 60", f"ask data get block {x - 2} {G} 0 Shown", *look("g_cut", (x - 0.2, G + 1.6, 2.4), (x - 2, G + 0.4, 0), 30),
          f"cmd item replace entity @s weapon.mainhand with {B}emergency_cell 2", "wait 3", f"use {x - 2} {G} 0 south", "wait 20",
          f"ask data get block {x - 2} {G} 0 Shown", put(0, G - 1, 0, "minecraft:redstone_block"), "wait 260", f"ask data get block {x - 2} {G} 0 Shown",
          f"stores 0 {G} 0 {x - 2} {G} 0"]
    return s


def giant():
    s = list(HEAD) + ["render 16"]
    for i, (x, z) in enumerate([(-60, -40), (-30, -55), (20, -60), (55, -30), (60, 25), (25, 55), (-20, 60), (-55, 30)]):
        h = 10 + (i * 7) % 17
        s += [fill((x, G, z), (x + 9, G + h, z + 9), ("minecraft:stone_bricks", "minecraft:polished_andesite", "minecraft:bricks")[i % 3], "hollow"),
              fill((x, G + 3, z), (x + 9, G + h - 2, z + 9), "minecraft:light_blue_stained_glass", "replace minecraft:bricks") if i % 3 == 2
              else fill((x + 3, G + 2, z), (x + 6, G + h - 2, z), "minecraft:light_blue_stained_glass")]
    s += [fill((-3, G - 1, -3), (3, G - 1, 3), "minecraft:redstone_block"), "cam 9 -52 9 0 -60 0", "wait 6",
          put(0, G, 0, B + "gigantic_shield_generator"), f"fe 0 {G} 0 2000000000", "wait 260", "cmd bulwark setintegrity 100", "wait 160"]
    s += look("i_machine", (12, G + 7, 12), (0, G + 2, 0), 40) + look("i_inside", (30, G + 20, 38), (0, G + 6, 0), 60)
    s += look("i_far", (210, G + 45, 190), (0, G + 20, 0), 100) + ["perf giant_far 60", boom(80, G + 60, 60), "wait 6", "snap i_hit"]
    return s


def reactor():
    x, z, y, gen = -6, 0, G + 1, 5
    core = f"{x} {y} {z + 1}"
    ask = [f"ask data get block {core} Core", f"stores {gen} {y} 0", f"field {gen} {y} 0"]
    s = HEAD + [fill((-14, G - 1, -6), (13, G - 1, 8), "minecraft:polished_andesite"), fill((-14, G - 1, 8), (13, G - 1, 8), "minecraft:waxed_cut_copper"),
                fill((-12, G, -5), (1, G + 9, -5), "minecraft:deepslate_bricks"), fill((-12, G + 9, -5), (1, G + 9, -4), "minecraft:waxed_cut_copper_slab"),
                fill((-12, G, -4), (-12, G + 8, -4), "create:andesite_casing"), fill((1, G, -4), (1, G + 8, -4), "create:andesite_casing"),
                fill((-10, G + 7, -4), (-2, G + 8, -4), "create:display_board[facing=south]"), put(-1, G + 7, -4, "create:cogwheel[axis=z]"),
                put(-1, G + 7, -5, "create:creative_motor[facing=south]{ScrollValue:64}"),
                fill((x - 1, G, z - 1), (x + 1, G + 2, z + 1), B + "reactor_casing"), put(x, y, z, B + "reactor_fuel_channel"), put(x, y + 1, z, B + "reactor_rod_drive"),
                put(x, y, z + 1, B + "field_reactor_console[facing=south]"),
                put(x + 1, y + 1, z + 2, B + "reactor_fuel_injector[facing=south]"), put(x + 1, y + 2, z + 2, "create:chute"), put(x + 1, y + 3, z + 2, "minecraft:barrel[facing=up]"),
                fill((x - 2, y + 1, z - 1), (x - 2, y + 1, z + 1), B + "radiator_fins"),
                put(x + 2, y, z, B + "reactor_field_coupling[facing=east]"), fill((x + 3, y, z), (gen - 2, y, z), B + "field_bus"),
                *[put(i, G, z, "create:metal_girder") for i in range(x + 3, gen - 1, 2)],
                put(gen, G - 1, 0, "minecraft:redstone_block"), put(gen, y, 0, B + "large_shield_generator[facing=south]"),
                put(x, G, z + 2, "minecraft:lever[face=wall,facing=south]")]
    for i, (source, label) in enumerate([("state", "Reactor"), ("output", "Output"), ("temperature", "Core"), ("fuel", "Fuel items")]):
        s.append(link(x - 1 + i % 3, G + 2 * (i // 3), z - 2, "north", B + "reactor_" + source, (-6, G + 8, -4), i, label))
    s += ["wait 20", f"fuel {x + 1} {y + 3} {z + 2} {B}ember_briquette 64", "wait 100"]
    room, board = ((0, G + 5.5, 14), (-1.8, G + 3.6, 0)), ((-5.5, G + 7.5, 4), (-5.5, G + 7.9, -4))
    s += look("k_cold", *room, 30) + ["wait 1250", *ask, "wait 900", "cmd bulwark setintegrity 100", "wait 900"]
    s += look("k_room", *room, 40) + look("k_board", *board, 30) + ask + ["wait 600", *ask]
    s += look("k_outside", (56, G + 26, 62), (0, G + 14, 0), 60)
    s += [f"cam {gen} {G + 3} 5 {gen} {y} 0", "wait 10", "cmd bulwark power 175", "wait 1200", *ask] + look("k_load", *room, 40) + look("k_load_board", *board, 30)
    s += ["wait 600", *ask]
    s += [f"cam {x + 0.5} {G + 2.2} 4 {x + 0.5} {G + 0.8} 1", "wait 10", "cmd item replace entity @s weapon.mainhand with minecraft:air", "wait 3", "snap k_before",
          f"use {x} {G} {z + 2} north", "wait 12", "snap k_scram", *ask] + look("k_scram_board", *board, 120)
    s += ["wait 200", *ask, f"cam {x + 0.5} {G + 2.2} 4 {x + 0.5} {G + 0.8} 1", "wait 10", f"use {x} {G} {z + 2} north", "wait 1000", *ask]
    s += look("k_back", *room, 40) + look("k_back_board", *board, 30)
    s += ["cmd time set 18000"] + look("k_night", (-1.2, G + 5.6, 4.8), (x + 0.5, G + 2.6, 0.5), 60)
    return s


for name, scene in {"factory": factory, "settlement": settlement, "truck": truck, "ship": ship, "submarine": submarine,
                    "airship": airship, "expedition": expedition, "service": service, "giant": giant, "control": control,
                    "reactor": reactor}.items():
    text = "\n".join(scene()) + "\n"
    (OUT / f"demo_{name}.txt").write_text(text, encoding="utf-8", newline="\n")
    print(name, text.count("\n"), "lines")
