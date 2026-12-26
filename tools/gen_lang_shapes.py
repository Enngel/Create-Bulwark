import json
import os
import sys

if "--force" not in sys.argv:
    sys.exit("gen_lang_shapes.py writes shipped files that have since been edited by hand (standalone build, 0.11.0-sa.3). "
             "See docs/maintainer/generators.md: run it with --force into a scratch folder and compare first.")
sys.argv = [a for a in sys.argv if a != "--force"]

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from shapes_roster import TYPES, COVERAGE_TEXT, NS, PERKS

UI = {
    "block.create_bulwark.shape_lens": ("Shape Lens", "Lente de forma"),
    "create_bulwark.module.shape_lens": ("Shape Lens", "Lente de forma"),
    "item.create_bulwark.shape_card": ("Shape Card", "Tarjeta de forma"),
    "item.create_bulwark.shape_card.blank": ("Blank Shape Card", "Tarjeta de forma en blanco"),
    "item.create_bulwark.shape_card.named": ("Shape Card: %s", "Tarjeta de forma: %s"),
    "item.create_bulwark.shape_card.blank_hint": ("Craft it with an item to print a shield type",
                                                  "Craftéala con un objeto para imprimir un tipo de escudo"),
    "create_bulwark.shape.unknown": ("Unknown shield type on this server", "Tipo de escudo desconocido en este servidor"),
    "create_bulwark.shape.coverage": ("Protects: %s", "Protege: %s"),
    "create_bulwark.shape.hold_shift": ("Hold Shift for the numbers", "Mantén Mayús para ver las cifras"),
    "create_bulwark.shape.mod.integrity": ("Integrity x%s", "Integridad x%s"),
    "create_bulwark.shape.mod.regen": ("Regeneration x%s", "Regeneración x%s"),
    "create_bulwark.shape.mod.sustain": ("Upkeep (FE) x%s", "Mantenimiento (FE) x%s"),
    "create_bulwark.shape.mod.heat": ("Coil heat x%s", "Calor de bobinas x%s"),
    "create_bulwark.shape.mod.spool": ("Cold start time x%s", "Tiempo de arranque en frío x%s"),
    "create_bulwark.shape.mod.resist": ("%s damage x%s", "Daño %s x%s"),
    "create_bulwark.shape.mod.weak_zone": ("Weak spot: %s takes x%s", "Punto débil: %s recibe x%s"),
    "create_bulwark.shape.mod.porous": ("Projectiles dealing %s or less pass through",
                                        "Los proyectiles de %s de daño o menos lo atraviesan"),
    "create_bulwark.shape.mod.reflect": ("Throws blocked shots back, paying Pulse for each (more for heavy shots and every time the same shot returns); without enough Pulse the shot detonates or stops at the shield",
                                         "Devuelve los disparos bloqueados pagando pulso por cada uno (más por los pesados y cada vez que vuelve el mismo disparo); sin pulso suficiente, el disparo detona o se detiene en el escudo"),
    "create_bulwark.shape.mod.layers": ("Second shell keeps %s of the integrity", "La segunda capa conserva el %s de la integridad"),
    "create_bulwark.shape.mod.max_radius": ("Radius %s blocks at most", "Radio de %s bloques como mucho"),
    "create_bulwark.shape.goggles_type": ("Shield type: %s", "Tipo de escudo: %s"),
    "create_bulwark.shape.disabled": ("Disabled for now: works as %s", "Desactivado por ahora: funciona como %s"),
    "create_bulwark.shape.perk": ("Perk: %s", "Ventaja: %s"),
    "create_bulwark.shape.goggles_coverage": ("Ship covered: %s", "Nave cubierta: %s"),
    "create_bulwark.shape.lens_empty": ("No shield type: right-click to choose one", "Sin tipo de escudo: clic derecho para elegir uno"),
    "create_bulwark.shape.lens_hint": ("Right-click: next type · Sneak: previous / eject card · Wrench: turn the lens",
                                       "Clic derecho: siguiente tipo · Agachado: anterior / sacar tarjeta · Llave: girar la lente"),
    "create_bulwark.shape.lens_set": ("Shield type: %s", "Tipo de escudo: %s"),
    "create_bulwark.shape.lens_cleared": ("Shield type removed: the generator's own shield", "Tipo de escudo quitado: el escudo propio del generador"),
    "create_bulwark.shape.lens_aim": ("Shape Lens aims %s", "La Lente de forma apunta al %s"),
    "create_bulwark.shape.goggles_size": ("Size: x%s (upkeep follows the area)", "Tamaño: x%s (el coste sigue al área)"),
    "create_bulwark.direction.north": ("north", "norte"),
    "create_bulwark.direction.south": ("south", "sur"),
    "create_bulwark.direction.east": ("east", "este"),
    "create_bulwark.direction.west": ("west", "oeste"),
    "create_bulwark.direction.up": ("up", "cielo"),
    "create_bulwark.direction.down": ("down", "suelo"),
    "create_bulwark.shape.inactive_here": ("This shield type does not work here: the generator uses its own shield",
                                           "Este tipo de escudo no funciona aquí: el generador usa su escudo propio"),
    "create_bulwark.shape.only_ground": ("Ground only", "Solo en tierra"),
    "create_bulwark.shape.only_ship": ("Ships only", "Solo en naves"),
    "create_bulwark.zone.rim": ("the rim", "el borde"),
    "create_bulwark.zone.cap_end": ("the round ends", "los extremos"),
    "create_bulwark.zone.corner": ("the corners", "las esquinas"),
    "create_bulwark.zone.edge": ("the edges", "los bordes"),
    "create_bulwark.zone.body": ("the body", "el cuerpo"),
}
DAMAGE = {"kinetic": ("Kinetic", "cinético"), "explosive": ("Explosive", "explosivo"), "piercing": ("Piercing", "perforante"),
          "thermal": ("Thermal", "térmico"), "energy": ("Energy", "de energía"), "shrapnel": ("Shrapnel", "de metralla"),
          "impact": ("Impact", "de impacto"), "environmental": ("Environmental", "ambiental"), "arcane": ("Arcane", "arcano"),
          "fluid": ("Fluid", "de fluido")}


def main():
    en, es = {}, {}
    for k, (e, s) in UI.items():
        en[k], es[k] = e, s
    for k, (e, s) in DAMAGE.items():
        en["create_bulwark.damage_type." + k], es["create_bulwark.damage_type." + k] = e, s
    for k, (e, s) in COVERAGE_TEXT.items():
        en["create_bulwark.coverage." + k], es["create_bulwark.coverage." + k] = e, s
    for t in TYPES:
        key = "shield_type.%s.%s" % (NS, t["id"])
        en[key], en[key + ".pros"], en[key + ".cons"] = t["en"]
        es[key], es[key + ".pros"], es[key + ".cons"] = t["es"]
    for pid, p in PERKS.items():
        key = "perk.%s.%s" % (NS, pid)
        en[key], en[key + ".desc"] = p["en"]
        es[key], es[key + ".desc"] = p["es"]
    out = os.path.join(HERE, "lang", "shapes.json")
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        json.dump({"en_us": en, "es_es": es}, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print("wrote %s (%d keys)" % (out, len(en)))


if __name__ == "__main__":
    main()
