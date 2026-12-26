NS = "create_bulwark"

TYPES = [
    dict(id="dome", order=1, ground="dome", ship="dome", coverage="no_underside",
         mods=dict(), resist={}, weak=("rim", 1.25), style="deflector_screen", deflect_angle=82,
         perks=[dict(id="rim_bracing", cost=1.0, zone={"rim": 0.8}, ability="hit_cap", params=dict(cap=0.08)),
                dict(id="blast_skirt", cost=1.0, resist={"explosive": 0.7, "shrapnel": 0.8, "kinetic": 1.1},
                     ability="deep_skirt", params=dict(depth=3)),
                dict(id="sentry_light", cost=1.0, resist={"energy": 1.15}, ability="sentry", params=dict(range=12, upkeep=40)),
                dict(id="hearth", cost=1.0, resist={"piercing": 1.15}, ability="hearth", params=dict(calm=10, pulse=60, heal=1)),
                dict(id="second_dawn", cost=1.0, resist={"kinetic": 1.1}, ability="second_dawn",
                     params=dict(share=0.5, cooldown=600, reserve=0.25))],
         en=("Dome", "The standard: top and sides, average cost",
             "Open underneath (tunnels, mines, shots from below); the rim takes x1.25"),
         es=("Cúpula", "La estándar: cubre arriba y los lados, coste medio",
             "Abierta por debajo (túneles, minas, disparos desde abajo); el borde recibe x1,25")),
    dict(id="bubble", order=2, ground="sphere", ship="sphere", coverage="full",
         mods=dict(integrity=1.05), resist={}, weak=None, style="glass_bubble",
         perks=[dict(id="rebound", cost=1.0, resist={"thermal": 1.5, "energy": 1.3}),
                dict(id="thermal_lining", cost=1.0, resist={"thermal": 0.6, "energy": 0.8, "explosive": 1.15}, ability="cool_hits"),
                dict(id="elastic_shell", cost=0.5, resist={"piercing": 1.2}, ability="elastic", params=dict(share=0.5, seconds=6)),
                dict(id="resonant_memory", cost=1.0, ability="memory", params=dict(step=0.07, max=0.42, window=10, first=1.1)),
                dict(id="feather_field", cost=1.0, resist={"impact": 1.25}, ability="feather", params=dict(pulse=40))],
         en=("Bubble", "Full cover from every side, no weak spot; Rebound: while it has Pulse it throws blocked shots back",
             "The biggest shell: the most expensive to keep up; Rebound makes it weak to lasers and energy (x1.5 / x1.3) and every thrown-back shot costs Pulse"),
         es=("Burbuja", "Cobertura total por todos los lados, sin punto débil; Rebote: con Pulso devuelve los disparos bloqueados",
             "La capa más grande: la más cara de mantener; Rebote la hace débil a láseres y energía (x1,5 / x1,3) y cada disparo devuelto cuesta Pulso")),
    dict(id="hull_skin", order=3, ground="none", ship="hull", coverage="full", shape=dict(pad=0),
         mods=dict(integrity=0.85, sustain=0.5, spool=0.8), resist={"explosive": 1.25}, weak=None, style="deflector_screen",
         perks=[dict(id="blast_baffles", cost=1.0, resist={"explosive": 0.7, "kinetic": 1.1, "piercing": 1.1},
                     ability="chain_blast", params=dict(share=0.5, window=2)),
                dict(id="ram_plating", cost=1.0, resist={"kinetic": 0.7, "impact": 0.7, "thermal": 1.2},
                     ability="ram_energy", params=dict(fe_share=0.5, brace=0.75, hold=6, knock=5)),
                dict(id="slipstream", cost=1.0, ability="slipstream", params={"max": 0.4, "from": 4, "full": 20, "still": 1.1}),
                dict(id="dock_crew", cost=2.0, ability="dock", params=dict(boost=2, wait=5, moving=0.75)),
                dict(id="silent_running", cost=1.0, resist={"explosive": 1.15}, ability="silent",
                     params=dict(reveal=10, upkeep=40, notice=0.5))],
         en=("Hull Skin", "Hugs the ship's hull: cheap and quick to raise",
             "Weaker (x0.85); close explosions splash through (x1.25 explosive). Ships only"),
         es=("Piel de casco", "Se ciñe al casco de la nave: barata y rápida de levantar",
             "Más débil (x0,85); las explosiones cercanas salpican dentro (x1,25 explosivo). Solo en naves")),
    dict(id="bastion_wall", order=4, ground="wall", ship="none", coverage="plane",
         mods=dict(integrity=1.6, heat=0.9), resist={"piercing": 0.75, "kinetic": 0.85}, weak=("edge", 1.3),
         style="riveted_bulkhead",
         en=("Bastion Wall", "A tall flat wall where the lens points: very strong and very cheap",
             "One side only: anything from the flanks, behind or above goes around it; edges take x1.3. Ground only (it needs a fixed footing)"),
         es=("Muro bastión", "Un muro alto y plano hacia donde apunta la lente: muy fuerte y muy barato",
             "Solo un lado: lo que llega por los flancos, por detrás o desde arriba lo rodea; los bordes reciben x1,3")),
    dict(id="lance", order=5, ground="cone", ship="cone", coverage="front", shape=dict(cap_angle=35),
         mods=dict(integrity=1.8, regen=1.2, heat=1.2), resist={"kinetic": 0.85}, weak=("rim", 1.3), style="kinetic_barrier", deflect_angle=65,
         en=("Lance", "A pointed shield spear where the lens points: its slope deflects shots, strongest per block",
             "Only the front: the rear and sides are open; runs hot (x1.2); rim takes x1.3"),
         es=("Lanza", "Una punta de escudo hacia donde apunta la lente: su inclinación desvía disparos, la más fuerte por bloque",
             "Solo el frente: la popa y los lados quedan abiertos; se calienta (x1,2); el borde recibe x1,3")),
    dict(id="capsule", order=6, ground="capsule", ship="capsule", coverage="full",
         mods=dict(integrity=1.1, regen=1.1), resist={}, weak=("cap_end", 1.3), style="riveted_bulkhead",
         en=("Capsule", "Full cover for long ships with much less shell than a bubble",
             "The round ends take x1.3: fire along the ship's length hurts"),
         es=("Cápsula", "Cobertura total para naves largas con mucha menos capa que una burbuja",
             "Los extremos redondos reciben x1,3: el fuego a lo largo de la nave hace daño")),
    dict(id="aegis_umbrella", order=7, ground="cap", ship="cap", coverage="top", shape=dict(cap_angle=70, aim="up"),
         mods=dict(regen=1.3, sustain=0.8), resist={"explosive": 0.7, "shrapnel": 0.8}, weak=("rim", 1.25),
         style="deflector_screen",
         en=("Aegis Umbrella", "A roof that always faces the sky, against artillery and air raids: shrugs off explosions, regenerates fast",
             "Sides and underneath are open to direct fire"),
         es=("Paraguas égida", "Un techo siempre hacia el cielo, contra artillería y ataques aéreos: aguanta explosiones y se regenera rápido",
             "Los lados y la parte de abajo quedan abiertos al fuego directo")),
    dict(id="ring_barrier", order=8, ground="band", ship="none", coverage="perimeter", shape=dict(height=0.6),
         mods=dict(integrity=1.25, sustain=0.85), resist={"kinetic": 0.85}, weak=("rim", 1.25), style="riveted_bulkhead",
         en=("Ring Barrier", "A tall ring around the base: cheap all-round cover against ground assault and direct fire",
             "Open on top and underneath: mortars, bombs and aircraft come straight in. Ground only"),
         es=("Barrera anular", "Un anillo alto alrededor de la base: protección barata contra asaltos y fuego directo",
             "Abierta por arriba y por abajo: morteros, bombas y aeronaves entran directos. Solo en tierra")),
    dict(id="layered_shell", order=9, ground="dome", ship="sphere", coverage="full", shape=dict(inner=0.85),
         mods=dict(integrity=1.25, heat=1.3, spool=1.5), resist={}, weak=None, layers=0.3, style="kinetic_barrier",
         en=("Layered Shell", "Two shells: when the outer one breaks, the inner one carries on with 30 % of the integrity",
             "Two shells cost double to keep up; runs hot (x1.3); slow to start (x1.5)"),
         es=("Capa doble", "Dos capas: cuando cae la exterior, la interior sigue con el 30 % de la integridad",
             "Dos capas cuestan el doble de mantener; se calienta (x1,3); arranca despacio (x1,5)")),
    dict(id="mirror_shell", order=10, ground="sphere", ship="sphere", coverage="full",
         mods=dict(sustain=1.1, heat=1.1), resist={"thermal": 1.5, "energy": 1.3}, weak=None, reflect=1.0,
         style="glass_bubble",
         en=("Mirror Shell", "Throws blocked shots straight back at whoever fired them",
             "Each thrown-back shot costs x1.3 integrity; lasers and energy melt it (x1.5 / x1.3)"),
         es=("Capa espejo", "Devuelve los disparos bloqueados a quien los disparó",
             "Cada disparo devuelto cuesta x1,3 de integridad; láseres y energía la funden (x1,5 / x1,3)")),
    dict(id="lattice_cage", order=11, ground="rounded_box", ship="rounded_box", coverage="full",
         mods=dict(integrity=1.15), resist={"kinetic": 1.15}, weak=("corner", 1.4), style="riveted_bulkhead",
         en=("Lattice Cage", "A tight box for boxy builds: less shell than a dome or bubble",
             "Flat faces don't deflect (x1.15 kinetic) and the corners take x1.4"),
         es=("Jaula reticular", "Una caja ajustada para construcciones cuadradas: menos capa que una cúpula o burbuja",
             "Las caras planas no desvían (x1,15 cinético) y las esquinas reciben x1,4")),
    dict(id="mesh_net", order=12, ground="dome", ship="sphere", coverage="full",
         mods=dict(integrity=0.75, sustain=0.7, heat=0.6), resist={"explosive": 0.8}, weak=None, porous=12,
         style="kinetic_barrier",
         en=("Mesh Net", "Very cheap and cool-running; stops shells and explosions",
             "Light projectiles (12 damage or less: arrows, bullets) pass straight through"),
         es=("Red de malla", "Muy barata y fría; detiene proyectiles pesados y explosiones",
             "Los proyectiles ligeros (12 de daño o menos: flechas, balas) pasan sin más")),
    dict(id="point_bulwark", order=13, ground="sphere", ship="sphere", coverage="local", shape=dict(max_radius=3),
         mods=dict(integrity=0.5, regen=2.0, sustain=1.0, spool=0.6), resist={}, weak=None, style="glass_bubble",
         en=("Point Bulwark", "A small bubble (radius 3 or less) around one turret or cockpit: regenerates x2, almost free",
             "Protects only what is right next to the generator; half the integrity"),
         es=("Baluarte puntual", "Una burbuja pequeña (radio 3 como mucho) alrededor de una torreta o cabina: se regenera x2, casi gratis",
             "Solo protege lo que está junto al generador; la mitad de integridad")),
]

DISABLED = {
    "bastion_wall": "dome", "lance": "dome", "aegis_umbrella": "dome", "ring_barrier": "dome",
    "layered_shell": "dome", "mesh_net": "dome",
    "capsule": "bubble", "mirror_shell": "bubble", "lattice_cage": "bubble", "point_bulwark": "bubble",
}


def enabled(t):
    return t["id"] not in DISABLED


PERKS = {
    "rebound": dict(en=("Rebound", "Blocked shots fly back at whoever fired them. Each one costs Pulse, heavy shots more. Lasers hit x1.5 and energy x1.3."),
        es=("Rebote", "Los disparos bloqueados vuelven a quien los disparó. Cada uno cuesta Pulso, más los pesados. Los láseres pegan x1,5 y la energía x1,3.")),
    "rim_bracing": dict(en=("Rim Bracing", "One hit on the rim can't take more than 8% of the shield, and rim hits cost x0.8. Each softened hit costs Pulse."),
        es=("Refuerzo de borde", "Un impacto en el borde no puede quitar más del 8 % del escudo, y los del borde cuestan x0,8. Cada impacto suavizado cuesta Pulso.")),
    "blast_skirt": dict(en=("Blast Skirt", "Explosions outside can't dig under the edge: the ground is safe 3 blocks down. Blasts cost x0.7 and shrapnel x0.8, paid in Pulse. Solid shots hit x1.1."),
        es=("Faldón antiexplosión", "Las explosiones de fuera no pueden excavar bajo el borde: el suelo está a salvo 3 bloques hacia abajo. Las explosiones cuestan x0,7 y la metralla x0,8, a cambio de Pulso. Los proyectiles sólidos pegan x1,1.")),
    "sentry_light": dict(en=("Sentry Light", "Monsters within 12 blocks glow through walls, and so do strangers who get inside. Uses Pulse only while it lights someone. Energy hits x1.15."),
        es=("Luz centinela", "Los monstruos a menos de 12 bloques brillan a través de las paredes, y también los extraños que entren. Solo gasta Pulso mientras ilumina a alguien. La energía pega x1,15.")),
    "hearth": dict(en=("Hearth", "After 10 seconds without a hit, it slowly heals your side, its pets and villagers inside. Each half heart costs Pulse. Piercing shots hit x1.15."),
        es=("Hogar", "Tras 10 segundos sin impactos, cura poco a poco a tu bando, sus mascotas y los aldeanos de dentro. Cada medio corazón cuesta Pulso. Los proyectiles perforantes pegan x1,15.")),
    "second_dawn": dict(en=("Second Dawn", "After a collapse the shield returns in half the time. Needs a quarter of the Pulse store and works once every 10 minutes. Solid shots hit x1.1."),
        es=("Segundo amanecer", "Tras un colapso el escudo vuelve en la mitad de tiempo. Necesita un cuarto del depósito de Pulso y funciona una vez cada 10 minutos. Los proyectiles sólidos pegan x1,1.")),
    "thermal_lining": dict(en=("Thermal Lining", "Lasers cost x0.6 and energy x0.8, and those hits don't heat the coils. Each softened hit costs Pulse. Explosions hit x1.15."),
        es=("Forro térmico", "Los láseres cuestan x0,6 y la energía x0,8, y esos impactos no calientan las bobinas. Cada impacto suavizado cuesta Pulso. Las explosiones pegan x1,15.")),
    "elastic_shell": dict(en=("Elastic Shell", "Half of each hit is paid over the next 6 seconds, so the shield can recover in between. The debt is always paid, even if it brings the shield down. Costs Pulse. Piercing shots hit x1.2."),
        es=("Capa elástica", "La mitad de cada impacto se paga durante los 6 segundos siguientes, para que el escudo pueda recuperarse entretanto. La deuda siempre se paga, aunque tumbe el escudo. Cuesta Pulso. Los proyectiles perforantes pegan x1,2.")),
    "resonant_memory": dict(en=("Resonant Memory", "Each repeated hit of the same kind costs 7% less, down to 42% less. A new kind of attack costs x1.1 and starts over. It forgets after 10 seconds. Costs Pulse."),
        es=("Memoria resonante", "Cada impacto repetido del mismo tipo cuesta un 7 % menos, hasta un 42 % menos. Un tipo de ataque nuevo cuesta x1,1 y empieza de cero. Lo olvida a los 10 segundos. Cuesta Pulso.")),
    "feather_field": dict(en=("Feather Field", "Your side, its pets and villagers take no fall damage inside. Each landing costs Pulse for its height. Collisions hit x1.25."),
        es=("Campo pluma", "Tu bando, sus mascotas y los aldeanos no reciben daño por caída dentro. Cada aterrizaje cuesta Pulso según la altura. Los choques pegan x1,25.")),
    "blast_baffles": dict(en=("Blast Baffles", "A blast within 2 seconds of the last one costs half, and every blast costs x0.7. Each softened hit costs Pulse. Solid and piercing shots hit x1.1."),
        es=("Deflectores antiexplosión", "Una explosión a menos de 2 segundos de la anterior cuesta la mitad, y todas cuestan x0,7. Cada impacto suavizado cuesta Pulso. Los proyectiles sólidos y perforantes pegan x1,1.")),
    "ram_plating": dict(en=("Ram Plating", "A crash of the ship, or a ship hitting its shield, braces the hull: every hit costs x0.75 for 6 seconds. Being hit by a ship also gives back half of its repair cost as FE. Collisions and solid shots cost x0.7. Paid in Pulse. Lasers hit x1.2."),
        es=("Blindaje de embestida", "Si la nave se estrella, u otra choca con su escudo, el casco se refuerza: todo impacto cuesta x0,75 durante 6 segundos. Si otra nave choca con el escudo, recupera además en FE la mitad de la reparación. Los choques y los proyectiles sólidos cuestan x0,7. Se paga con Pulso. Los láseres pegan x1,2.")),
    "slipstream": dict(en=("Slipstream", "Solid and piercing shots cost less the faster the ship flies: from 4 blocks a second, down to 40% less at 20. Costs Pulse. Below that speed they hit x1.1."),
        es=("Estela", "Los proyectiles sólidos y perforantes cuestan menos cuanto más rápido vuela la nave: desde 4 bloques por segundo, hasta un 40 % menos a 20. Cuesta Pulso. Por debajo de esa velocidad pegan x1,1.")),
    "dock_crew": dict(en=("Dock Crew", "After 5 seconds at rest the shield regenerates twice as fast and starts sooner after a hit. The extra costs Pulse. Under way it regenerates at x0.75."),
        es=("Equipo de muelle", "Tras 5 segundos en reposo el escudo se regenera el doble de rápido y empieza antes tras un impacto. El extra cuesta Pulso. En marcha se regenera a x0,75.")),
    "silent_running": dict(en=("Silent Running", "The skin can't be seen until something hits it, then it shows for 10 seconds. While hidden, mobs notice the crew from half as far. Uses Pulse. Explosions hit x1.15."),
        es=("Marcha silenciosa", "La piel no se ve hasta que algo la golpea; entonces se muestra 10 segundos. Mientras está oculta, los mobs notan a la tripulación desde la mitad de distancia. Gasta Pulso. Las explosiones pegan x1,15.")),
}

PERK_CARD_ITEM = {"rebound": "minecraft:amethyst_shard", "rim_bracing": "minecraft:iron_bars",
                  "blast_skirt": "minecraft:obsidian", "thermal_lining": "minecraft:magma_cream",
                  "blast_baffles": "minecraft:iron_trapdoor", "ram_plating": "minecraft:piston",
                  "sentry_light": "minecraft:spectral_arrow", "hearth": "minecraft:campfire", "second_dawn": "minecraft:blaze_powder",
                  "elastic_shell": "minecraft:slime_ball", "resonant_memory": "minecraft:note_block",
                  "feather_field": "minecraft:feather", "slipstream": "minecraft:phantom_membrane", "dock_crew": "minecraft:anvil",
                  "silent_running": "minecraft:white_wool"}


def resist_with_perks(t):
    out = dict(t["resist"])
    for p in t.get("perks", []):
        if p["id"] != "rebound":
            continue
        for k, v in p.get("resist", {}).items():
            out[k] = round(out.get(k, 1.0) * v, 6)
    return out


def reflect_cost(t):
    for p in t.get("perks", []):
        if p["id"] == "rebound":
            return p.get("cost", 1.0)
    return t.get("reflect", 0)


COVERAGE_TEXT = {
    "full": ("everything inside", "todo lo que queda dentro"),
    "no_underside": ("top and sides, open underneath", "arriba y los lados, abierta por debajo"),
    "front": ("the front cone only", "solo el cono frontal"),
    "top": ("from above only", "solo desde arriba"),
    "perimeter": ("the sides all round, open top and bottom", "los lados alrededor, abierta arriba y abajo"),
    "plane": ("one side (where the lens points)", "un lado (hacia donde apunta la lente)"),
    "local": ("a few blocks around the generator", "unos bloques alrededor del generador"),
}


KINDS = {"sphere", "dome", "capsule", "rounded_box", "band", "cap", "wall", "hull", "cone", "none"}
ZONES = {"rim", "cap_end", "corner", "edge", "body"}
RANGES = {"integrity": (0.05, 10), "regen": (0, 10), "sustain": (0, 10), "heat": (0, 10), "spool": (0.1, 10)}


def validate(t):
    assert t["ground"] in KINDS and t["ship"] in KINDS, t["id"]
    assert not (t["ground"] == "none" and t["ship"] == "none"), t["id"]
    assert t["coverage"] in COVERAGE_TEXT, t["id"]
    for k, v in t["mods"].items():
        lo, hi = RANGES[k]
        assert lo <= v <= hi, (t["id"], k, v)
    for k, v in t["resist"].items():
        assert 0 <= v <= 10, (t["id"], k, v)
    if t.get("weak"):
        assert t["weak"][0] in ZONES and 1 <= t["weak"][1] <= 10, t["id"]
    sh = t.get("shape", {})
    assert 5 <= sh.get("cap_angle", 60) <= 180 and 0 <= sh.get("inner", 0) <= 0.95, t["id"]
    assert sh.get("aim", "lens") in ("lens", "up", "down"), t["id"]
    assert 0 <= t.get("layers", 0) <= 1 and 0 <= t.get("reflect", 0) <= 10, t["id"]
    assert 0 <= t.get("deflect_angle", 90) <= 90, t["id"]
    for lang in ("en", "es"):
        assert len(t[lang]) == 3 and all(t[lang]), (t["id"], lang)
    if t["id"] in DISABLED:
        assert DISABLED[t["id"]] in {x["id"] for x in TYPES if enabled(x)}, (t["id"], "fallback must be an enabled type")
    for p in t.get("perks", []):
        assert p["id"] in PERKS and 0 <= p.get("cost", 0) <= 10, (t["id"], p)
        assert all(0 <= v <= 10 for v in p.get("resist", {}).values()), (t["id"], p)
        assert all(z in ZONES and 0 <= v <= 10 for z, v in p.get("zone", {}).items()), (t["id"], p)
        assert p["id"] in PERK_CARD_ITEM, (t["id"], p["id"], "needs a card recipe item")


def data(t):
    validate(t)
    shape = {"ground": t["ground"], "ship": t["ship"]}
    shape.update(t.get("shape", {}))
    o = {"schema": 1, "order": t["order"], "coverage": t["coverage"], "shape": shape,
         "modifiers": {k: v for k, v in t["mods"].items()},
         "resist": {"%s:%s" % (NS, k): v for k, v in t["resist"].items()},
         "style": "%s:%s" % (NS, t["style"])}
    if t.get("weak"):
        o["weak_zone"] = {"zone": t["weak"][0], "multiplier": t["weak"][1]}
    if t.get("porous"):
        o["porous"] = {"max_damage": t["porous"]}
    if t.get("reflect"):
        o["reflect"] = {"cost": t["reflect"]}
    if "deflect_angle" in t:
        o["deflect_angle"] = t["deflect_angle"]
    if t.get("layers"):
        o["layers"] = {"spill": t["layers"]}
    if t.get("perks"):
        o["perks"] = [dict({"id": "%s:%s" % (NS, p["id"])},
                           **({"cost": p["cost"]} if "cost" in p else {}),
                           **({"resist": {"%s:%s" % (NS, k): v for k, v in p["resist"].items()}} if p.get("resist") else {}),
                           **({"zone_multiplier": dict(p["zone"])} if p.get("zone") else {}),
                           **({"ability": p["ability"]} if p.get("ability") else {}),
                           **({"params": dict(p["params"])} if p.get("params") else {}))
                      for p in t["perks"]]
    if t["id"] in DISABLED:
        o["enabled"] = False
        o["fallback"] = "%s:%s" % (NS, DISABLED[t["id"]])
    return o
