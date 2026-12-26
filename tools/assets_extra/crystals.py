_CRYSTALS = [
    ("amethyst_shard", ["minecraft:amethyst_shard"], 1.10, 1.0),
    ("rose_quartz", ["create:rose_quartz", "create_compressed:rose_quartz"], 1.0, 1.10),
]
for _name, _items, _integ, _regen in _CRYSTALS:
    put(D("bulwark/crystals/%s.json" % _name), {"schema": 1, "items": _items, "integrity": _integ, "regen": _regen})
