"""0.7.1 (owner, 2026-11-21: "at least some mechanic related to all the other Create mods in the pack").

Add-ons with no physical contact with a shield (decoration, food, storage...) get a shield look of their own: a blank
Style Card crafted with one of the add-on's signature items gives a style that fits it. Each recipe loads only when that
add-on is installed (NeoForge mod_loaded condition), so the mod still works without them.

ROWS is also read by tools/assets_extra/addon_styles.py (the recipes) and by tests; `--check <mods dir>` verifies every
item against the installed jars (run it with python -I: the jars are third-party files).
"""
import os
import re
import sys
import zipfile

ROWS = [
    ("createdeco", "brass_bars", "riveted_bulkhead", "brass bars"),
    ("dndecor", "brass_sheet_metal", "riveted_bulkhead", "riveted sheet metal"),
    ("createcasing", "andesite_sheet", "riveted_bulkhead", "casing sheets"),
    ("copycats", "copycat_block", "deflector_screen", "a copycat looks like anything"),
    ("create_connected", "copycat_beam", "deflector_screen", "beams and frames"),
    ("createframed", "andesite_alloy_window", "glass_bubble", "framed glass"),
    ("createprism", "andesite_clear_glass_casing", "deflector_screen", "clear glass casing"),
    ("rechiseledcreate", "birch_window_bars", "kinetic_barrier", "window bars"),
    ("interiors", "black_cushion", "glass_bubble", "a soft cushion"),
    ("create_confectionery", "bar_of_black_chocolate", "riveted_bulkhead", "dark layered chocolate"),
    ("create_chocolate_fountain", "chocolate_fountain", "glass_bubble", "a flowing curtain"),
    ("createcafe", "banana_iced_coffee", "deflector_screen", "a dark swirl"),
    ("create_winery", "red_grape_crate", "glass_bubble", "deep red"),
    ("createfood", "apple_cheesecake", "glass_bubble", "rings of a plate"),
    ("createmechanicalconfection", "cog_cake_slice", "kinetic_barrier", "a cog cake"),
    ("creategarnished", "candy_cane", "kinetic_barrier", "stripes"),
    ("create_factory", "chocolate_waffle", "deflector_screen", "a waffle grid"),
    ("create_wrapped", "barley_sugar", "glass_bubble", "hard candy"),
    ("create_integrated_farming", "chicken_roost", "glass_bubble", "a coop"),
    ("create_deep_dark", "echo_ingot", "glass_bubble", "echoes"),
    ("create_fantasizing", "diamond_casing", "deflector_screen", "diamond casing"),
    ("createqol", "shadow_radiance_casing", "deflector_screen", "shadow radiance"),
    ("create_dragons_plus", "blaze_upgrade_smithing_template", "kinetic_barrier", "blaze"),
    ("create_compressed", "rose_quartz_crystal_block", "glass_bubble", "rose quartz"),
    ("create_things_and_misc", "rose_quartz_sheet", "glass_bubble", "rose quartz sheet"),
    ("create_vibrant_vaults", "blue_item_vault", "deflector_screen", "a vault"),
    ("createaddition", "electrum_sheet", "kinetic_barrier", "electrum"),
    ("create_new_age", "overcharged_iron_sheet", "kinetic_barrier", "overcharged iron"),
    ("create_aquatic_ambitions", "prismarine_alloy", "glass_bubble", "the sea"),
    ("create_blaze_burner_fuels", "blaze_core", "glass_bubble", "a blaze core"),
    ("create_submarine", "steel_cable", "deflector_screen", "a hull"),
    ("create_enchantment_industry", "enchanting_template", "glass_bubble", "enchanting glyphs"),
    ("createoreexcavation", "drill", "kinetic_barrier", "a drill"),
    ("create_optical", "encased_mirror", "deflector_screen", "a mirror"),
    ("create_mob_spawners", "soul_catcher", "deflector_screen", "souls"),
    ("create_pattern_schematics", "empty_pattern_schematic", "deflector_screen", "patterns"),
    ("stockmarket", "market_terminal", "kinetic_barrier", "a ticker screen"),
    ("createcobblestone", "mechanical_generator", "riveted_bulkhead", "a stone generator"),
    ("create_power_loader", "brass_chunk_loader", "kinetic_barrier", "always on"),
    ("createrailwaysnavigator", "navigator", "glass_bubble", "a route map"),
    ("create_train_parts", "glass_sliding_window", "glass_bubble", "train windows"),
    ("createdieselgenerators", "oil_barrel", "riveted_bulkhead", "oil"),
    ("createornithopterglider", "rope", "riveted_bulkhead", "rigging"),
    ("create_mobile_packages", "robo_bee", "deflector_screen", "a hive"),
    ("create_tweaked_controllers", "tweaked_linked_controller", "kinetic_barrier", "a controller screen"),
    ("aeronautics_utility_objects", "brass_universal_joint", "riveted_bulkhead", "brass joints"),
    ("create_aeronautics_throwable_rope_connector", "throwable_rope_connector", "kinetic_barrier", "ropes"),
    ("create_aeronautics_toolgun", "creative_magnetic_gun", "kinetic_barrier", "a magnet"),
    ("creategoggles", "goggle_armor_trim_smithing_template", "glass_bubble", "goggle lenses"),
    ("create_sa", "brass_jetpack_chestplate", "kinetic_barrier", "a jetpack"),
    ("createtransmission", "transmission_chain", "riveted_bulkhead", "a chain"),
    ("create_central_kitchen", "farmersdelight:cooking_pot", "riveted_bulkhead", "a kitchen pot"),
]

STYLES = {"deflector_screen", "glass_bubble", "kinetic_barrier", "riveted_bulkhead"}


def item_id(modid, item):
    return item if ":" in item else "%s:%s" % (modid, item)


def recipe(modid, item, style):
    return {
        "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": modid}],
        "type": "minecraft:crafting_shapeless",
        "category": "misc",
        "ingredients": [{"item": "create_bulwark:style_card"}, {"item": item_id(modid, item)}],
        "result": {"id": "create_bulwark:style_card", "count": 1, "components": {"create_bulwark:style": "create_bulwark:" + style}},
    }


def check(mods):
    found = {}
    for jar in os.listdir(mods):
        if not jar.endswith(".jar"):
            continue
        try:
            with zipfile.ZipFile(os.path.join(mods, jar)) as z:
                for n in z.namelist():
                    m = re.match(r"assets/([^/]+)/models/item/([a-z0-9_]+)\.json$", n)
                    if m:
                        found.setdefault(m.group(1), set()).add(m.group(2))
        except Exception:
            pass
    bad = 0
    for modid, item, style, _ in ROWS:
        ns, name = item_id(modid, item).split(":", 1)
        ok = name in found.get(ns, ())
        if not ok or style not in STYLES:
            bad += 1
            print("MISSING" if not ok else "BAD STYLE", modid, item, style)
    print("%d rows, %d problems" % (len(ROWS), bad))
    return bad


if __name__ == "__main__":
    if len(sys.argv) > 2 and sys.argv[1] == "--check":
        sys.exit(1 if check(sys.argv[2]) else 0)
    print(__doc__)
