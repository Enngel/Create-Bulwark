_variants = {}
for _mode in ("pulse", "alarm", "directional"):
    for _p in range(16):
        _variants["mode=%s,power=%d" % (_mode, _p)] = {
            "model": "%s:block/field_impact_sensor%s" % (NS, "_on" if _p > 0 else "")}
put(A("blockstates/field_impact_sensor.json"), {"variants": _variants})
put(A("models/item/field_impact_sensor.json"), {"parent": "%s:block/field_impact_sensor" % NS})
put(D("loot_table/blocks/field_impact_sensor.json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
    {"type": "minecraft:item", "name": "%s:field_impact_sensor" % NS}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
shaped("field_impact_sensor", [" T ", "RCR", " O "], {"T": "create:electron_tube", "R": "minecraft:redstone",
                                                     "C": "create:brass_casing", "O": "minecraft:observer"}, "field_impact_sensor")
