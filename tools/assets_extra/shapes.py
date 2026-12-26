import os as _os
import sys as _sys

_sys.path.insert(0, _os.path.dirname(_os.path.dirname(_os.path.abspath(__file__))))
import shapes_roster as _roster

for _t in _roster.TYPES:
    put(D("bulwark/shield_type/%s.json" % _t["id"]), _roster.data(_t))

for _pid, _item in _roster.PERK_CARD_ITEM.items():
    put(D("recipe/perk_card_%s.json" % _pid), {"type": "minecraft:crafting_shapeless",
        "ingredients": [{"item": "minecraft:paper"}, {"item": _item}, {"tag": "c:plates/iron"}],
        "result": {"id": "%s:perk_card" % NS, "count": 1, "components": {"%s:shield_perk" % NS: "%s:%s" % (NS, _pid)}}})

put(A("models/block/shape_lens.json"), {
    "parent": "minecraft:block/cube",
    "textures": {"particle": tex("shape_lens"), "north": tex("shape_lens_front"), "south": tex("shape_lens"),
                 "east": tex("shape_lens"), "west": tex("shape_lens"), "up": tex("shape_lens_top"), "down": tex("shape_lens_top")}})
_rot = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
put(A("blockstates/shape_lens.json"), {"variants": {
    "facing=%s" % _f: dict({"model": "%s:block/shape_lens" % NS}, **_r) for _f, _r in _rot.items()}})
put(A("models/item/shape_lens.json"), {"parent": "%s:block/shape_lens" % NS})
put(A("models/item/shape_card.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "%s:item/shape_card" % NS}})
put(D("loot_table/blocks/shape_lens.json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
    {"type": "minecraft:item", "name": "%s:shape_lens" % NS}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
put("data/minecraft/tags/block/mineable/pickaxe.json",
    {"replace": False, "values": ["%s:%s" % (NS, b) for b in BLOCKS] + ["%s:shape_lens" % NS, "%s:field_impact_sensor" % NS,
                                                                    "%s:sector_distributor" % NS]})

shaped("shape_lens", [" G ", "ECE", " S "], {"G": "minecraft:spyglass", "E": "create:electron_tube",
                                             "C": "create:brass_casing", "S": "%s:field_coil" % NS}, "shape_lens")
put(D("recipe/shape_card_blank.json"), {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": [" P ", "PSP", " P "],
                                        "key": {"P": {"item": "minecraft:paper"}, "S": {"tag": "c:plates/iron"}},
                                        "result": {"id": "%s:shape_card" % NS, "count": 4}})
_INK = {"dome": "minecraft:bowl", "bubble": "minecraft:glass", "hull_skin": "minecraft:leather",
        "bastion_wall": "minecraft:stone_bricks", "lance": "minecraft:arrow", "capsule": "minecraft:glass_bottle",
        "aegis_umbrella": "minecraft:shield", "ring_barrier": "minecraft:iron_bars", "layered_shell": "minecraft:nautilus_shell",
        "mirror_shell": "minecraft:amethyst_shard", "lattice_cage": "minecraft:chain", "mesh_net": "minecraft:cobweb",
        "point_bulwark": "minecraft:ender_eye"}
for _t in _roster.TYPES:
    put(D("recipe/shape_card_%s.json" % _t["id"]), {"type": "minecraft:crafting_shapeless", "category": "misc",
        "ingredients": [{"item": "%s:shape_card" % NS}, {"item": _INK[_t["id"]]}],
        "result": {"id": "%s:shape_card" % NS, "count": 1, "components": {"%s:shield_type" % NS: "%s:%s" % (NS, _t["id"])}}})
