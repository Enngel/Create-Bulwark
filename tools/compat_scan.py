import io
import json
import os
import re
import struct
import sys
import zipfile

MODS, PROFILES, OUT, BASE = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4]

ENTITY = "net/minecraft/world/entity/Entity"
LIVING = "net/minecraft/world/entity/LivingEntity"
PROJECTILE = "net/minecraft/world/entity/projectile/Projectile"
WEAPONISH = re.compile(r"(Projectile|Bullet|Missile|Rocket|Bomb|Grenade|Shell|Shot|Torpedo|Beam|Laser|Ray|Bolt|Spear|Dart|"
                       r"Arrow|Fireball|Flame|Plasma|Slug|Shrapnel|Charge|Orb|Spit|Javelin|Harpoon|Lightning|Tesla|Blast|"
                       r"Strike|Mine|Nuke|Explosive|Cannon|Pellet|Round|Thrown|Throwable|Boulder|Ball)", re.I)
NOT_WEAPON = re.compile(r"(Renderer|Model|Layer|Packet|Payload|Message|Handler|Event|Mixin|Client|Screen|Menu|Item\b|ItemEntity|"
                        r"Display|Marker|Seat|Camera|Boat|Minecart|Contraption|Particle)", re.I)
BEAMISH = re.compile(r"(Beam|Laser|Ray(?!Trace)|Lightning|Tesla|Hitscan)", re.I)

SKIP_JARS = re.compile(r"^(AdLods|ferritecore|modernfix|lithium|sodium|iris|ImmediatelyFast|kotlinforforge|rhino|architectury|"
                       r"forgified-fabric-api|cloth-config|yet_another_config|fancymenu|konkrete|spark|jei|Jade|xaero)", re.I)


def parse_class(data):
    if len(data) < 10 or data[:4] != b"\xca\xfe\xba\xbe":
        return None
    count = struct.unpack(">H", data[8:10])[0]
    pos, cp, i = 10, [None] * count, 1
    while i < count:
        tag = data[pos]
        if tag == 1:
            n = struct.unpack(">H", data[pos + 1:pos + 3])[0]
            cp[i] = ("u", data[pos + 3:pos + 3 + n].decode("utf-8", "replace"))
            pos += 3 + n
        elif tag in (3, 4):
            pos += 5
        elif tag in (5, 6):
            pos += 9
            i += 1
        elif tag == 7:
            cp[i] = ("c", struct.unpack(">H", data[pos + 1:pos + 3])[0])
            pos += 3
        elif tag in (8, 16, 19, 20):
            pos += 3
        elif tag in (9, 10, 11, 12, 17, 18):
            pos += 5
        elif tag == 15:
            pos += 4
        else:
            return None
        i += 1
    access, this, sup, nif = struct.unpack(">HHHH", data[pos:pos + 8])
    pos += 8
    ifs = [struct.unpack(">H", data[pos + 2 * k:pos + 2 * k + 2])[0] for k in range(nif)]

    def cname(idx):
        if not idx or cp[idx] is None:
            return None
        return cp[cp[idx][1]][1]

    strings = {e[1] for e in cp if e and e[0] == "u"}
    return cname(this), cname(sup), [cname(k) for k in ifs], strings, bool(access & 0x0400)


def jars(path):
    for name in sorted(os.listdir(path)):
        if not name.endswith(".jar"):
            continue
        try:
            z = zipfile.ZipFile(os.path.join(path, name))
        except Exception:
            continue
        yield name, z
        for inner in z.namelist():
            if inner.startswith("META-INF/jarjar/") and inner.endswith(".jar"):
                try:
                    yield name + " > " + inner.rsplit("/", 1)[-1], zipfile.ZipFile(io.BytesIO(z.read(inner)))
                except Exception:
                    pass


supers, owner, flags = {}, {}, {}
with zipfile.ZipFile(BASE) as zb:
    for n in zb.namelist():
        if n.startswith("net/minecraft/") and n.endswith(".class"):
            r = parse_class(zb.read(n))
            if r and r[0]:
                supers[r[0]] = r[1]
for label, z in jars(MODS):
    for n in z.namelist():
        if not n.endswith(".class") or n.startswith("META-INF/"):
            continue
        try:
            r = parse_class(z.read(n))
        except Exception:
            r = None
        if not r or not r[0]:
            continue
        this, sup, ifs, strings, abstract = r
        supers.setdefault(this, sup)
        owner.setdefault(this, label)
        flags[this] = (abstract, any("ProjectileUtil" in s or "getEntityHitResult" in s for s in strings),
                       any(s in ("hurt", "hurtServer") for s in strings))


def chain(c):
    out, seen = [], set()
    while c and c not in seen:
        seen.add(c)
        out.append(c)
        c = supers.get(c)
    return out


profiles = set()
for f in os.listdir(PROFILES):
    if f.endswith(".json"):
        for p in json.load(open(os.path.join(PROFILES, f), encoding="utf-8"))["profiles"]:
            if "class" in p["match"]:
                profiles.add(p["match"]["class"].replace(".", "/"))

risk, unprofiled, beams = [], [], []
for c, label in owner.items():
    if SKIP_JARS.match(label) or c.startswith("net/minecraft/"):
        continue
    ch = chain(c)
    if ENTITY not in ch or LIVING in ch:
        continue
    simple = c.rsplit("/", 1)[-1]
    abstract, raycast, hurts = flags.get(c, (False, False, False))
    covered = any(k in profiles for k in ch)
    row = (label.split(" > ")[0], c.replace("/", "."), " < ".join(x.rsplit("/", 1)[-1] for x in ch[1:5]), abstract, raycast, hurts, covered)
    if PROJECTILE in ch:
        if not covered and WEAPONISH.search(simple):
            unprofiled.append(row)
    elif WEAPONISH.search(simple) and not NOT_WEAPON.search(simple):
        (beams if BEAMISH.search(simple) else risk).append(row)


def table(rows, title, note):
    s = ["## %s (%d)" % (title, len(rows)), "", note, "", "| Mod jar | Class | Parents | Abstract | Ray trace | hurt() | Profile |",
         "|---|---|---|---|---|---|---|"]
    for r in sorted(rows):
        s.append("| %s | `%s` | %s | %s | %s | %s | %s |" % (r[0], r[1], r[2], "yes" if r[3] else "", "yes" if r[4] else "",
                                                          "yes" if r[5] else "", "yes" if r[6] else ""))
    return "\n".join(s) + "\n\n"


os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8", newline="\n") as f:
    f.write("# Compatibility scan (generated by tools/compat_scan.py)\n\n%d classes read from %s.\n\n" % (len(owner), MODS))
    f.write(table(risk, "Pass-through risk: weapon-like entities that do not extend Projectile",
                  "Shield Generators does not stop these unless Bulwark adds them to its non-Projectile path."))
    f.write(table(beams, "Beams / hitscan candidates", "Damage by ray trace or area: needs a mod-specific hook."))
    f.write(table(unprofiled, "Projectiles without a Bulwark profile", "Stopped by the base mod; Bulwark uses its default damage."))
print("classes", len(owner), "risk", len(risk), "beams", len(beams), "unprofiled", len(unprofiled))
