import copy as _copy
import json as _json

_si_path = os.path.join(ROOT, "assets", NS, "models", "block", "signal_interface.json")
with open(_si_path, encoding="utf-8") as _fh:
    _si = _json.load(_fh)
_TEX_MAP = {"#22": "#side", "#23": "#top"}
_elements = []
for _e in _si["elements"]:
    _e = _copy.deepcopy(_e)
    _e["name"] = _e["name"].replace("signal_interface", "field_link")
    for _dir, _face in _e["faces"].items():
        _face["texture"] = _TEX_MAP.get(_face["texture"], _face["texture"])
        if _e["name"] == "field_link__case" and _dir == "north":
            _face["texture"] = "#front"
    _elements.append(_e)
put(A("models/block/field_link.json"), {
    "credit": "Create: Bulwark (Enngel_0) - Signal Interface casing from art/blockbench, retextured by tools/assets_extra/v2io.py",
    "parent": "minecraft:block/block",
    "textures": {"front": tex("field_link_front"), "side": tex("field_link"), "top": tex("field_link_top"),
                 "particle": tex("field_link")},
    "elements": _elements,
})
_parts = []
for _facing, _y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    _apply = {"model": "%s:block/field_link" % NS}
    if _y:
        _apply["y"] = _y
    _parts.append({"when": {"facing": _facing}, "apply": _apply})
_parts.append({"when": {"lit": "false"}, "apply": {"model": "%s:block/status_lamp_off" % NS}})
_parts.append({"when": {"lit": "true"}, "apply": {"model": "%s:block/status_lamp_active" % NS}})
put(A("blockstates/field_link.json"), {"multipart": _parts})
put(A("models/item/field_link.json"), {"parent": "%s:block/field_link" % NS})
put(D("loot_table/blocks/field_link.json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
    {"type": "minecraft:item", "name": "%s:field_link" % NS}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
shaped("field_link", [" L ", "PCP", " R "], {"L": "create:redstone_link", "P": "#c:plates/brass",
                                            "C": "create:brass_casing", "R": "minecraft:redstone"}, "field_link")
