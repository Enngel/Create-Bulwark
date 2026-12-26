import json
import os
import sys

if "--force" not in sys.argv:
    sys.exit("gen_generator_classes.py writes shipped files that have since been edited by hand (standalone build, 0.11.0-sa.3). "
             "See docs/maintainer/generators.md: run it with --force into a scratch folder and compare first.")
sys.argv = [a for a in sys.argv if a != "--force"]

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "create_bulwark")
DATA = os.path.join(ROOT, "data", "create_bulwark")

CLASSES = {
    "hull": dict(rmin=0, rmax=8, rdef=2, s=20, integ=3000, cost=75, down=3, cold=2, slots=16, foot=None),
    "small": dict(rmin=1, rmax=64, rdef=8, s=3, integ=4000, cost=80, down=3, cold=2, slots=8, foot=None),
    "medium": dict(rmin=8, rmax=96, rdef=16, s=5, integ=8000, cost=70, down=5, cold=3, slots=16, foot="1x1x2"),
    "big": dict(rmin=16, rmax=128, rdef=32, s=8, integ=16000, cost=62, down=8, cold=4, slots=24, foot="3x3x2"),
    "large": dict(rmin=32, rmax=192, rdef=48, s=12, integ=32000, cost=55, down=12, cold=5, slots=40, foot="3x3x3"),
    "gigantic": dict(rmin=48, rmax=256, rdef=64, s=20, integ=64000, cost=50, down=20, cold=6, slots=64, foot="5x5x3"),
}

RECIPES = {
    "medium": (["SFS", "MGM", "SCS"], {
        "S": "create:sturdy_sheet", "F": "create_bulwark:field_coil", "M": "create:precision_mechanism",
        "G": "create_bulwark:small_shield_generator", "C": "create:brass_casing"}),
    "big": (["RIR", "MGM", "CBC"], {
        "R": "create_bulwark:resonant_brass_ingot", "I": "create_bulwark:integrity_matrix",
        "M": "create:precision_mechanism", "G": "create_bulwark:medium_shield_generator", "C": "create:brass_casing",
        "B": "create:brass_block"}),
    "large": (["NIN", "DGD", "CBC"], {
        "N": "minecraft:netherite_ingot", "I": "create_bulwark:integrity_matrix", "D": "minecraft:diamond_block",
        "G": "create_bulwark:big_shield_generator", "C": "create:brass_casing", "B": "create:brass_block"}),
    "gigantic": (["NSN", "IGI", "NBN"], {
        "N": "minecraft:netherite_ingot", "S": "minecraft:nether_star", "I": "create_bulwark:integrity_matrix",
        "G": "create_bulwark:large_shield_generator", "B": "create:brass_block"}),
    "hull": (["SRS", "EGE", "SCS"], {
        "S": "create:sturdy_sheet", "R": "create_bulwark:resonant_brass_ingot", "E": "create:electron_tube",
        "G": "shield_generators:shield_generator", "C": "create:brass_casing"}),
}

NAMES_EN = {"hull": "Hull", "small": "Small", "medium": "Medium", "big": "Big", "large": "Large", "gigantic": "Gigantic"}
NAMES_ES = {"hull": "De casco", "small": "Pequeño", "medium": "Mediano", "big": "Grande", "large": "Enorme",
            "gigantic": "Gigantesco"}
BLOCK_ES = {"hull": "Generador de escudo de casco", "small": "Generador de escudo pequeño",
            "medium": "Generador de escudo mediano", "big": "Generador de escudo grande",
            "large": "Generador de escudo enorme", "gigantic": "Generador de escudo gigantesco"}


def n(v):
    return f"{v:,}"


def n_es(v):
    return f"{v:,}".replace(",", ".")


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def blockstate(cid):
    variants = {}
    for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for lit in ("false", "true"):
            v = {"model": f"create_bulwark:block/{cid}_shield_generator"}
            if y:
                v["y"] = y
            variants[f"facing={facing},lit={lit}"] = v
    return {"variants": variants}


def part_blockstate():
    variants = {}
    for d in ("down", "up", "north", "south", "west", "east"):
        variants[f"facing={d},wing=0"] = {"model": "create_bulwark:block/shield_generator_part"}
        for w, y in ((1, 0), (2, 90), (3, 180), (4, 270)):
            v = {"model": "create_bulwark:block/gigantic_shield_generator_wing"}
            if y:
                v["y"] = y
            variants[f"facing={d},wing={w}"] = v
    return {"variants": variants}


def loot(cid):
    return {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": f"create_bulwark:{cid}_shield_generator"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]}


def recipe(cid):
    pattern, key = RECIPES[cid]
    return {"type": "minecraft:crafting_shaped", "category": "redstone", "pattern": pattern,
            "key": {k: {"item": v} for k, v in key.items()},
            "result": {"count": 1, "id": f"create_bulwark:{cid}_shield_generator"}}


def lang_en(cid, c):
    k = f"block.create_bulwark.{cid}_shield_generator"
    out = {f"create_bulwark.generator_class.{cid}": NAMES_EN[cid]}
    if cid == "small":
        return out
    out[k] = f"{NAMES_EN[cid]} Shield Generator"
    if cid == "hull":
        out[k + ".tooltip.summary"] = (f"The _ship_ branch: a Shield Generator built for vehicles. Runs a full Bulwark field "
                                       f"on its own: _{n(c['integ'])} integrity_, strength up to _x{c['s']}_.")
        out[k + ".tooltip.condition1"] = "On a ship"
        out[k + ".tooltip.behaviour1"] = (f"Hull Skin follows the ship. Dome and Bubble can use a _{c['rmin']} to {c['rmax']} block_ base margin. "
                                          f"Above x1 it needs _hull hardware_: each _Integrity Matrix_ on its bus carries "
                                          f"_400 m²_ of shield one step (x1 to x2) and takes no module slot. Goggles show "
                                          f"the vehicle's size and what is needed.")
    else:
        foot = f" Machine of _{c['foot']}_ blocks." if c["foot"] else ""
        out[k + ".tooltip.summary"] = (f"A Shield Generator upgrade for _bigger fields_: _{n(c['integ'])} integrity_, "
                                       f"strength up to _x{c['s']}_, no modules needed.{foot}")
        out[k + ".tooltip.condition1"] = "Size and cost"
        out[k + ".tooltip.behaviour1"] = (f"Radius _{c['rmin']} to {c['rmax']} blocks_ (default {c['rdef']}), set at the "
                                          f"_Field Architect's Table_. Up to the normal generator's 50 blocks it costs "
                                          f"_{c['cost']}%_ of its fuel at x1; bigger shells cost far more and need _FE_.")
    out[k + ".tooltip.condition2"] = "After a collapse"
    out[k + ".tooltip.behaviour2"] = (f"The normal shield keeps holding while the field restarts (_{c['down']} s_ down, "
                                      f"_{c['cold']} s_ cold start). Takes up to _{c['slots']}_ modules.")
    return out


def lang_es(cid, c):
    k = f"block.create_bulwark.{cid}_shield_generator"
    out = {f"create_bulwark.generator_class.{cid}": NAMES_ES[cid]}
    if cid == "small":
        return out
    out[k] = BLOCK_ES[cid]
    if cid == "hull":
        out[k + ".tooltip.summary"] = (f"La rama de _barcos_: un generador de escudo hecho para vehículos. Mantiene un campo "
                                       f"Bulwark completo por sí solo: _{n_es(c['integ'])} de integridad_, fuerza hasta "
                                       f"_x{c['s']}_.")
        out[k + ".tooltip.condition1"] = "En un barco"
        out[k + ".tooltip.behaviour1"] = (f"La Piel de casco sigue la nave. Cúpula y Burbuja admiten un margen base de _{c['rmin']} a {c['rmax']} bloques_. "
                                          f"Por encima de x1 necesita _equipo de casco_: cada _matriz de integridad_ de su bus "
                                          f"lleva _400 m²_ de escudo un paso (de x1 a x2) y no ocupa ranura de módulo. Las "
                                          f"gafas muestran el tamaño del vehículo y lo que hace falta.")
    else:
        foot = f" Máquina de _{c['foot']}_ bloques." if c["foot"] else ""
        out[k + ".tooltip.summary"] = (f"Una mejora del generador de escudo para _campos más grandes_: "
                                       f"_{n_es(c['integ'])} de integridad_, fuerza hasta _x{c['s']}_, sin módulos.{foot}")
        out[k + ".tooltip.condition1"] = "Tamaño y coste"
        out[k + ".tooltip.behaviour1"] = (f"Radio de _{c['rmin']} a {c['rmax']} bloques_ ({c['rdef']} por defecto), se "
                                          f"ajusta en la _Mesa del arquitecto de campo_. Hasta los 50 bloques del generador "
                                          f"normal gasta el _{c['cost']} %_ de su combustible a x1; los escudos mayores "
                                          f"cuestan mucho más y necesitan _FE_.")
    out[k + ".tooltip.condition2"] = "Tras un colapso"
    out[k + ".tooltip.behaviour2"] = (f"El escudo normal sigue aguantando mientras el campo se reinicia (_{c['down']} s_ "
                                      f"caído, _{c['cold']} s_ de arranque en frío). Admite hasta _{c['slots']}_ módulos.")
    return out


PART_EN = {"block.create_bulwark.shield_generator_part": "Shield Generator Structure",
           "create_bulwark.goggles.class_strength": "Strength x%1$s, up to x%2$s",
           "create_bulwark.goggles.hull_hardware": "Hull hardware: %1$s Integrity Matrices (x%2$s needs %3$s, x%4$s needs %5$s)",
           "create_bulwark.goggles.vehicle": "Vehicle: %1$s blocks, %2$s x %3$s x %4$s, shield %5$s m²"}
PART_ES = {"block.create_bulwark.shield_generator_part": "Estructura de generador de escudo",
           "create_bulwark.goggles.class_strength": "Fuerza x%1$s, hasta x%2$s",
           "create_bulwark.goggles.hull_hardware": "Equipo de casco: %1$s matrices de integridad (x%2$s necesita %3$s, x%4$s necesita %5$s)",
           "create_bulwark.goggles.vehicle": "Vehículo: %1$s bloques, %2$s x %3$s x %4$s, escudo de %5$s m²"}


def update_lang(path, entries):
    with open(path, encoding="utf-8") as f:
        d = json.load(f)
    d.update(entries)
    write_json(path, d)



REGEN = {"hull": 4, "small": 4, "medium": 3, "big": 2.5, "large": 2, "gigantic": 1.5}
MAX_FE = {"hull": 50_000_000, "medium": 1_500_000, "big": 10_000_000, "large": 120_000_000,
          "gigantic": 1_000_000_000}
MAX_BUILD_FE = {"medium": 1_044_138, "big": 7_394_289, "large": 85_407_773, "gigantic": 754_283_738}
BARE_MAX_R_FE = {"medium": 46_695, "big": 130_714, "large": 587_026, "gigantic": 1_686_630}
SORT = {"medium": 3, "big": 4, "large": 5, "gigantic": 6, "hull": 7}
INGREDIENT_EN = {
    "create:sturdy_sheet": "Sturdy Sheets", "create_bulwark:field_coil": "Field Coils",
    "create:precision_mechanism": "Precision Mechanisms", "create:brass_casing": "Brass Casing",
    "create_bulwark:resonant_brass_ingot": "Resonant Brass", "create_bulwark:integrity_matrix": "Integrity Matrices",
    "create:brass_block": "Blocks of Brass", "minecraft:netherite_ingot": "Netherite Ingots",
    "minecraft:diamond_block": "Blocks of Diamond", "minecraft:nether_star": "a Nether Star",
    "create:electron_tube": "Electron Tubes", "shield_generators:shield_generator": "a normal Shield Generator",
    "create_bulwark:small_shield_generator": "the Small Shield Generator",
    "create_bulwark:medium_shield_generator": "the Medium Shield Generator",
    "create_bulwark:big_shield_generator": "the Big Shield Generator",
    "create_bulwark:large_shield_generator": "the Large Shield Generator",
}
INGREDIENT_ES = {
    "create:sturdy_sheet": "Láminas resistentes", "create_bulwark:field_coil": "Bobinas de campo",
    "create:precision_mechanism": "Mecanismos de precisión", "create:brass_casing": "Revestimiento de latón",
    "create_bulwark:resonant_brass_ingot": "Latón resonante", "create_bulwark:integrity_matrix": "Matrices de integridad",
    "create:brass_block": "Bloques de latón", "minecraft:netherite_ingot": "Lingotes de netherita",
    "minecraft:diamond_block": "Bloques de diamante", "minecraft:nether_star": "una Estrella del Nether",
    "create:electron_tube": "Tubos de electrones", "shield_generators:shield_generator": "un Generador de escudo normal",
    "create_bulwark:small_shield_generator": "el Generador de escudo pequeño",
    "create_bulwark:medium_shield_generator": "el Generador de escudo mediano",
    "create_bulwark:big_shield_generator": "el Generador de escudo grande",
    "create_bulwark:large_shield_generator": "el Generador de escudo enorme",
}
ROWS_EN = ("top", "middle", "bottom")
ROWS_ES = ("arriba", "en medio", "abajo")


def recipe_text(cid, names, rows, row_word):
    pattern, key = RECIPES[cid]
    parts = []
    for row, label in zip(pattern, rows):
        seen = []
        for ch in row:
            item = names[key[ch]]
            if item not in seen:
                seen.append(item)
        parts.append(f"{label}: " + " + ".join(f"$(item){i}$()" for i in seen))
    return f"{row_word} " + "; ".join(parts) + "."


def footprint_en(cid):
    return {"medium": "a $(thing)1 x 1 x 2$() machine: it needs the block above free",
            "big": "a $(thing)3 x 3 x 2$() machine: it needs the 3 x 3 area around it and the layer above free",
            "large": "a $(thing)3 x 3 x 3$() machine: the block you aim at becomes the bottom layer, the generator sits one up",
            "gigantic": "a $(thing)5 x 5 x 3$() machine with four fins: the block you aim at becomes the bottom layer, the generator sits one up"}[cid]


def footprint_es(cid):
    return {"medium": "una máquina de $(thing)1 x 1 x 2$(): necesita libre el bloque de encima",
            "big": "una máquina de $(thing)3 x 3 x 2$(): necesita libre el área de 3 x 3 a su alrededor y la capa de encima",
            "large": "una máquina de $(thing)3 x 3 x 3$(): el bloque al que apuntas pasa a ser la capa de abajo y el generador queda uno más arriba",
            "gigantic": "una máquina de $(thing)5 x 5 x 3$() con cuatro aletas: el bloque al que apuntas pasa a ser la capa de abajo y el generador queda uno más arriba"}[cid]


def manual_en(cid, c):
    item = f"create_bulwark:{cid}_shield_generator"
    name = f"{NAMES_EN[cid]} Shield Generator"
    craft = recipe_text(cid, INGREDIENT_EN, ROWS_EN, "Craft:")
    if cid == "hull":
        pages = [
            {"type": "patchouli:spotlight", "item": item, "text":
                f"The $(thing)ship$() branch, crafted from Create parts. Hull Skin follows exterior blocks. Dome and Bubble "
                f"have a base margin of $(thing){c['rmin']} to {c['rmax']} blocks$(). $(thing){n(c['integ'])} integrity$(), "
                f"$(thing){REGEN[cid]} %/s$() regeneration, up to $(thing){c['slots']} modules$(). "
                f"{c['cost']} % of the normal generator's burn for the same surface."},
            {"type": "patchouli:text", "text":
                f"$(thing)Strength$() goes up to $(thing)x{c['s']}$(), but only with $(thing)hull hardware$(): each healthy "
                f"$(item)Integrity Matrix$() on its Field Bus carries 400 m² of shield one step above x1, and on the Hull "
                f"they take no module slot. Bigger ships need more of them: goggles show the vehicle's size, its shield "
                f"surface and how many matrices the set strength needs."},
            {"type": "patchouli:text", "text":
                f"{craft} Power it like the normal one (redstone signal plus fuel or FE, up to {n(MAX_FE[cid])} FE per "
                f"tick). After a collapse the normal shield keeps holding while the field restarts "
                f"({c['down']} s down, {c['cold']} s cold start)."},
        ]
    else:
        pages = [
            {"type": "patchouli:spotlight", "item": item, "text":
                f"$(thing){n(c['integ'])} integrity$() and $(thing){REGEN[cid]} %/s$() regeneration, strength up to "
                f"$(thing)x{c['s']}$(), radius $(thing){c['rmin']} to {c['rmax']} blocks$() ({c['rdef']} by default), "
                f"up to $(thing){c['slots']} modules$(). {c['cost']} % of the normal generator's burn for the same "
                f"shield."},
            {"type": "patchouli:text", "text":
                f"It is {footprint_en(cid)}. Every block of it is the generator: redstone on any outer face switches it "
                f"on, and FE cables, funnels, goggles, Display Links and computers work on any of them. Breaking any "
                f"block drops the generator; the modules on its bus stay where they are."},
            {"type": "patchouli:text", "text":
                f"$(thing)Power$(): a bare generator at x1 on its largest radius burns about "
                f"$(thing){n(BARE_MAX_R_FE[cid])} FE/t$(); at full strength with every slot on matrices about "
                f"$(thing){n(MAX_BUILD_FE[cid])} FE/t$(). It takes up to {n(MAX_FE[cid])} FE per tick. After a "
                f"collapse: {c['down']} s down, {c['cold']} s cold start, the normal shield holding meanwhile."},
            {"type": "patchouli:text", "text": craft},
        ]
    return {"name": name, "icon": item, "category": "create_bulwark:basics", "sortnum": SORT[cid], "pages": pages}


def manual_es(cid, c):
    item = f"create_bulwark:{cid}_shield_generator"
    name = BLOCK_ES[cid][0].upper() + BLOCK_ES[cid][1:]
    craft = recipe_text(cid, INGREDIENT_ES, ROWS_ES, "Receta:")
    if cid == "hull":
        pages = [
            {"type": "patchouli:spotlight", "item": item, "text":
                f"La rama de $(thing)naves$(), hecha con piezas de Create. La Piel de casco sigue el exterior. Cúpula y Burbuja "
                f"admiten un margen de $(thing){c['rmin']} a {c['rmax']} bloques$(). $(thing){n_es(c['integ'])} de integridad$(), "
                f"$(thing){REGEN[cid]} %/s$() de regeneración, hasta $(thing){c['slots']} módulos$(). Gasta el "
                f"{c['cost']} % que el generador normal para la misma superficie."},
            {"type": "patchouli:text", "text":
                f"La $(thing)fuerza$() llega a $(thing)x{c['s']}$(), pero solo con $(thing)equipo de casco$(): cada "
                f"$(item)Matriz de integridad$() sana en su bus de campo sostiene 400 m² de escudo un paso por encima de "
                f"x1, y en el de casco no ocupa ranura de módulo. Los barcos más grandes necesitan más: las gafas muestran "
                f"el tamaño del vehículo, la superficie del escudo y cuántas matrices pide la fuerza elegida."},
            {"type": "patchouli:text", "text":
                f"{craft} Se alimenta como el normal (señal de redstone y combustible o FE, hasta "
                f"{n_es(MAX_FE[cid])} FE por tick). Tras un colapso el escudo normal aguanta mientras el campo vuelve "
                f"({c['down']} s caído, {c['cold']} s de arranque en frío)."},
        ]
    else:
        reg = str(REGEN[cid]).replace(".", ",")
        pages = [
            {"type": "patchouli:spotlight", "item": item, "text":
                f"$(thing){n_es(c['integ'])} de integridad$() y $(thing){reg} %/s$() de regeneración, fuerza hasta "
                f"$(thing)x{c['s']}$(), radio de $(thing){c['rmin']} a {c['rmax']} bloques$() ({c['rdef']} por "
                f"defecto), hasta $(thing){c['slots']} módulos$(). Gasta el {c['cost']} % que el generador normal para "
                f"el mismo escudo."},
            {"type": "patchouli:text", "text":
                f"Es {footprint_es(cid)}. Cada bloque es el generador: la redstone en cualquier cara exterior lo "
                f"enciende, y cables de FE, embudos, gafas, enlaces de pantalla y ordenadores funcionan en cualquiera. "
                f"Romper cualquier bloque suelta el generador; los módulos de su bus se quedan donde están."},
            {"type": "patchouli:text", "text":
                f"$(thing)Energía$(): sin módulos a x1 y radio máximo gasta unos $(thing){n_es(BARE_MAX_R_FE[cid])} "
                f"FE/t$(); a fuerza máxima con todas las ranuras en matrices, unos "
                f"$(thing){n_es(MAX_BUILD_FE[cid])} FE/t$(). Acepta hasta {n_es(MAX_FE[cid])} FE por tick. Tras un "
                f"colapso: {c['down']} s caído, {c['cold']} s de arranque en frío, con el escudo normal aguantando."},
            {"type": "patchouli:text", "text": craft},
        ]
    return {"name": name, "icon": item, "category": "create_bulwark:basics", "sortnum": SORT[cid], "pages": pages}


def write_manual():
    book = os.path.join(ASSETS, "patchouli_books", "field_manual")
    for cid, c in CLASSES.items():
        if cid == "small":
            continue
        write_json(os.path.join(book, "en_us", "entries", f"{cid}_shield_generator.json"), manual_en(cid, c))
        write_json(os.path.join(book, "es_es", "entries", f"{cid}_shield_generator.json"), manual_es(cid, c))


def main():
    en, es = dict(PART_EN), dict(PART_ES)
    for cid, c in CLASSES.items():
        en.update(lang_en(cid, c))
        es.update(lang_es(cid, c))
        if cid == "small":
            continue
        write_json(os.path.join(ASSETS, "blockstates", f"{cid}_shield_generator.json"), blockstate(cid))
        write_json(os.path.join(DATA, "loot_table", "blocks", f"{cid}_shield_generator.json"), loot(cid))
        write_json(os.path.join(DATA, "recipe", f"{cid}_shield_generator.json"), recipe(cid))
    write_json(os.path.join(ASSETS, "blockstates", "shield_generator_part.json"), part_blockstate())
    update_lang(os.path.join(ASSETS, "lang", "en_us.json"), en)
    update_lang(os.path.join(ASSETS, "lang", "es_es.json"), es)
    src = os.path.join(os.path.dirname(os.path.abspath(__file__)), "lang", "generator_classes.json")
    with open(src, encoding="utf-8") as f:
        kept = json.load(f)
    kept.setdefault("en_us", {}).update(en)
    kept.setdefault("es_es", {}).update(es)
    write_json(src, kept)

    tag = os.path.join(ROOT, "data", "minecraft", "tags", "block", "mineable", "pickaxe.json")
    with open(tag, encoding="utf-8") as f:
        t = json.load(f)
    want = [f"create_bulwark:{cid}_shield_generator" for cid in CLASSES] + ["create_bulwark:shield_generator_part"]
    for w in want:
        if w not in t["values"]:
            t["values"].append(w)
    write_json(tag, t)
    write_manual()
    print("generator classes: data, text and manual pages written")


if __name__ == "__main__":
    sys.exit(main())
