import gzip
import io
import os
import struct
import sys

DATA_VERSION = 3955
NS = "create_bulwark"
GENERATORS = ("small", "medium", "big", "large", "gigantic", "hull")

CONNECTS = {NS + ":" + n for n in (
    "field_bus", "field_dynamo", "integrity_matrix", "regenerator_coil", "radiator_fins", "flywheel_capacitor",
    "signal_interface", "threat_relay", "frequency_modulator", "pattern_projector", "shape_lens",
    "field_architect_table", "field_impact_sensor", "emergency_rack", "mooring_coupler", "ward_plate", "service_meter", "field_energy_port",
    "lightning_collector", "overcharge_coil", "sector_distributor", "field_analyzer", "reactor_field_coupling", "creative_field_cell", "shield_generator_part")} | {
    NS + ":" + c + "_shield_generator" for c in GENERATORS}


def _name(b, s):
    raw = s.encode("utf-8")
    b.write(struct.pack(">H", len(raw)))
    b.write(raw)


class Int(int):
    pass


def _tag_id(v):
    if isinstance(v, dict):
        return 10
    if isinstance(v, list):
        return 9
    if isinstance(v, str):
        return 8
    if isinstance(v, int):
        return 3
    raise TypeError(type(v))


def _payload(b, v):
    t = _tag_id(v)
    if t == 10:
        for k, x in v.items():
            b.write(bytes([_tag_id(x)]))
            _name(b, k)
            _payload(b, x)
        b.write(b"\x00")
    elif t == 9:
        inner = _tag_id(v[0]) if v else 0
        b.write(bytes([inner]))
        b.write(struct.pack(">i", len(v)))
        for x in v:
            _payload(b, x)
    elif t == 8:
        _name(b, v)
    elif t == 3:
        b.write(struct.pack(">i", int(v)))


def nbt_bytes(root):
    b = io.BytesIO()
    b.write(b"\x0a")
    _name(b, "")
    _payload(b, root)
    return gzip.compress(b.getvalue(), mtime=0)


def floor():
    return {(x, 0, z): ("minecraft:white_concrete" if (x + z) % 2 == 0 else "minecraft:light_gray_concrete", {})
            for x in range(5) for z in range(5)}


def bw(name, **props):
    return (NS + ":" + name, {k: str(v).lower() for k, v in props.items()})


def core():
    return bw("small_shield_generator", facing="south", lit=False)


def scene(blocks, height=3):
    b = floor()
    b.update(blocks)
    return {"size": (5, height, 5), "blocks": b}


FOOTPRINTS = {"medium": (0, 2, 0), "big": (1, 2, 0), "large": (1, 3, 1), "gigantic": (2, 3, 1)}


def step_to_main(dx, dy, dz):
    if dy != 0:
        return "down" if dy > 0 else "up"
    if dx != 0 and abs(dx) >= abs(dz):
        return "west" if dx > 0 else "east"
    return "north" if dz > 0 else "south"


def wing_at(cid, dx, dy, dz):
    if cid != "gigantic" or dy != 0 or abs(dx) != 1 or abs(dz) != 1:
        return 0
    if dx == 1 and dz == -1:
        return 1
    if dx == 1:
        return 2
    return 3 if dz == 1 else 4


def machine(cid, main):
    half, height, below = FOOTPRINTS[cid]
    mx, my, mz = main
    out = {main: bw(cid + "_shield_generator", facing="south", lit=False)}
    for dy in range(-below, height - below):
        for dx in range(-half, half + 1):
            for dz in range(-half, half + 1):
                if (dx, dy, dz) != (0, 0, 0):
                    out[(mx + dx, my + dy, mz + dz)] = bw("shield_generator_part", facing=step_to_main(dx, dy, dz),
                                                          wing=wing_at(cid, dx, dy, dz))
    return out


SCENES = {
    "assembly": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("field_bus"),
                       (3, 1, 1): bw("integrity_matrix", status="active", bars=5), (3, 1, 3): bw("regenerator_coil", heat=1)}),
    "field_dynamo": scene({(1, 1, 1): core(), (2, 1, 1): bw("field_bus"), (2, 1, 2): bw("field_dynamo", axis="x"),
                           (3, 1, 2): ("create:shaft", {"axis": "x"}), (4, 1, 2): ("create:shaft", {"axis": "x"})}),
    "shape_lens": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("shape_lens", facing="north")}),
    "architect_table": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"),
                              (3, 1, 2): bw("field_architect_table", facing="south")}),
    "impact_sensor": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"),
                            (3, 1, 2): bw("field_impact_sensor", mode="pulse", power=0),
                            (4, 1, 2): ("minecraft:redstone_lamp", {"lit": "false"})}),
    "field_link": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("field_link", facing="south", lit=False)}),
    "signal_interface": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("signal_interface", status="active"),
                               (3, 2, 2): ("minecraft:lever", {"face": "floor", "facing": "south", "powered": "false"})}),
    "threat_relay": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("threat_relay", status="active")}),
    "small_shield_generator": scene({(2, 1, 2): bw("small_shield_generator", facing="south", lit=False),
                                     (3, 1, 2): ("minecraft:lever", {"face": "wall", "facing": "east", "powered": "false"})}),
    "medium_shield_generator": scene({**machine("medium", (2, 1, 2)),
                                      (3, 2, 2): ("minecraft:lever", {"face": "wall", "facing": "east", "powered": "false"})}, height=4),
    "big_shield_generator": scene({**machine("big", (2, 1, 2)),
                                   (4, 1, 2): ("minecraft:lever", {"face": "wall", "facing": "east", "powered": "false"})}, height=4),
    "large_shield_generator": scene({**machine("large", (2, 2, 2)),
                                     (4, 1, 2): ("minecraft:lever", {"face": "wall", "facing": "east", "powered": "false"})}, height=5),
    "gigantic_shield_generator": scene({**machine("gigantic", (2, 2, 2)),
                                        (2, 4, 4): ("minecraft:lever", {"face": "floor", "facing": "south", "powered": "false"})}, height=5),
    "hull_shield_generator": scene({(3, 1, 2): bw("hull_shield_generator", facing="south", lit=False),
                                    (3, 1, 1): bw("field_bus"), (3, 2, 1): bw("integrity_matrix", status="active", bars=5)}),
    "emergency_rack": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("emergency_rack", facing="north")}),
    "mooring_coupler": scene({(0, 1, 1): core(), (0, 1, 2): bw("field_bus"), (1, 1, 2): bw("mooring_coupler", facing="east"),
                              (3, 1, 2): bw("mooring_coupler", facing="west"), (4, 1, 2): bw("field_bus"),
                              (4, 1, 1): bw("hull_shield_generator", facing="south", lit=False),
                              (4, 1, 0): ("minecraft:iron_block", {}), (4, 1, 3): ("minecraft:iron_block", {}),
                              (4, 2, 1): ("minecraft:iron_block", {}), (4, 2, 2): ("minecraft:iron_block", {})}),
    "ward_plate": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("field_bus"), (3, 1, 1): bw("ward_plate", facing="north")}),
    "service_meter": scene({(1, 1, 2): core(), (2, 1, 2): bw("service_meter", facing="north", powered=False),
                            (2, 2, 2): ("minecraft:stone_button", {"face": "floor", "facing": "north", "powered": "false"}),
                            (3, 1, 2): ("minecraft:redstone_lamp", {"lit": "false"})}),
    "energy_port": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("field_energy_port")}),
    "lightning_collector": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("lightning_collector"),
                                  (3, 2, 2): ("minecraft:lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"}),
                                  (2, 1, 1): bw("field_bus"), (3, 1, 1): bw("flywheel_capacitor", charge=1)}),
    "overcharge_coil": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("overcharge_coil")}),
    "sector_distributor": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("sector_distributor", status="active"),
                                 (4, 1, 2): ("minecraft:lever", {"face": "wall", "facing": "east", "powered": "false"})}),
    "field_analyzer": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("field_analyzer", facing="north")}),
    "modules": scene({(1, 1, 2): core(), (2, 1, 2): bw("field_bus"), (3, 1, 2): bw("field_bus"),
                      (2, 1, 1): bw("flywheel_capacitor", charge=3), (2, 1, 3): bw("radiator_fins"),
                      (3, 1, 1): bw("pattern_projector", status="active"), (3, 1, 3): bw("frequency_modulator", status="active")}),
    "field_anchor": scene({(1, 1, 3): bw("small_shield_generator", facing="south", lit=True),
                           (3, 1, 1): bw("field_anchor", facing="west", lit=True)}),
    "field_reactor": scene({**{(x, y, z): bw("reactor_casing") for x in (1, 2, 3) for y in (1, 2, 3) for z in (1, 2, 3)},
                            (2, 2, 2): bw("reactor_fuel_channel"), (2, 3, 2): bw("reactor_rod_drive"),
                            (2, 2, 1): bw("field_reactor_console", facing="north"), (1, 3, 0): bw("reactor_fuel_injector", facing="north"),
                            (3, 1, 0): bw("reactor_field_coupling", facing="north"), (4, 1, 0): bw("small_shield_generator", facing="south", lit=True),
                            (0, 2, 2): bw("reactor_circulator", facing="west"), (0, 2, 1): ("create:shaft", {"axis": "z"}),
                            (0, 2, 0): ("create:shaft", {"axis": "z"})}, height=5),
}


def connect_bus(blocks):
    out = dict(blocks)
    dirs = {"east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0), "south": (0, 0, 1), "north": (0, 0, -1)}
    for pos, (bid, props) in blocks.items():
        if bid != NS + ":field_bus":
            continue
        p = dict(props)
        for name, (dx, dy, dz) in dirs.items():
            n = blocks.get((pos[0] + dx, pos[1] + dy, pos[2] + dz))
            p[name] = "true" if n is not None and n[0] in CONNECTS else "false"
        out[pos] = (bid, p)
    return out


def structure(sc):
    blocks = connect_bus(sc["blocks"])
    palette, index, entries = [], {}, []
    for pos in sorted(blocks, key=lambda p: (p[1], p[2], p[0])):
        bid, props = blocks[pos]
        key = (bid, tuple(sorted(props.items())))
        if key not in index:
            index[key] = len(palette)
            pal = {"Name": bid}
            if props:
                pal["Properties"] = dict(sorted(props.items()))
            palette.append(pal)
        entries.append({"pos": [Int(pos[0]), Int(pos[1]), Int(pos[2])], "state": Int(index[key])})
    return {"DataVersion": Int(DATA_VERSION), "size": [Int(v) for v in sc["size"]], "palette": palette,
            "blocks": entries, "entities": []}


def show(name, sc):
    blocks = connect_bus(sc["blocks"])
    print("== %s" % name)
    for y in range(1, sc["size"][1]):
        rows = []
        for z in range(5):
            rows.append(" ".join(("%-14s" % blocks[(x, y, z)][0].split(":")[1][:14]) if (x, y, z) in blocks else ".".ljust(14)
                                 for x in range(5)))
        if any(r.strip(". ") for r in rows):
            print("  y=%d" % y)
            for r in rows:
                print("   " + r)


def write(root, show_layouts=False):
    out_dir = os.path.join(root, "assets", NS, "ponder")
    os.makedirs(out_dir, exist_ok=True)
    for name, sc in SCENES.items():
        with open(os.path.join(out_dir, name + ".nbt"), "wb") as f:
            f.write(nbt_bytes(structure(sc)))
        if show_layouts:
            show(name, sc)
    return out_dir


def main():
    root = sys.argv[1] if len(sys.argv) > 1 and not sys.argv[1].startswith("--") else "src/main/resources"
    out_dir = write(root, "--show" in sys.argv)
    print("wrote %d ponder structures to %s" % (len(SCENES), out_dir))


if __name__ == "__main__":
    main()
