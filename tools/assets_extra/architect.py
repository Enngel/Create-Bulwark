def _face(uv, t):
    return {"uv": uv, "texture": t}


_side = "#side"
_top = "#top"
_elements = [
    {"name": "board", "from": [0, 12, 0], "to": [16, 16, 16], "faces": {
        "up": _face([0, 0, 16, 16], _top), "down": _face([0, 0, 16, 16], _side),
        "north": _face([0, 0, 16, 4], _side), "south": _face([0, 0, 16, 4], _side),
        "east": _face([0, 0, 16, 4], _side), "west": _face([0, 0, 16, 4], _side)}},
    {"name": "column", "from": [5, 2, 5], "to": [11, 12, 11], "faces": {
        d: _face([5, 4, 11, 14], _side) for d in ("north", "south", "east", "west")}},
    {"name": "foot", "from": [1, 0, 1], "to": [15, 2, 15], "faces": {
        "up": _face([1, 1, 15, 15], _side), "down": _face([1, 1, 15, 15], _side),
        "north": _face([1, 14, 15, 16], _side), "south": _face([1, 14, 15, 16], _side),
        "east": _face([1, 14, 15, 16], _side), "west": _face([1, 14, 15, 16], _side)}},
]
put(A("models/block/field_architect_table.json"), {"parent": "minecraft:block/block",
    "textures": {"particle": tex("field_architect_table_side"), "side": tex("field_architect_table_side"),
                 "top": tex("field_architect_table_top")}, "elements": _elements})
put(A("blockstates/field_architect_table.json"), {"variants": {
    "facing=%s" % _f: dict({"model": "%s:block/field_architect_table" % NS}, **({"y": _y} if _y else {}))
    for _f, _y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
put(A("models/item/field_architect_table.json"), {"parent": "%s:block/field_architect_table" % NS})
put(D("loot_table/blocks/field_architect_table.json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
    {"type": "minecraft:item", "name": "%s:field_architect_table" % NS}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
put("data/minecraft/tags/block/mineable/axe.json", {"replace": False, "values": ["%s:field_architect_table" % NS]})
shaped("field_architect_table", ["MPM", "ECE", " W "], {"M": "minecraft:map", "P": "minecraft:paper", "E": "create:electron_tube",
                                                         "C": "create:brass_casing", "W": "#minecraft:planks"}, "field_architect_table")
