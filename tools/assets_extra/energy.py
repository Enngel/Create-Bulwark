import copy as _copy
import json as _json

_interface_path = os.path.join(ROOT, "assets", NS, "models", "block", "signal_interface.json")
with open(_interface_path, encoding="utf-8") as _fh:
    _interface = _json.load(_fh)

_texture_map = {"#22": "#side", "#23": "#top"}
_elements = []
for _element in _interface["elements"]:
    _element = _copy.deepcopy(_element)
    _element["name"] = _element["name"].replace("signal_interface", "field_energy_port")
    for _direction, _face in _element["faces"].items():
        _face["texture"] = _texture_map.get(_face["texture"], _face["texture"])
        if _element["name"] == "field_energy_port__case" and _direction == "north":
            _face["texture"] = "#front"
    _elements.append(_element)

put(A("models/block/field_energy_port.json"), {
    "credit": "Create: Bulwark (Enngel_0) - Field Energy Port housing from the Blockbench Signal Interface model",
    "parent": "minecraft:block/block",
    "textures": {
        "front": tex("field_energy_port_front"),
        "side": tex("field_energy_port"),
        "top": tex("field_energy_port_top"),
        "particle": tex("field_energy_port"),
    },
    "elements": _elements,
})
put(A("blockstates/field_energy_port.json"), {
    "variants": {"": {"model": "%s:block/field_energy_port" % NS}},
})
put(A("models/item/field_energy_port.json"), {
    "parent": "%s:block/field_energy_port" % NS,
})
put(D("loot_table/blocks/field_energy_port.json"), {
    "type": "minecraft:block",
    "pools": [{
        "rolls": 1,
        "entries": [{"type": "minecraft:item", "name": "%s:field_energy_port" % NS}],
        "conditions": [{"condition": "minecraft:survives_explosion"}],
    }],
})
shaped(
    "field_energy_port",
    ["BCB", "RER", "BCB"],
    {"B": "#c:plates/brass", "C": "create:brass_casing", "R": "minecraft:redstone", "E": "create:electron_tube"},
    "field_energy_port",
)
