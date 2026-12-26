import sys

import energy_model as em

GRADES = {
    "crude": (20_000, 3.0, 0.10, 0.015, 0.010, 0.00, 0.002, 4.0, 100, 120),
    "clad": (640_000, 9.0, 0.15, 0.040, 0.030, 0.05, 0.0002, 6.0, 250, 50),
    "resonant": (20_000_000, 30.0, 0.25, 0.100, 0.080, 0.15, 0.0, 8.0, 250, 50),
}
STAGE_POWER = {1: 1.0, 2: 2.5, 3: 5.0}
STAGE_HEAT = {1: 1.0, 2: 2.0, 3: 3.2}
PASSIVE = {1: 3.0, 2: 4.0, 3: 5.0}
MASS = {1: 60.0, 2: 100.0, 3: 140.0}
AMBIENT, IGNITION, DROPOUT, HOT, TRIP, RESTART = 20.0, 250.0, 200.0, 850.0, 1000.0, 350.0
MAX_FINS = 16
BUFFER_TICKS = 200
MB_PER_RPM = 0.25
HU_PER_MB = 0.5


DYNAMO_PULSE, DYNAMO_SU, FE_PER_PULSE = 128.0, 2048.0, 2.0

ALLOY = 2 / 9
METAL = {
    "plate": 1.0, "create:andesite_casing": ALLOY, "create:brass_casing": 1.0, "create:copper_casing": 1.0, "create:shaft": ALLOY / 4,
    "create:cogwheel": ALLOY / 4, "create:precision_mechanism": (1 + 5 * (2 * ALLOY / 4 + 1 / 9)) / 0.8, "create:electron_tube": 1.0,
    "create:stressometer": 2.0, "resonant_brass_ingot": 1.0, "field_coil": 2.5, "field_bus": 1.0, "minecraft:iron_bars": 6 / 16,
    "create:andesite_funnel": ALLOY / 2, "minecraft:piston": 1.0, "create:mechanical_pump": 1.0,
}
BRIQUETTE = {"coal": 1.0, "cinder": 1.0, "redstone": 0.5}
CLAD = {**{k: 3 * v for k, v in BRIQUETTE.items()}, "copper": 1.0}
FUEL_RAW = {"crude": BRIQUETTE, "clad": CLAD,
            "resonant": {**{k: 2 * v for k, v in CLAD.items()}, "brass": 2.0, "sturdy": 1.0, "lava": 0.5}}


def metal(parts):
    return sum(METAL[k] * v for k, v in parts.items())


def vessel(n):
    out = {}
    casings = 9 * (n + 2) - n - 2

    def add(parts, k=1.0):
        for p, v in parts.items():
            out[p] = out.get(p, 0) + v * k

    add({"plate": 4, "create:andesite_casing": 1}, casings / 4)
    add({"plate": 5, "minecraft:iron_bars": 2, "field_coil": 1}, n)
    add({"create:cogwheel": 2, "create:shaft": 1, "plate": 4, "create:precision_mechanism": 1, "create:brass_casing": 1})
    add({"create:electron_tube": 2, "create:stressometer": 1, "resonant_brass_ingot": 2, "create:precision_mechanism": 1, "plate": 2,
         "create:brass_casing": 1})
    add({"create:andesite_funnel": 1, "plate": 4, "minecraft:piston": 1, "create:andesite_casing": 1})
    add({"plate": 5, "create:shaft": 2, "create:mechanical_pump": 1, "create:copper_casing": 1})
    add({"field_coil": 3, "resonant_brass_ingot": 2, "field_bus": 1, "plate": 2, "create:brass_casing": 1})
    return out


def clamp(v, a=0.0, b=1.0):
    return max(a, min(b, v))


def full(g, n):
    return GRADES[g][0] * STAGE_POWER[n]


def item(g):
    return GRADES[g][0] * STAGE_POWER[3] * GRADES[g][8]


def heat(g, n):
    return GRADES[g][1] * STAGE_HEAT[n]


class Core:
    def __init__(self, g, n, fins=0, rpm=0, circulators=0, t=AMBIENT):
        self.g, self.n, self.fins, self.flow = g, n, min(MAX_FINS, fins), circulators * rpm * MB_PER_RPM
        self.t, self.level, self.pool, self.buffer, self.state = t, 0.0, 0.0, 0.0, "OFF"
        self.items = self.water = self.made = self.wasted = self.sent = 0.0
        self.trips = self.full_ticks = 0
        self.peak = t

    def tick(self, demand, run=True):
        base, h, lo, up, down, decay, foul, warm, _, warm_item = GRADES[self.g]
        p, cap = full(self.g, self.n), full(self.g, self.n) * BUFFER_TICKS
        if self.state == "TRIPPED":
            self.level = 0
            self.t -= 1.25
            if self.t <= RESTART:
                self.state = "OFF"
        elif not run:
            self.state, self.level = "OFF", 0.0
        else:
            if self.state == "OFF":
                self.state = "RUNNING" if self.t >= IGNITION else "WARMING"
            if self.state == "WARMING" and self.t >= IGNITION:
                self.state = "RUNNING"
            if self.state == "RUNNING" and self.t < DROPOUT:
                self.state = "WARMING"
            if self.state == "STANDBY" and self.buffer < 0.4 * cap:
                self.state = "RUNNING" if self.t >= IGNITION else "WARMING"
        want = clamp((min(demand, p) + (0.7 * cap - self.buffer) / 200.0) / p)
        top = 1.0 - 0.4 * clamp((self.t - HOT) / (TRIP - HOT))
        target = clamp(max(lo, want), 0, top) if self.state == "RUNNING" else 0.0
        self.level += clamp(target - self.level, -down / 20, up / 20)
        made = self.level * p
        self.items += made / item(self.g)
        source = (1 - decay) * self.level * heat(self.g, self.n) + self.pool
        self.pool += (decay * self.level * heat(self.g, self.n) - self.pool) / 1200.0
        over = max(0.0, self.buffer + made - cap)
        self.buffer += made - over
        self.wasted += over
        source += over / p * heat(self.g, self.n) * 0.5
        self.full_ticks = self.full_ticks + 1 if over > 0 else 0
        if self.state == "RUNNING" and self.full_ticks > 100:
            self.state = "STANDBY"
        if self.state == "WARMING":
            source += MASS[self.n] * warm / 20
            self.items += 1 / (warm_item * 20)
        x = (self.t - AMBIENT) / 800.0
        used = self.flow * clamp((self.t - 500) / 200)
        self.water += used
        cool = PASSIVE[self.n] * x + self.fins * x * clamp((self.t - 400) / 200) + used * HU_PER_MB
        self.t += (source - cool) / MASS[self.n]
        self.peak = max(self.peak, self.t)
        if self.t >= TRIP and self.state != "TRIPPED":
            self.state, self.trips, self.items = "TRIPPED", self.trips + 1, self.items + 0.5
            self.level, self.pool = 0.0, self.pool * 0.2
        give = min(self.buffer, demand)
        self.buffer -= give
        self.made += made
        self.sent += give
        return give

    def run(self, seconds, demand, run=True):
        for _ in range(int(seconds * 20)):
            self.tick(demand, run)
        return self


COOLING = [("dry", 0, 0, 0), ("16 fins", 16, 0, 0), ("1 circulator, 64 RPM", 0, 64, 1), ("1 circulator, 256 RPM", 0, 256, 1),
           ("3 circulators, 256 RPM", 0, 256, 3)]
FIELDS = [
    ("Big, r 32, x1", "Big", 32, 1, 0),
    ("Large, r 48, x1", "Large", 48, 1, 0),
    ("Gigantic, r 64, x1", "Gigantic", 64, 1, 0),
    ("Large, r 96, x4, 16 matrices", "Large", 96, 4, 16),
    ("Gigantic, r 128, x5, 16 matrices", "Gigantic", 128, 5, 16),
    ("Gigantic, r 192, x12, 40 matrices", "Gigantic", 192, 12, 40),
    ("Gigantic, r 256, x20, 64 matrices", "Gigantic", 256, 20, 64),
]


def main():
    md = "--markdown" in sys.argv
    h = (lambda t: print("### " + t + "\n")) if md else (lambda t: print("== " + t))
    f = em.fmt

    h("Full output by fuel and stages (FE/t), and how long one fuel item lasts at full output")
    rows = [["fuel", "energy per item", "1 stage", "2 stages", "3 stages", "least level", "0 to 100 %", "decay heat"]]
    for g, v in GRADES.items():
        rows.append([g, f(item(g)) + " FE"] + ["%s (%.1f s)" % (f(full(g, n)), item(g) / full(g, n) / 20) for n in (1, 2, 3)]
                    + ["%d %%" % (v[2] * 100), "%.0f s" % (1 / v[3]), "%d %%" % (v[5] * 100)])
    em.table(rows, md)

    h("Temperature after 40 minutes at full demand (degrees), or the trips on the way")
    rows = [["fuel and stages"] + [c[0] for c in COOLING]]
    steady = {}
    for g in GRADES:
        for n in (1, 2, 3):
            row = ["%s, %d" % (g, n)]
            for name, fins, rpm, k in COOLING:
                c = Core(g, n, fins, rpm, k).run(2400, full(g, n))
                steady[g, n, name] = c
                row.append("%d trips" % c.trips if c.trips else "%.0f, %.0f %%" % (c.t, c.level * 100))
            rows.append(row)
    em.table(rows, md)

    h("What a field needs (the smallest reactor that holds it at 80 % load or less; the field's own store covers its peaks)")
    rows = [["field", "holds at FE/t", "peak FE/t", "reactors", "load", "fuel items per hour", "coal for the same FE per hour"]]
    picked = {}
    for name, cls, r, s, m in FIELDS:
        u = em.upkeep(em.dome(r), em.factor(cls, s, m))
        pk = em.peak(cls, u)
        kinds = [(full(g, n), g, n) for g in GRADES for n in (1, 2, 3)]
        fit = sorted(k for k in kinds if k[0] >= u / 0.8)
        p, g, n = fit[0] if fit else (full("resonant", 3), "resonant", 3)
        count = 1 if fit else -int(-(u / 0.8) // p)
        picked[name] = (count, g, n, u / item(g) * 72000)
        rows.append([name, f(u), f(pk), "%d x %s, %d" % (count, g, n), "%.0f %%" % (100 * u / p / count),
                     "%.1f" % picked[name][3], f(u * 72000 / em.COAL_FE)])
    em.table(rows, md)

    h("Cold start and loss of coolant")
    rows = [["case", "result"]]
    starts = {}
    for g in GRADES:
        for n in (1, 3):
            c = Core(g, n, 0, 256, 3)
            t = 0
            while c.sent < full(g, n) * 20 and t < 20000:
                c.tick(full(g, n))
                t += 1
            starts[g, n] = t / 20
            rows.append(["%s, %d: one full-output second delivered after" % (g, n), "%.0f s, %.2f items" % (t / 20, c.items)])
    loss = {}
    for g in GRADES:
        c = Core(g, 3, 0, 256, 3).run(600, full(g, 3))
        t0, c.flow, t = c.t, 0.0, 0
        while c.trips == 0 and t < 6000:
            c.tick(full(g, 3))
            t += 1
        loss[g] = t / 20 if c.trips else None
        rows.append(["%s, 3: coolant lost at full output (%.0f degrees)" % (g, t0),
                     "trips after %.0f s" % loss[g] if loss[g] else "%.0f degrees, %.0f %% after 5 minutes" % (c.t, c.level * 100)])
        c = Core(g, 3, 0, 256, 3).run(600, full(g, 3))
        c.flow, c.peak = 0.0, 0.0
        c.run(300, 0, run=False)
        loss[g, "scram"] = c.peak
        rows.append(["%s, 3: coolant lost and scrammed at once" % g, "peaks at %.0f degrees" % c.peak])
    em.table(rows, md)

    h("Against Field Dynamos built from the same metal (a dynamo gives Pulse, not FE; 2 FE per Pulse is what an Emergency Cell charges)")
    dynamo = metal({"create:shaft": 2, "field_coil": 2, "create:andesite_casing": 1})
    rows = [["reactor", "metal, ingots", "FE/t: crude, clad, resonant", "dynamos for that metal", "their Pulse/t at 256 RPM", "worth in FE/t", "stress they need"]]
    ratio = {}
    for n in (1, 2, 3):
        m = metal(vessel(n))
        k = m / dynamo
        ratio[n] = full("crude", n) / (k * DYNAMO_PULSE * FE_PER_PULSE)
        rows.append(["%d stage%s, injector, coupling, circulator" % (n, "" if n == 1 else "s"), "%.0f" % m,
                     ", ".join(f(full(g, n)) for g in GRADES), "%.0f" % k, f(k * DYNAMO_PULSE), f(k * DYNAMO_PULSE * FE_PER_PULSE), f(k * DYNAMO_SU) + " SU"])
    em.table(rows, md)

    h("What the fuel costs per hour (raw materials)")
    rows = [["field", "fuel", "items", "coal", "cinder flour", "redstone", "copper", "resonant brass", "sturdy sheets", "lava, buckets"]]
    for name, (count, g, n, per_hour) in picked.items():
        raw = {k: v * per_hour for k, v in FUEL_RAW[g].items()}
        rows.append([name, g, "%.1f" % per_hour] + ["%.0f" % raw.get(k, 0) if raw.get(k, 0) >= 10 or not raw.get(k) else "%.1f" % raw[k]
                                                   for k in ("coal", "cinder", "redstone", "copper", "brass", "sturdy", "lava")])
    em.table(rows, md)

    h("What a failure costs")
    rows = [["fuel, 3 stages", "warning before the trip", "lost fuel", "worth", "no output for", "buffer covers", "full output again after"]]
    down = {}
    for g in GRADES:
        c = Core(g, 3, 0, 256, 3).run(600, full(g, 3))
        c.flow, c.state, c.level, c.pool = 0.0, "TRIPPED", 0.0, c.pool * 0.2
        c.t, flow, t = TRIP, 3 * 256 * MB_PER_RPM, 0
        c.flow = flow
        stopped = None
        while (stopped is None or c.level < 0.99) and t < 20000:
            c.tick(full(g, 3))
            t += 1
            if stopped is None and c.state not in ("TRIPPED",) and c.level > 0:
                stopped = t / 20
        down[g] = (stopped, t / 20)
        rows.append([g, "%.0f s" % loss[g] if loss[g] else "never trips", "half an item on average", f(item(g) / 2) + " FE",
                     "%.0f s" % stopped, "%.0f s at full demand" % (0.7 * BUFFER_TICKS / 20), "%.0f s" % (t / 20)])
    em.table(rows, md)
    print("After three trips within ten minutes of running, a player has to reset the console. No block is harmed by a trip."
          if not md else "After three trips within ten minutes of running, a player has to reset the console. No block is harmed by a trip.\n")

    h("Target checks")
    checks = [
        ("R1 the largest Gigantic needs more than one and at most six of the largest reactors",
         1 < picked[FIELDS[-1][0]][0] <= 6, str(picked[FIELDS[-1][0]][0])),
        ("R2 a one-stage crude reactor runs dry without tripping", steady["crude", 1, "dry"].trips == 0,
         "%.0f degrees" % steady["crude", 1, "dry"].t),
        ("R3 no three-stage reactor above crude holds full output dry",
         all(steady[g, 3, "dry"].trips > 0 or steady[g, 3, "dry"].level < 0.9 for g in ("clad", "resonant")), ""),
        ("R4 three circulators hold every reactor below the derating temperature at full output",
         all(c.t < HOT and not c.trips and c.level > 0.99 for (g, n, k), c in steady.items() if k.startswith("3 circ")), ""),
        ("R5 a cold start gives power within two minutes", all(v <= 120 for v in starts.values()),
         "%.0f s" % max(starts.values())),
        ("R6 losing the coolant leaves at least 15 s before a trip", all(v is None or v >= 15 for k, v in loss.items()
                                                                        if isinstance(k, str)), ""),
        ("R7 a scram in time never trips, even without coolant", all(loss[g, "scram"] < TRIP for g in GRADES), ""),
        ("R9 even the poorest reactor beats dynamos of the same metal at least five times", all(v >= 5 for v in ratio.values()),
         "%.0f times" % min(ratio.values())),
        ("R10 a trip costs less than two minutes of output", all(v[1] <= 120 for v in down.values()), "%.0f s" % max(v[1] for v in down.values())),
        ("R8 every field above needs at most one fuel item every 2 s", all(v[3] <= 1800 for v in picked.values()), ""),
    ]
    em.table([["check", "result", "value"]] + [[n, "PASS" if r else "FAIL", v] for n, r, v in checks], md)
    return 0 if all(r for _, r, _ in checks) else 1


if __name__ == "__main__":
    sys.exit(main())
