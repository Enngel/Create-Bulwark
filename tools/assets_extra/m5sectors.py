_LAMPS = ("off", "standby", "active", "strained", "critical", "lockout")
put(A("models/block/sector_distributor.json"), {
    "parent": "%s:block/signal_interface" % NS,
    "textures": {"22": "%s:block/sector_distributor" % NS, "23": "%s:block/sector_distributor_top" % NS,
                 "particle": "%s:block/sector_distributor" % NS}})
put(A("blockstates/sector_distributor.json"), {"multipart": [{"apply": {"model": "%s:block/sector_distributor" % NS}}] + [
    {"when": {"status": _s}, "apply": {"model": "%s:block/status_lamp_%s" % (NS, _s)}} for _s in _LAMPS]})
put(A("models/item/sector_distributor.json"), {"parent": "%s:block/sector_distributor" % NS})
put(D("loot_table/blocks/sector_distributor.json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
    {"type": "minecraft:item", "name": "%s:sector_distributor" % NS}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
shaped("sector_distributor", ["CTC", "EBE", "CRC"], {"C": "create:brass_sheet", "T": "create:electron_tube",
                                                     "E": "minecraft:comparator", "B": "create:brass_casing",
                                                     "R": "minecraft:redstone"}, "sector_distributor")
