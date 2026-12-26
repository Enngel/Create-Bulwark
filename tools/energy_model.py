import math
import sys

C = 6.0
REFERENCE_AREA = 100.0
AREA_EXPONENT = 1.5
STRENGTH_EXPONENT = 1.5
MIN_UPKEEP = 1.0
RECOVERY_SECONDS = 30.0
BUFFER_SECONDS = 30.0
COAL_FE = 1600 * 30
FUEL_MAX_FE_T = 8 * 30
PORT_MAX = 100_000_000

CLASSES = {
    "Small":    (1, 64, 8, 3, 4_000, 4.0, 0.80, 8, 500),
    "Medium":   (8, 96, 16, 5, 8_000, 3.0, 0.70, 16, 5_000),
    "Big":      (16, 128, 32, 8, 16_000, 2.5, 0.62, 24, 20_000),
    "Large":    (32, 192, 48, 12, 32_000, 2.0, 0.55, 40, 50_000),
    "Gigantic": (48, 256, 64, 20, 64_000, 1.5, 0.50, 64, 100_000),
    "Hull":     (0, 8, 2, 20, 3_000, 4.0, 0.75, 16, 2_000),
}
HULL_AREA_PER_UNIT = 400.0
SHIPS = [
    ("small boat", 9, 4, 4),
    ("airship", 24, 10, 8),
    ("frigate", 48, 16, 14),
    ("capital ship", 96, 28, 30),
]
THREATS = [
    ("skeleton arrows, 1 per 1.5 s", 1.5, 4 * (1.6 / 3.0) ** 2),
    ("Gunsmithing rifle, 8 per s", 0.125, 12.0),
    ("CBC autocannon, 4 per s", 0.25, 30.0),
    ("CBC HE shell, 1 per 3 s", 3.0, 20 * 12.0 ** 2),
]


def dome(r):
    return 2.0 * math.pi * r * r


def box_surface(x, y, z, pad):
    x, y, z = x + 2 * pad, y + 2 * pad, z + 2 * pad
    return 2.0 * (x * y + y * z + x * z)


def factor(cls, s=1.0, m=0):
    eff = CLASSES[cls][6]
    return eff * s ** STRENGTH_EXPONENT * (1.0 + m / 16.0)


def upkeep(area, f, sustain=1.0):
    if area <= 0:
        return 0.0
    return max(MIN_UPKEEP, C * (area / REFERENCE_AREA) ** AREA_EXPONENT * f * sustain)


def peak(cls, u):
    return u * (1.0 + RECOVERY_SECONDS * CLASSES[cls][5] / 100.0)


def integrity(cls, s=1.0, m=0):
    return (CLASSES[cls][4] + 1000.0 * m) * s


def hull_units(s, surface):
    return 0 if s <= 1 else math.ceil(surface * (s - 1.0) / HULL_AREA_PER_UNIT - 1e-9)


def nice(v):
    e = 10 ** math.floor(math.log10(max(v, 1)))
    for k in (1, 2, 5, 10):
        if k * e >= v:
            return k * e
    return 10 * e


RAID_BURST_S = 20.0
RAID_CYCLE_S = 60.0


def sim(cls, area, period_s, dmg, seconds=600, s=1.0, m=0, sustain=1.0):
    rmin, rmax, rdef, smax, base, regen, eff, slots, body = CLASSES[cls]
    lock = {"Small": 3, "Medium": 5, "Big": 8, "Large": 12, "Gigantic": 20, "Hull": 3}[cls]
    cold = {"Small": 2, "Medium": 3, "Big": 4, "Large": 5, "Gigantic": 6, "Hull": 2}[cls]
    mx = integrity(cls, s, m)
    u = upkeep(area, factor(cls, s, m), sustain)
    fe_per_point = RECOVERY_SECONDS * 20.0 * u / mx
    integ, down, last_hit, next_hit = mx, 0, -10 ** 9, 0.0
    total = peak_fe = 0.0
    collapses = 0
    ticks = seconds * 20
    for t in range(ticks):
        draw = 0.0
        if down > 0:
            down -= 1
            if down == 0:
                integ = mx * 0.25
        else:
            draw += u
            if t / 20.0 >= next_hit and (t / 20.0) % RAID_CYCLE_S < RAID_BURST_S:
                next_hit = t / 20.0 + period_s
                integ -= dmg
                last_hit = t
                if integ <= 0:
                    collapses += 1
                    integ = 0
                    down = (lock + cold) * 20
                    continue
            if t - last_hit >= 60 and integ < mx:
                pts = min(mx - integ, mx * regen / 100.0 / 20.0)
                integ += pts
                draw += pts * fe_per_point
        total += draw
        peak_fe = max(peak_fe, draw)
    return total / ticks, peak_fe, collapses


def fmt(v):
    if v >= 1e9:
        return "%.2fG" % (v / 1e9)
    if v >= 1e6:
        return "%.1fM" % (v / 1e6)
    if v >= 1e4:
        return "%.0fk" % (v / 1e3)
    if v >= 100:
        return "%.0f" % v
    return "%.1f" % v


def table(rows, md):
    if md:
        out = ["| " + " | ".join(rows[0]) + " |", "|" + "---|" * len(rows[0])]
        out += ["| " + " | ".join(r) + " |" for r in rows[1:]]
    else:
        w = [max(len(r[i]) for r in rows) for i in range(len(rows[0]))]
        out = ["  ".join(c.ljust(w[i]) for i, c in enumerate(r)) for r in rows]
    print("\n".join(out))
    print()


def main():
    md = "--markdown" in sys.argv
    h = (lambda t: print("### " + t + "\n")) if md else (lambda t: print("== " + t))

    h("Default field of each class (dome at the default radius, x1, no matrices)")
    rows = [["class", "radius", "surface m²", "upkeep FE/t", "peak FE/t", "store FE", "body intake FE/t", "integrity"]]
    for cls, c in CLASSES.items():
        if cls == "Hull":
            continue
        a = dome(c[2])
        u = upkeep(a, factor(cls))
        rows.append([cls, str(c[2]), fmt(a), fmt(u), fmt(peak(cls, u)), fmt(peak(cls, u) * BUFFER_SECONDS * 20),
                     fmt(c[8]), fmt(integrity(cls))])
    table(rows, md)

    h("Largest field of each class (top radius and strength, every module slot a matrix)")
    rows = [["class", "radius", "strength", "matrices", "upkeep FE/t", "peak FE/t", "Energy Ports at 100M", "integrity"]]
    for cls, c in CLASSES.items():
        if cls == "Hull":
            continue
        a = dome(c[1])
        u = upkeep(a, factor(cls, c[3], c[7]))
        p = peak(cls, u)
        ports = max(0, math.ceil((p - c[8]) / PORT_MAX))
        rows.append([cls, str(c[1]), "x%d" % c[3], str(c[7]), fmt(u), fmt(p), str(ports), fmt(integrity(cls, c[3], c[7]))])
    table(rows, md)

    h("Small Shield Generator on furnace fuel (coal = 48,000 FE; fuel feeds at most 240 FE/t)")
    rows = [["radius", "upkeep FE/t", "coal per minute (holding)", "coal per minute (recovering)", "fuel alone enough"]]
    for r in (4, 8, 12, 16, 24):
        u = upkeep(dome(r), factor("Small"))
        p = peak("Small", u)
        rows.append([str(r), fmt(u), "%.2f" % (u * 1200 / COAL_FE), "%.2f" % (p * 1200 / COAL_FE),
                     "yes" if p <= FUEL_MAX_FE_T else ("holding only" if u <= FUEL_MAX_FE_T else "no")])
    table(rows, md)

    h("Hull Shield Generator on ships (2-block clearance, Hull Skin sustain 0.5)")
    rows = [["ship", "blocks", "surface m²", "x1 FE/t", "x5 FE/t (hardware)", "x20 FE/t (hardware)", "x20 peak FE/t"]]
    for name, x, y, z in SHIPS:
        a = box_surface(x, y, z, 2)
        u1 = upkeep(a, factor("Hull"), 0.5)
        u5 = upkeep(a, factor("Hull", 5, hull_units(5, a)), 0.5)
        u20 = upkeep(a, factor("Hull", 20, hull_units(20, a)), 0.5)
        rows.append([name, "%dx%dx%d" % (x, y, z), fmt(a), fmt(u1), "%s (%d)" % (fmt(u5), hull_units(5, a)),
                     "%s (%d)" % (fmt(u20), hull_units(20, a)), fmt(peak("Hull", u20))])
    table(rows, md)

    h("Raids on each class's default field: 20 s of fire every minute for 10 minutes (mean / peak FE/t / collapses)")
    rows = [["threat"] + [cls for cls in CLASSES if cls != "Hull"]]
    for name, period, dmg in THREATS:
        row = [name]
        for cls, c in CLASSES.items():
            if cls == "Hull":
                continue
            mean, pk, col = sim(cls, dome(c[2]), period, dmg)
            row.append("%s / %s%s" % (fmt(mean), fmt(pk), (" / %d down" % col) if col else ""))
        rows.append(row)
    table(rows, md)

    h("Target checks")
    checks = []
    u_small = upkeep(dome(8), factor("Small"))
    checks.append(("T1 a default Small runs on coal: one coal lasts at least 45 s while holding",
                   COAL_FE / u_small / 20 >= 45, "%.0f s" % (COAL_FE / u_small / 20)))
    checks.append(("T1b and fuel alone covers its peak (recovering) draw", peak("Small", u_small) <= FUEL_MAX_FE_T,
                   fmt(peak("Small", u_small)) + " FE/t"))
    g = CLASSES["Gigantic"]
    u_max = upkeep(dome(g[1]), factor("Gigantic", g[3], g[7]))
    checks.append(("T2 the largest Gigantic needs reactor-scale power (100M to 1G FE/t)", 1e8 <= u_max <= 1e9,
                   fmt(u_max) + " FE/t"))
    ok = True
    for cls, c in CLASSES.items():
        if cls == "Hull":
            continue
        u = upkeep(dome(c[2]), factor(cls))
        ok &= c[8] >= 2 * peak(cls, u)
    checks.append(("T3 each body intake covers twice its default field's peak draw", ok, ""))
    order = [cls for cls in CLASSES if cls != "Hull"]
    ok = all(CLASSES[b][6] < CLASSES[a][6] for a, b in zip(order, order[1:]))
    ok &= all(CLASSES[b][8] > CLASSES[a][8] for a, b in zip(order, order[1:]))
    checks.append(("T4 the ladder: each class above is more efficient and takes in more", ok, ""))
    a = dome(48)
    ok = all(upkeep(a, factor(cls)) <= upkeep(a, factor(lo))
             for lo, cls in zip(order, order[1:]) if CLASSES[lo][1] >= 48 and CLASSES[cls][0] <= 48)
    checks.append(("T5 the same field costs less on a higher class", ok, ""))
    ok = all(c[8] + 64 * PORT_MAX >= peak(cls, upkeep(dome(max(c[1], 1)), factor(cls, c[3], c[7])))
             for cls, c in CLASSES.items() if cls != "Hull")
    checks.append(("T6 every largest field can be paid through at most 64 Energy Ports", ok, ""))
    rows = [["check", "result", "value"]] + [[n, "PASS" if r else "FAIL", v] for n, r, v in checks]
    table(rows, md)
    return 0 if all(r for _, r, _ in checks) else 1


if __name__ == "__main__":
    sys.exit(main())
