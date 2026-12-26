import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from shapes_roster import TYPES as _ALL_TYPES, enabled as _enabled, resist_with_perks, reflect_cost

TYPES = [t for t in _ALL_TYPES if _enabled(t)]
SKIPPED = [t["id"] for t in _ALL_TYPES if not _enabled(t)]

PAD = 1.5
POOL = 4000.0
REGEN = 100.0
SUSTAIN_FC = 0.02 * 20
HEAT_CAP, COOLING = 100.0, 2.5
DOWNTIME = 10.0
COLD_START = 6.0
BUDGET = 1500.0

DIRS = ("front", "rear", "side", "top", "bottom")
COVER = {
    "full": dict(front=1, rear=1, side=1, top=1, bottom=1),
    "no_underside": dict(front=1, rear=1, side=1, top=1, bottom=0),
    "front": dict(front=1, rear=0, side=0.2, top=0.15, bottom=0.15),
    "top": dict(front=0.25, rear=0.25, side=0.25, top=1, bottom=0),
    "perimeter": dict(front=1, rear=1, side=1, top=0, bottom=0),
    "plane": dict(front=1, rear=0, side=0.1, top=0.05, bottom=0),
    "none": dict(front=0, rear=0, side=0, top=0, bottom=0),
}
WEAK_SHARE = {
    "rim": dict(front=0.35, rear=0.35, side=0.5, top=0.05, bottom=0.0),
    "cap_end": dict(front=0.8, rear=0.8, side=0.15, top=0.1, bottom=0.1),
    "corner": dict(front=0.2, rear=0.2, side=0.2, top=0.2, bottom=0.2),
    "edge": dict(front=0.25, rear=0.0, side=0.0, top=0.0, bottom=0.0),
}

STRUCTURES = {
    "long_ship": (40, 8, 10, False),
    "compact_ship": (12, 10, 12, False),
    "boxy_base": (22, 12, 22, True),
    "tower_base": (10, 24, 10, True),
}

SCENARIOS = [
    ("artillery_from_above", "boxy_base", 60, 380, dict(top=0.85, side=0.15), dict(explosive=0.8, shrapnel=0.2), 0.0, 0.15, False, False),
    ("bomber_raid", "compact_ship", 45, 260, dict(top=0.75, side=0.25), dict(explosive=0.7, shrapnel=0.3), 0.2, 0.25, False, False),
    ("broadside_long_ship", "long_ship", 60, 420, dict(side=0.85, top=0.15), dict(piercing=0.5, kinetic=0.5), 0.0, 0.2, False, False),
    ("convoy_escort", "long_ship", 240, 110, dict(front=0.1, rear=0.1, side=0.55, top=0.15, bottom=0.1), dict(kinetic=0.6, explosive=0.4), 0.25, 0.45, False, False),
    ("head_on_charge", "long_ship", 30, 700, dict(front=0.9, side=0.1), dict(piercing=0.6, kinetic=0.4), 0.0, 0.15, False, False),
    ("flanking_fire", "compact_ship", 60, 260, dict(front=0.25, side=0.3, rear=0.35, top=0.1), dict(kinetic=1.0), 0.0, 0.3, False, False),
    ("dogfight", "compact_ship", 75, 420, dict(front=0.2, rear=0.2, side=0.3, top=0.15, bottom=0.15), dict(kinetic=0.4, explosive=0.3, piercing=0.15, energy=0.15), 0.3, 0.1, False, False),
    ("fast_transit", "compact_ship", 20, 120, dict(front=0.6, side=0.3, top=0.1), dict(kinetic=1.0), 0.0, 0.7, False, False),
    ("laser_burn", "compact_ship", 90, 170, dict(side=0.7, front=0.3), dict(thermal=0.7, energy=0.3), 0.0, 0.15, True, False),
    ("cannon_duel", "compact_ship", 60, 560, dict(front=0.5, side=0.5), dict(piercing=0.5, kinetic=0.5), 0.0, 0.15, False, False),
    ("close_explosions", "compact_ship", 40, 330, dict(side=0.4, bottom=0.3, top=0.3), dict(explosive=1.0), 0.0, 0.15, False, False),
    ("long_siege", "boxy_base", 600, 150, dict(front=0.2, side=0.35, rear=0.2, top=0.25), dict(kinetic=0.5, explosive=0.5), 0.4, 0.6, False, False),
    ("ground_assault", "boxy_base", 90, 180, dict(front=0.35, side=0.4, rear=0.25), dict(kinetic=0.7, piercing=0.3), 0.35, 0.35, False, False),
    ("tunnelling_attack", "boxy_base", 60, 220, dict(bottom=0.8, side=0.2), dict(explosive=1.0), 0.0, 0.15, False, False),
    ("sniper_line", "boxy_base", 120, 220, dict(front=1.0), dict(piercing=1.0), 0.0, 0.5, False, False),
    ("shell_barrage_tower", "tower_base", 120, 200, dict(front=0.3, side=0.4, rear=0.2, top=0.1), dict(explosive=0.7, kinetic=0.3), 0.0, 0.4, False, False),
    ("one_turret", "long_ship", 120, 60, dict(front=0.6, side=0.4), dict(kinetic=1.0), 0.0, 0.8, False, True),
]


def kind_of(t, struct):
    ground = STRUCTURES[struct][3]
    return t["ground"] if ground else t["ship"]


def coverage(t, kind):
    if kind == "none":
        return "none"
    if t["coverage"] == "local":
        return "full"
    if kind in ("sphere", "capsule", "rounded_box", "hull"):
        return "full"
    return {"dome": "no_underside", "band": "perimeter", "wall": "plane"}.get(kind, t["coverage"])


LAYER_GAP = 2.0


VEHICLES = [("small plane", "Hull Skin", 247, 0.5), ("medium plane", "Hull Skin", 999, 0.5), ("medium plane", "Bubble", 2463, 1.0),
            ("medium plane", "Lattice Cage", 2248, 1.0), ("big ship", "Hull Skin", 3764, 0.5), ("big ship", "Bubble", 14203, 1.0)]


def strength(m):
    return max(0.25, m / 8.0)


def vehicle_total(area, sustain, matrices):
    return (FE_BASE * UPKEEP_SCALE * (area / 64.0) ** AREA_EXP * sustain + math.ceil(20 * min(8192, area / 64.0))) * strength(matrices)


def ground_area(t, radius=8.0):
    sh = t.get("shape", {})
    kind = t.get("ground", "none")
    if kind in ("none", "hull"):
        return None
    R = max(1.0, radius)
    size = R
    if sh.get("max_radius"):
        rr = max(1.0, min(sh["max_radius"], R))
        a, size = 4 * math.pi * rr * rr, rr
    elif kind == "sphere":
        a = 4 * math.pi * R * R
    elif kind == "dome":
        a = 2 * math.pi * R * R
    elif kind == "cap":
        a = 2 * math.pi * R * R * (1 - math.cos(math.radians(sh.get("cap_angle", 60))))
    elif kind == "capsule":
        r, ln = R * 0.5, R * 0.5
        a = 4 * math.pi * r * r + 2 * math.pi * r * (2 * ln)
    elif kind == "rounded_box":
        r = min(2.0, R / 4.0)
        ix, iy, iz = R - r, R / 2.0 - r, R - r
        a = 8 * (ix * iy + iy * iz + ix * iz) + 4 * math.pi * r * (ix + iy + iz) + 4 * math.pi * r * r
    elif kind == "band":
        h = max(2.0, R * sh.get("height", 0.6))
        a = 2 * math.pi * R * 2 * (h / 2.0)
    elif kind == "cone":
        ln = max(0.5, R)
        rr = max(0.5, max(1.0, R * math.tan(max(0.1, math.radians(sh.get("cap_angle", 60))))))
        a = math.pi * rr * math.sqrt(rr * rr + ln * ln)
    elif kind == "wall":
        a = 4 * R * (R / 2.0)
    else:
        return None
    if sh.get("inner", 0) > 0:
        f = (max(1.0, size) + LAYER_GAP) / max(1.0, size)
        a = a * f * f * (1 + (1 / f) ** 2)
    return a


def area(t, kind, struct):
    lx, ly, lz, ground = STRUCTURES[struct]
    hx, hy, hz = lx / 2.0, ly / 2.0, lz / 2.0
    sh = t.get("shape", {})
    pad = PAD + sh.get("pad", 0)
    cap = sh.get("cap_angle", 60)
    if sh.get("max_radius"):
        return 4 * math.pi * sh["max_radius"] ** 2
    if ground:
        diag = math.sqrt(hx * hx + hz * hz)
        if kind in ("dome", "sphere", "cap"):
            r = math.sqrt(diag ** 2 + ly ** 2) + pad
            a = {"dome": 2 * math.pi * r * r, "sphere": 4 * math.pi * r * r,
                 "cap": 2 * math.pi * r * r * (1 - math.cos(math.radians(cap)))}[kind]
        elif kind in ("rounded_box", "hull"):
            r = max(hx, hz, ly) + pad
            a = 16 * r * r
        elif kind == "band":
            r = max(diag + pad, ly / 0.6)
            a = 2 * math.pi * r * (r * sh.get("height", 0.6))
        elif kind == "wall":
            r = max(hz, ly) + pad
            a = 2 * r * r
        elif kind == "cone":
            r = math.sqrt(diag ** 2 + ly ** 2) + pad
            base = r * math.tan(math.radians(cap))
            a = math.pi * base * math.sqrt(base * base + r * r)
        elif kind == "capsule":
            r = 2 * math.sqrt(hz * hz + (ly / 2.0) ** 2) + pad
            a = 4 * math.pi * (r / 2) ** 2 + 2 * math.pi * (r / 2) * r
        else:
            return 0.0
    else:
        if kind == "sphere" or kind == "cap":
            r = math.sqrt(hx * hx + hy * hy + hz * hz) + pad
            a = 4 * math.pi * r * r if kind == "sphere" else 2 * math.pi * r * r * (1 - math.cos(math.radians(cap)))
        elif kind == "dome":
            r = math.sqrt(hx * hx + (2 * hy) ** 2 + hz * hz) + pad
            a = 2 * math.pi * r * r
        elif kind == "capsule":
            half = max(hx, hy, hz)
            others = sorted((hx, hy, hz))[:2]
            r = math.sqrt(others[0] ** 2 + others[1] ** 2) + pad
            a = 4 * math.pi * r * r + 2 * math.pi * r * 2 * half
        elif kind == "rounded_box":
            rr = min(2 * pad, 0.5 * (min(hx, hy, hz) + pad))
            ix, iy, iz = hx + pad - rr, hy + pad - rr, hz + pad - rr
            a = 8 * (ix * iy + iy * iz + ix * iz) + 4 * math.pi * rr * (ix + iy + iz) + 4 * math.pi * rr * rr
        elif kind == "band":
            r = math.sqrt(hx * hx + hz * hz) + pad
            a = 2 * math.pi * r * 2 * (hy + pad)
        elif kind == "wall":
            a = 4 * (max(hz, hy) + pad) * (min(hz, hy) + pad)
        elif kind == "cone":
            dims = sorted((hx, hy, hz))
            base = math.sqrt(dims[0] ** 2 + dims[1] ** 2) + pad
            length = max(base / math.tan(math.radians(cap)), dims[2] + pad + 0.35 * base)
            a = math.pi * base * math.sqrt(base * base + length * length)
        elif kind == "hull":
            d = 0.75
            a = 2 * (lx * ly + ly * lz + lx * lz) + d * 4 * (lx + ly + lz) * math.pi / 2 + 4 * math.pi * d * d
        else:
            return 0.0
    if sh.get("inner"):
        a *= 1 + sh["inner"] ** 2
    return a


def evaluate(t, sc):
    name, struct, dur, dps, dirs, dmg, light, cost_w, laser, turret = sc
    kind = kind_of(t, struct)
    if t["coverage"] == "local" and not turret:
        cover = {d: 0.12 for d in DIRS}
    else:
        cover = COVER[coverage(t, kind)]
    intercept = sum(share * cover[d] for d, share in dirs.items())
    if intercept <= 0:
        return 0.0, 0.0, 0.0
    if t.get("porous"):
        intercept *= (1 - light)
    m = t["mods"]
    resist = sum(share * resist_with_perks(t).get(k, 1.0) for k, share in dmg.items())
    weak = 1.0
    if t.get("weak"):
        zone, mul = t["weak"]
        covered = sum(share * cover[d] for d, share in dirs.items()) or 1.0
        weak = 1 + (mul - 1) * sum(share * cover[d] * WEAK_SHARE[zone][d] for d, share in dirs.items()) / covered
    reflect = reflect_cost(t)
    solid = sum(share for k, share in dmg.items() if k in ("kinetic", "piercing", "shrapnel"))
    suppression = 0.35 * solid if reflect and not laser else 0.0
    taken = dps * (1 - suppression) * intercept * resist * weak * (reflect if reflect else 1.0)
    pool = POOL * m.get("integrity", 1.0) * (1 + t.get("layers", 0))
    regen = REGEN * m.get("regen", 1.0)
    hold = pool / (taken - regen) if taken > regen else float("inf")
    heat_rate = taken * m.get("heat", 1.0) * 0.01 - COOLING
    if heat_rate > 0:
        hold = min(hold, HEAT_CAP / heat_rate)
    downtime = DOWNTIME + COLD_START * m.get("spool", 1.0)
    if hold >= dur:
        up = 1.0
    elif dur > 2 * (hold + downtime):
        up = hold / (hold + downtime)
    else:
        up = hold / dur
    a = 4 * math.pi * 3 ** 2 if (turret and t["coverage"] == "local") else area(t, kind, struct)
    fc = a * SUSTAIN_FC * m.get("sustain", 1.0)
    if fc > BUDGET:
        up *= BUDGET / fc
    blocked = intercept * up
    return blocked - cost_w * fc / BUDGET, blocked, fc


FE_BASE, UPKEEP_SCALE, AREA_EXP, POWER_EXP = 20.0, 1.0, 1.25, 2.0
BASE_MOD_STRENGTH, BASE_MOD_UPKEEP, BASE_MOD_MAX_INPUT = 0.6, 1.0, 2000
BASE_BURN_FE_PER_TICK, BASE_BURN_REFERENCE_AREA, BASE_BURN_MAX_GROUND_RATE = 20.0, 64.0, 8192.0
ALTERNATOR = 480 * 0.75
ACCUMULATOR = 2_000_000
LATE_GAME = 20_000
SHELLS = [("radius-6 dome", 2 * math.pi * 36), ("radius-8 dome", 2 * math.pi * 64), ("radius-12 dome", 2 * math.pi * 144),
          ("radius-16 dome", 2 * math.pi * 256), ("radius-24 dome", 2 * math.pi * 576)]
POWERS = (0.5, 1.0, 2.0, 3.0)


def upkeep(area, power=1.0, sustain=1.0):
    return FE_BASE * UPKEEP_SCALE * (area / 64.0) ** AREA_EXP * power ** POWER_EXP * sustain


def base_mod_burn(area):
    rate = min(BASE_BURN_MAX_GROUND_RATE, max(0.1, area / BASE_BURN_REFERENCE_AREA))
    return math.ceil(BASE_BURN_FE_PER_TICK * rate)


def energy_report():
    lines = ["# Field energy (current pack balance) — generated by tools/balance_shapes.py --energy", "",
             "Bulwark upkeep = %g x %g x (area/64)^%g x power^%g x type sustain. The table also includes the Shield Generators "
             "burn at maximum heat: ceil(%g x min(%g, area/%g)). Alternator = %d FE/t (Crafts & Additions at 256 RPM, 16384 SU). "
             "Accumulator = %s FE. Late-game plant = %s FE/t." % (
                 FE_BASE, UPKEEP_SCALE, AREA_EXP, POWER_EXP, BASE_BURN_FE_PER_TICK, BASE_BURN_MAX_GROUND_RATE,
                 BASE_BURN_REFERENCE_AREA, ALTERNATOR, format(ACCUMULATOR, ","), format(LATE_GAME, ",")), "",
             "| Shell | Area | Power | Bulwark upkeep FE/t | SG burn FE/t (max heat) | Total FE/t | Alternators to hold it | "
             "One full accumulator lasts |", "|---|---|---|---|---|---|---|---|"]
    for name, area in SHELLS:
        for p in POWERS:
            fe = upkeep(area, p)
            burn = base_mod_burn(area)
            total = fe + burn
            minutes = ACCUMULATOR / total / 20 / 60
            lines.append("| %s | %d | x%g | %s | %s | %s | %.1f | %s |" % (
                name, area, p, format(round(fe), ","), format(burn, ","), format(round(total), ","), total / ALTERNATOR,
                "%.1f min" % minutes if minutes < 120 else "%.1f h" % (minutes / 60)))
    lo, hi = 0.0, 64.0 * (BASE_MOD_MAX_INPUT / (FE_BASE * UPKEEP_SCALE * BASE_MOD_UPKEEP)) ** (1 / AREA_EXP)
    for _ in range(60):
        mid = (lo + hi) / 2.0
        if upkeep(mid) * BASE_MOD_UPKEEP + base_mod_burn(mid) <= BASE_MOD_MAX_INPUT:
            lo = mid
        else:
            hi = mid
    lines += ["", "**Plain Shield Generators fields (E4):** strength x%g, upkeep x%g of a Bulwark field at x1, and at most %d FE/t of input "
              "(the base mod's cap). Including its own burn at maximum heat, the largest plain field that can be held is about %d square blocks." % (
                  BASE_MOD_STRENGTH, BASE_MOD_UPKEEP, BASE_MOD_MAX_INPUT,
                  math.floor(lo)), "",
              "**Shield types** on the ground at dome radius 8, power x1, each with ITS OWN real shell area (until 0.7.13 "
              "this line gave every type the area of a dome): " + ", ".join(
                  "%s %s sq blocks = %s FE/t" % (t["id"], format(round(ground_area(t)), ","),
                                         format(round(upkeep(ground_area(t), 1.0, t.get("mods", {}).get("sustain", 1.0))), ","))
                  for t in TYPES if ground_area(t) is not None) + "; Hull Skin: ships only (its area is the base mod's hull).", "",
              "**Strength (rebalance 2026-11-23):** every number above is for a field with 8 Integrity Matrices. The upkeep AND the "
              "Shield Generators burn are multiplied by max(0.25, matrices / 8): 3 matrices pay x0.375, 16 pay x2.", "",
              "**Vehicles** (voxel models; areas as the mod fits them; power x1; total = Bulwark upkeep + SG burn, both x strength):", "",
              "| Vehicle | Shield | Area | 3 matrices FE/t | alternators | 16 matrices FE/t | alternators |", "|---|---|---|---|---|---|---|"] + [
                  "| %s | %s | %s | %s | %.1f | %s | %.1f |" % (v, sh, format(round(ar), ","), format(round(vehicle_total(ar, su, 3)), ","),
                                                         vehicle_total(ar, su, 3) / ALTERNATOR, format(round(vehicle_total(ar, su, 16)), ","),
                                                         vehicle_total(ar, su, 16) / ALTERNATOR)
                  for v, sh, ar, su in VEHICLES] + ["",
              "**Reading:** one max-speed alternator can sustain a reference radius-8 dome at x1, but with little headroom. Larger or stronger "
              "shields, extra upkeep and lower RPM need more generation. The 2,000,000 FE accumulator lasts about five minutes for that "
              "reference field at maximum base-generator heat."]
    return chr(10).join(lines)


def main():
    out_path = sys.argv[sys.argv.index("--markdown") + 1] if "--markdown" in sys.argv else None
    if "--energy" in sys.argv:
        text = energy_report()
        print(text)
        with open(sys.argv[sys.argv.index("--energy") + 1], "w", encoding="utf-8", newline=chr(10)) as f:
            f.write(text + chr(10))
        return 0
    names = [t["id"] for t in TYPES]
    scores = {t["id"]: [evaluate(t, sc)[0] for sc in SCENARIOS] for t in TYPES}
    wins = {n: [] for n in names}
    lines = ["| Scenario | Best | Runner-up | Margin |", "|---|---|---|---|"]
    for i, sc in enumerate(SCENARIOS):
        ranked = sorted(names, key=lambda n: -scores[n][i])
        wins[ranked[0]].append(sc[0])
        lines.append("| %s | %s | %s | %.3f |" % (sc[0], ranked[0], ranked[1], scores[ranked[0]][i] - scores[ranked[1]][i]))
    dominated = []
    for a in names:
        for b in names:
            if a != b and all(scores[b][i] >= scores[a][i] for i in range(len(SCENARIOS))) \
                    and any(scores[b][i] > scores[a][i] for i in range(len(SCENARIOS))):
                dominated.append((a, b))
                break
    ok = True
    max_wins = max(3, -(-len(SCENARIOS) // max(1, len(names))) + 1)
    if SKIPPED:
        lines.append("Disabled types, not offered and not balanced: " + ", ".join(SKIPPED) + ".")
    lines += ["", "| Type | Wins (1-%d) | Scenarios |" % max_wins, "|---|---|---|"]
    for n in names:
        w = wins[n]
        good = 1 <= len(w) <= max_wins
        ok &= good
        lines.append("| %s | %d%s | %s |" % (n, len(w), "" if good else " **FAIL**", ", ".join(w) or "-"))
    for a, b in dominated:
        lines.append("\n**FAIL**: %s is dominated by %s" % (a, b))
        ok = False
    lines.append("\nResult: **%s** (%d types, %d scenarios)" % ("PASS" if ok else "FAIL", len(names), len(SCENARIOS)))
    text = "\n".join(lines)
    print(text)
    if out_path:
        with open(out_path, "w", encoding="utf-8", newline="\n") as f:
            f.write(text + "\n")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
