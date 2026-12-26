import math
import sys

TICKS = 20


def plain_fe(area, ship=False, heat=100):
    rate = min(max(area / 64.0, 0.1), 32.0 if ship else 8192.0)
    return max(1, math.ceil(rate * 20.0 * heat / 100.0))


def dome_area(r):
    return 2.0 * math.pi * r * r


def leak_fraction(shudder, s=1.0):
    lo, hi = 5.5 * s, max(5.5 * s + 1e-4, 11.0 * s)
    return min(1.0, max(0.0, (shudder - lo) / (hi - lo)))


class PlainRegion:
    def __init__(self):
        self.amount = 0.0
        self.last = -10 ** 9

    def hit(self, tick, shudder, s=1.0):
        age = tick - self.last
        decayed = 0.0 if age >= 18 else self.amount * (1 - age / 18.0)
        total = decayed + max(0.0, shudder)
        self.amount = total
        self.last = tick
        return leak_fraction(total, s)


def projectile_shudder(speed, mass):
    return 0.5 * speed * math.sqrt(mass)


def blast_shudder(radius, n=8, s=1.0):
    return 0.5 * max(0.5, radius) * min(2.0, 0.75 + 0.12 * math.sqrt(max(1, n))) / (1 + 1.5 * s * s)


THREATS = [
    ("Skeleton arrows (1 every 1.5 s)", 30, ("proj", 1.6, 0.48), 4 * (1.6 / 3.0) ** 2),
    ("Gunsmithing rifle on one spot (8/s)", 2.5, ("proj", 8.0, 1.0), 12.0),
    ("CBC autocannon on one spot (4/s)", 5, ("proj", 6.0, 3.0), 30.0),
    ("CBC solid shot (1 every 4 s)", 80, ("proj", 5.0, 12.0), 300.0),
    ("CBC HE shells (1 every 3 s)", 60, ("blast", 36.0), 20 * 12.0 ** 2),
    ("TNT at the shell (1 every 2 s)", 40, ("blast", 4.0), 20 * 4.0 ** 2),
]

TIERS = {
    "Small":    dict(rmin=1, rmax=64, smax=3, base=4000, regen=4.0, lock=3, cold=2, eff=0.80, slots=8, r_ref=24),
    "Medium":   dict(rmin=8, rmax=96, smax=5, base=8000, regen=3.0, lock=5, cold=3, eff=0.70, slots=16, r_ref=48),
    "Big":      dict(rmin=16, rmax=128, smax=8, base=16000, regen=2.5, lock=8, cold=4, eff=0.62, slots=24, r_ref=64),
    "Large":    dict(rmin=32, rmax=192, smax=12, base=32000, regen=2.0, lock=12, cold=5, eff=0.55, slots=40, r_ref=96),
    "Gigantic": dict(rmin=48, rmax=256, smax=20, base=64000, regen=1.5, lock=20, cold=6, eff=0.50, slots=64, r_ref=160),
    "Hull":     dict(rmin=0, rmax=8, smax=20, base=3000, regen=4.0, lock=3, cold=2, eff=0.75, slots=16, r_ref=None),
}
REGEN_DELAY_TICKS = 60
PLAIN_DEFAULT_LOCK = (10, 6)


NORMAL_MAX_AREA = 2.0 * math.pi * 50.0 ** 2


def bulwark_fe(area, tier, strength=1.0, matrices=0, ship=False):
    t = TIERS[tier]
    uncapped = max(area / 64.0, 0.1) * 20.0
    size = max(1.0, area / NORMAL_MAX_AREA)
    return uncapped * t["eff"] * strength ** 1.5 * (1 + matrices / 16.0) * size


def bulwark_integrity(tier, strength=1.0, matrices=0):
    t = TIERS[tier]
    return (t["base"] + 1000.0 * matrices) * strength


def simulate(threat, tier=None, strength=1.0, matrices=0, seconds=120, seed=1):
    import random
    rng = random.Random(seed)
    name, period, plain, dmg = threat
    region = PlainRegion()
    through = 0.0
    hits = 0
    if tier is not None:
        t = TIERS[tier]
        mx = bulwark_integrity(tier, strength, matrices)
        integ = mx
        regen_per_tick = mx * t["regen"] / 100.0 / TICKS
        down_until = -1
        last_hit = -10 ** 9
        collapses = 0
    tick = 0.0
    end = seconds * TICKS
    next_hit = 0.0
    while tick < end:
        if tier is not None and tick >= down_until and integ <= 0:
            integ = mx * 0.25
        fire = tick >= next_hit
        if fire:
            next_hit += period
            hits += 1
        if tier is not None and tick >= down_until and integ > 0:
            if fire:
                integ -= dmg
                last_hit = tick
                if integ <= 0:
                    collapses += 1
                    integ = 0
                    down_until = tick + (t["lock"] + t["cold"]) * TICKS
            elif tick - last_hit >= REGEN_DELAY_TICKS:
                integ = min(mx, integ + regen_per_tick)
            tick += 1
            continue
        if fire:
            if plain[0] == "proj":
                lf = region.hit(int(tick), projectile_shudder(plain[1], plain[2]))
                through += 1.0 if rng.random() < lf else 0.0
            else:
                lf = region.hit(int(tick), blast_shudder(plain[1]))
                through += lf
        tick += 1
    out = through / max(1, hits)
    if tier is None:
        return out, None
    return out, collapses


def fmt(n):
    return f"{n:,.0f}"


def main(markdown=False):
    sep = " | "
    print("## Cost: FE per tick for a dome (plain = Shield Generators on FE at full signal)\n")
    radii = [8, 16, 24, 32, 50, 64, 96, 128, 192, 256]
    header = ["radius", "plain"] + [k for k in TIERS if k != "Hull"]
    print(sep.join(header))
    print(sep.join(["---"] * len(header)))
    for r in radii:
        a = dome_area(r)
        row = [str(r), fmt(plain_fe(a)) if r <= 50 else "(max 50)"]
        for k, t in TIERS.items():
            if k == "Hull":
                continue
            row.append(fmt(bulwark_fe(a, k)) if t["rmin"] <= r <= t["rmax"] else "-")
        print(sep.join(row))
    print("\n## Maximum build: largest radius, maximum strength, all module slots on Integrity Matrices\n")
    print(sep.join(["tier", "radius", "strength", "matrices", "integrity", "FE/t", "base mod bills", "Bulwark bills"]))
    print(sep.join(["---"] * 8))
    for k, t in TIERS.items():
        if k == "Hull":
            continue
        a = dome_area(t["rmax"])
        fe = bulwark_fe(a, k, t["smax"], t["slots"])
        cap = 8192.0 * 20.0
        print(sep.join([k, str(t["rmax"]), "x%d" % t["smax"], str(t["slots"]),
                        fmt(bulwark_integrity(k, t["smax"], t["slots"])), fmt(fe), fmt(min(fe, cap)), fmt(max(0.0, fe - cap))]))
    print("\n## Strength: integrity of a bare generator (no modules) at x1 and at its maximum strength\n")
    print(sep.join(["tier", "x1 integrity", "max strength", "integrity at max", "FE/t x1 at ref radius",
                    "FE/t at max strength", "regen %/s", "down after collapse (s)"]))
    print(sep.join(["---"] * 8))
    for k, t in TIERS.items():
        area = dome_area(t["r_ref"]) if t["r_ref"] else 900.0
        print(sep.join([k, fmt(bulwark_integrity(k)), "x%d" % t["smax"], fmt(bulwark_integrity(k, t["smax"])),
                        fmt(bulwark_fe(area, k, ship=k == "Hull")) + f" (r {t['r_ref'] or 'ship 900 m2'})",
                        fmt(bulwark_fe(area, k, t["smax"], ship=k == "Hull")), str(t["regen"]),
                        str(t["lock"] + t["cold"])]))
    print("\n## Protection: share of hits that get through 120 s of sustained fire (bare generator, x1)\n")
    tiers = list(TIERS)
    print(sep.join(["threat", "plain"] + tiers))
    print(sep.join(["---"] * (2 + len(tiers))))
    for th in THREATS:
        row = [th[0], f"{simulate(th)[0]*100:.0f} %"]
        for k in tiers:
            frac, col = simulate(th, k)
            row.append(f"{frac*100:.0f} %" + (f" ({col} down)" if col else ""))
        print(sep.join(row))


if __name__ == "__main__":
    main("--markdown" in sys.argv)
