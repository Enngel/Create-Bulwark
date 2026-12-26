import json
import os
import sys

if "--force" not in sys.argv:
    sys.exit("gen_assets.py writes shipped files that have since been edited by hand (standalone build, 0.11.0-sa.3). "
             "See docs/maintainer/generators.md: run it with --force into a scratch folder and compare first.")
sys.argv = [a for a in sys.argv if a != "--force"]

NS = "create_bulwark"
ROOT = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
written = 0
skipped = 0

_MANIFEST = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "art", "blockbench", "exports.json")
BLOCKBENCH_OWNED = set()
for _m in (_MANIFEST, os.path.join(os.path.dirname(_MANIFEST), "machines", "exports.json")):
    if os.path.exists(_m):
        with open(_m, encoding="utf-8") as _f:
            BLOCKBENCH_OWNED |= set(json.load(_f).get("files", []))


def put(rel, obj):
    global written, skipped
    if rel.replace(os.sep, "/") in BLOCKBENCH_OWNED:
        skipped += 1
        return
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")
    written += 1


def A(rel):
    return "assets/%s/%s" % (NS, rel)


def D(rel):
    return "data/%s/%s" % (NS, rel)


def tex(name):
    return "%s:block/%s" % (NS, name)


COLUMN_BLOCKS = {
    "integrity_matrix": ("integrity_matrix", "integrity_matrix_top"),
    "regenerator_coil": ("regenerator_coil", "regenerator_coil_top"),
    "radiator_fins": ("radiator_fins", "radiator_fins_top"),
    "signal_interface": ("signal_interface", "signal_interface_top"),
    "creative_field_cell": ("creative_field_cell", "creative_field_cell_top"),
    "threat_relay": ("threat_relay", "threat_relay_top"),
    "frequency_modulator": ("frequency_modulator", "frequency_modulator_top"),
    "pattern_projector": ("pattern_projector", "pattern_projector_top"),
    "lightning_collector": ("lightning_collector", "lightning_collector_top"),
    "overcharge_coil": ("overcharge_coil", "overcharge_coil_top"),
}
for name, (side, end) in COLUMN_BLOCKS.items():
    put(A("models/block/%s.json" % name), {"parent": "minecraft:block/cube_column",
                                           "textures": {"side": tex(side), "end": tex(end), "particle": tex(side)}})
    put(A("blockstates/%s.json" % name), {"variants": {"": {"model": "%s:block/%s" % (NS, name)}}})
    put(A("models/item/%s.json" % name), {"parent": "%s:block/%s" % (NS, name)})

put(A("models/block/field_analyzer.json"), {"parent": "minecraft:block/orientable",
                                           "textures": {"front": tex("field_analyzer_front"), "side": tex("field_analyzer_side"),
                                                        "top": tex("field_analyzer_top"), "particle": tex("field_analyzer_side")}})
put(A("blockstates/field_analyzer.json"), {"variants": {
    "facing=north": {"model": "%s:block/field_analyzer" % NS},
    "facing=east": {"model": "%s:block/field_analyzer" % NS, "y": 90},
    "facing=south": {"model": "%s:block/field_analyzer" % NS, "y": 180},
    "facing=west": {"model": "%s:block/field_analyzer" % NS, "y": 270},
}})
put(A("models/item/field_analyzer.json"), {"parent": "%s:block/field_analyzer" % NS})

variants = {}
for lvl in range(5):
    put(A("models/block/flywheel_capacitor_%d.json" % lvl), {"parent": "minecraft:block/cube_column",
                                                            "textures": {"side": tex("flywheel_capacitor_%d" % lvl),
                                                                         "end": tex("flywheel_capacitor_top"),
                                                                         "particle": tex("flywheel_capacitor_top")}})
    for rev in ("false", "true"):
        variants["charge=%d,reversed=%s" % (lvl, rev)] = {"model": "%s:block/flywheel_capacitor_%d" % (NS, lvl)}
put(A("blockstates/flywheel_capacitor.json"), {"variants": variants})
put(A("models/item/flywheel_capacitor.json"), {"parent": "%s:block/flywheel_capacitor_4" % NS})

put(A("models/block/field_dynamo.json"), {"parent": "minecraft:block/cube_column", "render_type": "minecraft:cutout",
                                          "textures": {"side": tex("field_dynamo_side"), "end": tex("field_dynamo_end"),
                                                       "particle": tex("field_dynamo_side")}})
put(A("blockstates/field_dynamo.json"), {"variants": {
    "axis=y": {"model": "%s:block/field_dynamo" % NS},
    "axis=z": {"model": "%s:block/field_dynamo" % NS, "x": 90},
    "axis=x": {"model": "%s:block/field_dynamo" % NS, "x": 90, "y": 90},
}})
put(A("models/item/field_dynamo.json"), {"parent": "%s:block/field_dynamo" % NS})


def face(uv, t="#pipe"):
    return {"uv": uv, "texture": t}


core_el = {"from": [5, 5, 5], "to": [11, 11, 11],
           "faces": {d: face([5, 5, 11, 11], "#core") for d in ("north", "south", "east", "west", "up", "down")}}
arm_el = {"from": [5.5, 5.5, 0], "to": [10.5, 10.5, 5],
          "faces": {"north": face([5, 5, 10, 10], "#core"),
                    "east": face([0, 5, 5, 10]), "west": face([0, 5, 5, 10]),
                    "up": face([5, 0, 10, 5]), "down": face([5, 0, 10, 5])}}
put(A("models/block/field_bus_core.json"), {"textures": {"core": tex("field_bus_core"), "pipe": tex("field_bus"),
                                                         "particle": tex("field_bus")}, "elements": [core_el]})
put(A("models/block/field_bus_arm.json"), {"textures": {"core": tex("field_bus_core"), "pipe": tex("field_bus"),
                                                        "particle": tex("field_bus")}, "elements": [arm_el]})
rot = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
multipart = [{"apply": {"model": "%s:block/field_bus_core" % NS}}]
for d, r in rot.items():
    apply = {"model": "%s:block/field_bus_arm" % NS}
    apply.update(r)
    multipart.append({"when": {d: "true"}, "apply": apply})
put(A("blockstates/field_bus.json"), {"multipart": multipart})
arm_e = dict(arm_el, **{"from": [11, 5.5, 5.5], "to": [16, 10.5, 10.5],
                        "faces": {"east": face([5, 5, 10, 10], "#core"), "north": face([0, 5, 5, 10]),
                                  "south": face([0, 5, 5, 10]), "up": face([0, 5, 5, 10]), "down": face([0, 5, 5, 10])}})
arm_w = dict(arm_el, **{"from": [0, 5.5, 5.5], "to": [5, 10.5, 10.5],
                        "faces": {"west": face([5, 5, 10, 10], "#core"), "north": face([0, 5, 5, 10]),
                                  "south": face([0, 5, 5, 10]), "up": face([0, 5, 5, 10]), "down": face([0, 5, 5, 10])}})
put(A("models/item/field_bus.json"), {"parent": "minecraft:block/block",
                                      "textures": {"core": tex("field_bus_core"), "pipe": tex("field_bus"), "particle": tex("field_bus")},
                                      "elements": [core_el, arm_e, arm_w]})

put(A("models/item/style_card.json"), {"parent": "minecraft:item/generated",
                                       "textures": {"layer0": "%s:item/style_card" % NS, "layer1": "%s:item/style_card_stripe" % NS}})
for item in ("resonant_brass_ingot", "field_coil", "emergency_cell", "incomplete_emergency_cell", "spare_parts"):
    put(A("models/item/%s.json" % item), {"parent": "minecraft:item/generated", "textures": {"layer0": "%s:item/%s" % (NS, item)}})

BLOCKS = ["field_bus", "field_dynamo", "integrity_matrix", "regenerator_coil", "radiator_fins", "flywheel_capacitor",
          "signal_interface", "creative_field_cell", "threat_relay", "frequency_modulator", "pattern_projector",
          "lightning_collector", "overcharge_coil", "field_analyzer"]
EN = {
    "itemGroup.create_bulwark": "Create: Bulwark",
    "block.create_bulwark.field_bus": "Field Bus",
    "block.create_bulwark.field_dynamo": "Field Dynamo",
    "block.create_bulwark.integrity_matrix": "Integrity Matrix",
    "block.create_bulwark.regenerator_coil": "Regenerator Coil",
    "block.create_bulwark.radiator_fins": "Radiator Fins",
    "block.create_bulwark.flywheel_capacitor": "Flywheel Capacitor",
    "block.create_bulwark.signal_interface": "Signal Interface",
    "block.create_bulwark.creative_field_cell": "Creative Field Cell",
    "item.create_bulwark.resonant_brass_ingot": "Resonant Brass Ingot",
    "item.create_bulwark.field_coil": "Field Coil",
    "create_bulwark.module.field_dynamo": "Field Dynamo",
    "create_bulwark.module.integrity_matrix": "Integrity Matrix",
    "create_bulwark.module.regenerator_coil": "Regenerator Coil",
    "create_bulwark.module.radiator_fins": "Radiator Fins",
    "create_bulwark.module.flywheel_capacitor": "Flywheel Capacitor",
    "create_bulwark.module.signal_interface": "Signal Interface",
    "create_bulwark.module.creative_field_cell": "Creative Field Cell",
    "create_bulwark.state.offline": "Offline",
    "create_bulwark.state.standby": "Standby",
    "create_bulwark.state.online": "Online",
    "create_bulwark.state.strained": "Strained",
    "create_bulwark.state.critical": "Critical",
    "create_bulwark.state.lockout": "Collapsed (lockout)",
    "create_bulwark.state.cold_start": "Cold start",
    "create_bulwark.heat.normal": "Normal",
    "create_bulwark.heat.warm": "Warm",
    "create_bulwark.heat.hot": "Hot",
    "create_bulwark.heat.overheat": "Overheat",
    "create_bulwark.heat.meltdown": "Meltdown",
    "create_bulwark.yes": "yes",
    "create_bulwark.no": "no",
    "create_bulwark.goggles.header": "Bulwark field:",
    "create_bulwark.goggles.state": "State: ",
    "create_bulwark.goggles.integrity": "Integrity: %s / %s (%s %%)",
    "create_bulwark.goggles.fc": "Pulse: %s / %s FC (%s FC/s)",
    "create_bulwark.goggles.temperature": "Coil temperature: %s °C",
    "create_bulwark.goggles.resonance": "Dual resonance: %s %% (Pulse + generator fuel)",
    "create_bulwark.goggles.lockout": "Rebooting in %s s",
    "create_bulwark.goggles.cold_start": "Spooling up: %s s (leaky)",
    "create_bulwark.goggles.modules": "Modules: %s",
    "create_bulwark.goggles.feeds": "Feeds: rotation %s, crystals/FE %s",
    "create_bulwark.goggles.core_link": "Core: ",
    "create_bulwark.goggles.dynamo_output": "Pulse output: %s FC/s",
    "create_bulwark.goggles.selfcheck_failed": "Bulwark: this version of Shield Generators is not the expected one, so some features are off. Update Bulwark",
    "create_bulwark.warn.no_matrix": "No Integrity Matrix: the field cannot absorb damage. Connect one to the Field Bus.",
    "create_bulwark.warn.no_source": "No Pulse: connect a Field Dynamo to a rotating shaft. Flywheel Capacitors store Pulse but do not produce it.",
    "create_bulwark.warn.fc_deficit": "Pulse deficit %s FC/s: add dynamo output or reduce regeneration and action use; capacitors only cover short bursts.",
    "create_bulwark.warn.hot": "Coil temperature %s °C: add Radiator Fins or leave their faces open.",
    "create_bulwark.warn.no_radiator": "Coils are warming up: add Radiator Fins.",
    "create_bulwark.warn.over_capacity": "Too many modules: extras are ignored. Default module limit: 24.",
    "create_bulwark.warn.not_connected": "Not connected to a core: link it with a Field Bus to a Shield Generator.",
    "create_bulwark.warn.low_rpm": "Below %s RPM: no Pulse is produced. Speed it up.",
    "create_bulwark.warn.overstressed": "Overstressed: the dynamo has stopped.",
    "style.create_bulwark.riveted_bulkhead": "Riveted Bulkhead",
    "style.create_bulwark.glass_bubble": "Glass Bubble",
    "block.create_bulwark.pattern_projector": "Pattern Projector",
    "create_bulwark.module.pattern_projector": "Pattern Projector",
    "item.create_bulwark.style_card": "Style Card",
    "item.create_bulwark.style_card.blank": "Blank Style Card",
    "item.create_bulwark.style_card.named": "Style Card: %s",
    "item.create_bulwark.style_card.hint": "Right-click a Pattern Projector to apply this look",
    "item.create_bulwark.style_card.blank_hint": "Craft it with a dye or item to print a style",
    "create_bulwark.style.default": "Default look",
    "create_bulwark.goggles.style": "Look: %s",
    "create_bulwark.goggles.style_tweaks": "Colour %s · opacity %s · speed %s · scale %s",
    "create_bulwark.goggles.style_hint": "Right-click: Style Tuner · wrench: next style",
    "create_bulwark.projector.style": "Field look: %s",
    "create_bulwark.looks.problems_title": "Bulwark: %s problem(s) in shield looks",
    "create_bulwark.tuner.previous": "Previous",
    "create_bulwark.tuner.next": "Next",
    "create_bulwark.tuner.title": "Style Tuner",
    "create_bulwark.tuner.style_color": "Style",
    "create_bulwark.tuner.hex_hint": "or type #RRGGBB",
    "create_bulwark.tuner.opacity": "Opacity: %s",
    "create_bulwark.tuner.speed": "Animation speed: %s",
    "create_bulwark.tuner.scale": "Pattern scale: %s",
    "create_bulwark.tuner.copy": "Copy code",
    "create_bulwark.tuner.paste": "Paste code",
    "create_bulwark.tuner.reset": "Reset",
    "create_bulwark.tuner.apply": "Apply",
    "create_bulwark.tuner.applied": "Applied to the field",
    "create_bulwark.tuner.copied": "Share code copied to the clipboard",
    "create_bulwark.tuner.imported": "Code imported: press Apply",
    "create_bulwark.tuner.bad_code": "That is not a valid Bulwark style code",
    "create_bulwark.book.name": "Bulwark Field Manual",
    "create_bulwark.book.landing": "Everything about Create: Bulwark shields: building, powering, protecting and controlling them.",
    "block.create_bulwark.threat_relay": "Threat Relay",
    "block.create_bulwark.frequency_modulator": "Frequency Modulator",
    "create_bulwark.module.frequency_modulator": "Frequency Modulator",
    "create_bulwark.goggles.frequency": "Frequency: %s + %s",
    "create_bulwark.warn.no_frequency": "No frequency: right-click the upper and lower half with any two items.",
    "create_bulwark.module.threat_relay": "Threat Relay",
    "create_bulwark.warn.no_radar": "No radar network: place it touching a Create Radar Network Controller, radar or monitor.",
    "create_bulwark.goggles.contacts": "Hostiles: %s · friendlies: %s",
    "create_bulwark.goggles.nearest_hostile": "Nearest hostile: %s blocks",
    "create_bulwark.display_source.field_integrity": "Shield integrity",
    "create_bulwark.display_source.field_state": "Shield state",
    "create_bulwark.display_source.field_charge": "Stored Pulse",
    "create_bulwark.display_source.coil_temperature": "Coil temperature",
}
ES = {
    "itemGroup.create_bulwark": "Create: Bulwark",
    "block.create_bulwark.field_bus": "Bus de campo",
    "block.create_bulwark.field_dynamo": "Dinamo de campo",
    "block.create_bulwark.integrity_matrix": "Matriz de integridad",
    "block.create_bulwark.regenerator_coil": "Bobina regeneradora",
    "block.create_bulwark.radiator_fins": "Aletas de radiador",
    "block.create_bulwark.flywheel_capacitor": "Condensador de volante",
    "block.create_bulwark.signal_interface": "Interfaz de señales",
    "block.create_bulwark.creative_field_cell": "Célula de campo creativa",
    "item.create_bulwark.resonant_brass_ingot": "Lingote de latón resonante",
    "item.create_bulwark.field_coil": "Bobina de campo",
    "create_bulwark.module.field_dynamo": "Dinamo de campo",
    "create_bulwark.module.integrity_matrix": "Matriz de integridad",
    "create_bulwark.module.regenerator_coil": "Bobina regeneradora",
    "create_bulwark.module.radiator_fins": "Aletas de radiador",
    "create_bulwark.module.flywheel_capacitor": "Condensador de volante",
    "create_bulwark.module.signal_interface": "Interfaz de señales",
    "create_bulwark.module.creative_field_cell": "Célula de campo creativa",
    "create_bulwark.state.offline": "Apagado",
    "create_bulwark.state.standby": "En espera",
    "create_bulwark.state.online": "Activo",
    "create_bulwark.state.strained": "Forzado",
    "create_bulwark.state.critical": "Crítico",
    "create_bulwark.state.lockout": "Colapsado (bloqueo)",
    "create_bulwark.state.cold_start": "Arranque en frío",
    "create_bulwark.heat.normal": "Normal",
    "create_bulwark.heat.warm": "Templado",
    "create_bulwark.heat.hot": "Caliente",
    "create_bulwark.heat.overheat": "Sobrecalentado",
    "create_bulwark.heat.meltdown": "Fusión",
    "create_bulwark.yes": "sí",
    "create_bulwark.no": "no",
    "create_bulwark.goggles.header": "Campo Bulwark:",
    "create_bulwark.goggles.state": "Estado: ",
    "create_bulwark.goggles.integrity": "Integridad: %s / %s (%s %%)",
    "create_bulwark.goggles.fc": "Pulso: %s / %s FC (%s FC/s)",
    "create_bulwark.goggles.temperature": "Temperatura de bobinas: %s °C",
    "create_bulwark.goggles.resonance": "Resonancia dual: %s %% (pulso + combustible del generador)",
    "create_bulwark.goggles.lockout": "Reinicio en %s s",
    "create_bulwark.goggles.cold_start": "Arrancando: %s s (con fugas)",
    "create_bulwark.goggles.modules": "Módulos: %s",
    "create_bulwark.goggles.feeds": "Alimentación: rotación %s, cristales/FE %s",
    "create_bulwark.goggles.core_link": "Núcleo: ",
    "create_bulwark.goggles.dynamo_output": "Pulso producido: %s FC/s",
    "create_bulwark.goggles.selfcheck_failed": "Bulwark: esta versión de Shield Generators no es la esperada, así que algunas funciones están apagadas. Actualiza Bulwark",
    "create_bulwark.warn.no_matrix": "Sin Matriz de integridad: el campo no puede absorber daño. Conecta una al Bus de campo.",
    "create_bulwark.warn.no_source": "Sin pulso: conecta una Dinamo de campo a un eje que gire. Los Condensadores de volante lo almacenan, pero no lo producen.",
    "create_bulwark.warn.fc_deficit": "Déficit de pulso: %s FC/s. Aumenta la producción o reduce la regeneración y el uso de acciones; los condensadores solo cubren picos.",
    "create_bulwark.warn.hot": "Temperatura de bobinas %s °C: añade Aletas de radiador o deja sus caras al aire.",
    "create_bulwark.warn.no_radiator": "Las bobinas se están calentando: añade Aletas de radiador.",
    "create_bulwark.warn.over_capacity": "Demasiados módulos: los sobrantes se ignoran. Límite predeterminado: 24.",
    "create_bulwark.warn.not_connected": "Sin núcleo: únelo con Bus de campo a un Generador de escudo.",
    "create_bulwark.warn.low_rpm": "Por debajo de %s RPM no se produce pulso. Sube la velocidad.",
    "create_bulwark.warn.overstressed": "Sobreesfuerzo: la dinamo se ha parado.",
    "style.create_bulwark.riveted_bulkhead": "Mamparo remachado",
    "style.create_bulwark.glass_bubble": "Burbuja de cristal",
    "block.create_bulwark.pattern_projector": "Proyector de patrones",
    "create_bulwark.module.pattern_projector": "Proyector de patrones",
    "item.create_bulwark.style_card": "Tarjeta de estilo",
    "item.create_bulwark.style_card.blank": "Tarjeta de estilo en blanco",
    "item.create_bulwark.style_card.named": "Tarjeta de estilo: %s",
    "item.create_bulwark.style_card.hint": "Clic derecho en un Proyector de patrones para aplicar este aspecto",
    "item.create_bulwark.style_card.blank_hint": "Craftéala con un tinte u objeto para imprimir un estilo",
    "create_bulwark.style.default": "Aspecto por defecto",
    "create_bulwark.goggles.style": "Aspecto: %s",
    "create_bulwark.goggles.style_tweaks": "Color %s · opacidad %s · velocidad %s · escala %s",
    "create_bulwark.goggles.style_hint": "Clic derecho: afinador de estilo · llave: siguiente estilo",
    "create_bulwark.projector.style": "Aspecto del campo: %s",
    "create_bulwark.looks.problems_title": "Bulwark: %s problema(s) en los aspectos de escudo",
    "create_bulwark.tuner.previous": "Anterior",
    "create_bulwark.tuner.next": "Siguiente",
    "create_bulwark.tuner.title": "Afinador de estilo",
    "create_bulwark.tuner.style_color": "Estilo",
    "create_bulwark.tuner.hex_hint": "o escribe #RRGGBB",
    "create_bulwark.tuner.opacity": "Opacidad: %s",
    "create_bulwark.tuner.speed": "Velocidad de animación: %s",
    "create_bulwark.tuner.scale": "Escala del patrón: %s",
    "create_bulwark.tuner.copy": "Copiar código",
    "create_bulwark.tuner.paste": "Pegar código",
    "create_bulwark.tuner.reset": "Restablecer",
    "create_bulwark.tuner.apply": "Aplicar",
    "create_bulwark.tuner.applied": "Aplicado al campo",
    "create_bulwark.tuner.copied": "Código copiado al portapapeles",
    "create_bulwark.tuner.imported": "Código importado: pulsa Aplicar",
    "create_bulwark.tuner.bad_code": "Ese no es un código de estilo de Bulwark válido",
    "create_bulwark.book.name": "Manual de campo Bulwark",
    "create_bulwark.book.landing": "Todo sobre los escudos de Create: Bulwark: cómo montarlos, alimentarlos, protegerte y controlarlos.",
    "block.create_bulwark.threat_relay": "Relé de amenazas",
    "block.create_bulwark.frequency_modulator": "Modulador de frecuencia",
    "create_bulwark.module.frequency_modulator": "Modulador de frecuencia",
    "create_bulwark.goggles.frequency": "Frecuencia: %s + %s",
    "create_bulwark.warn.no_frequency": "Sin frecuencia: haz clic derecho en la mitad de arriba y en la de abajo con dos objetos cualesquiera.",
    "create_bulwark.module.threat_relay": "Relé de amenazas",
    "create_bulwark.warn.no_radar": "Sin red de radar: colócalo tocando un Controlador de red, un radar o un monitor de Create Radar.",
    "create_bulwark.goggles.contacts": "Hostiles: %s · aliados: %s",
    "create_bulwark.goggles.nearest_hostile": "Hostil más cercano: a %s bloques",
    "create_bulwark.display_source.field_integrity": "Integridad del escudo",
    "create_bulwark.display_source.field_state": "Estado del escudo",
    "create_bulwark.display_source.field_charge": "Pulso almacenado",
    "create_bulwark.display_source.coil_temperature": "Temperatura de bobinas",
}
import glob as _glob
_TOOLS = os.path.dirname(os.path.abspath(__file__))
for _lf in sorted(_glob.glob(os.path.join(_TOOLS, "lang", "*.json"))):
    with open(_lf, encoding="utf-8") as _fh:
        _extra = json.load(_fh)
    _dup = set(_extra.get("en_us", {})) & set(EN)
    assert not _dup, "%s redefines keys: %s" % (_lf, sorted(_dup))
    EN.update(_extra.get("en_us", {}))
    ES.update(_extra.get("es_es", {}))
assert set(EN) == set(ES), set(EN) ^ set(ES)
put(A("lang/en_us.json"), EN)
put(A("lang/es_es.json"), ES)

def shaped(name, pattern, key, result, count=1):
    k = {}
    for ch, ing in key.items():
        k[ch] = {"tag": ing[1:]} if ing.startswith("#") else {"item": ing}
    put(D("recipe/%s.json" % name), {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
                                     "key": k, "result": {"id": "%s:%s" % (NS, result), "count": count}})


put(D("recipe/spare_parts.json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
                                   "ingredients": [{"item": "create:andesite_alloy"}, {"tag": "c:nuggets/iron"},
                                                   {"tag": "c:nuggets/iron"}, {"tag": "c:nuggets/brass"}],
                                   "result": {"id": "%s:spare_parts" % NS, "count": 2}})

shaped("field_analyzer", ["GGG", "ECE", "BTB"], {"G": "minecraft:tinted_glass", "E": "create:electron_tube",
                                                 "C": "minecraft:comparator", "B": "create:brass_casing",
                                                 "T": "%s:field_bus" % NS}, "field_analyzer")

shaped("overcharge_coil", [" R ", "CEC", " R "], {"R": "minecraft:redstone_block", "C": "%s:regenerator_coil" % NS,
                                                 "E": "create:electron_tube"}, "overcharge_coil")

shaped("lightning_collector", [" L ", "CBC", " K "], {"L": "minecraft:lightning_rod", "C": "%s:field_coil" % NS,
                                                     "B": "create:brass_casing", "K": "#c:storage_blocks/copper"}, "lightning_collector")

_inc = {"item": "%s:incomplete_emergency_cell" % NS}
_inc_out = [{"id": "%s:incomplete_emergency_cell" % NS}]
put(D("recipe/sequenced_assembly/emergency_cell.json"), {
    "type": "create:sequenced_assembly", "ingredient": {"item": "%s:field_coil" % NS}, "loops": 1,
    "results": [{"id": "%s:emergency_cell" % NS}],
    "sequence": [
        {"type": "create:deploying", "ingredients": [_inc, {"tag": "c:plates/brass"}], "results": _inc_out},
        {"type": "create:filling", "ingredients": [_inc, {"type": "neoforge:single", "amount": 250, "fluid": "minecraft:lava"}],
         "results": _inc_out},
        {"type": "create:deploying", "ingredients": [_inc, {"item": "minecraft:redstone"}], "results": _inc_out},
        {"type": "create:pressing", "ingredients": [_inc], "results": _inc_out}],
    "transitional_item": {"id": "%s:incomplete_emergency_cell" % NS}})

put(D("recipe/mixing/resonant_brass_ingot.json"), {
    "type": "create:mixing", "heat_requirement": "heated",
    "ingredients": [{"tag": "c:ingots/brass"}, {"item": "minecraft:amethyst_shard"}, {"item": "minecraft:redstone"}],
    "results": [{"id": "%s:resonant_brass_ingot" % NS, "count": 1}]})
shaped("field_coil", [" P ", "PIP", " P "], {"P": "#c:plates/copper", "I": "%s:resonant_brass_ingot" % NS}, "field_coil", 2)
shaped("field_bus", ["PPP", "RRR", "PPP"], {"P": "#c:plates/brass", "R": "minecraft:redstone"}, "field_bus", 6)
shaped("field_dynamo", [" S ", "CAC", " S "], {"S": "create:shaft", "C": "%s:field_coil" % NS, "A": "create:andesite_casing"}, "field_dynamo")
shaped("integrity_matrix", ["QRQ", "RCR", "QRQ"], {"Q": "create:polished_rose_quartz", "R": "%s:resonant_brass_ingot" % NS,
                                                   "C": "create:brass_casing"}, "integrity_matrix")
shaped("regenerator_coil", [" F ", "FCF", " F "], {"F": "%s:field_coil" % NS, "C": "create:copper_casing"}, "regenerator_coil")
shaped("radiator_fins", ["PPP", "PAP", "PPP"], {"P": "#c:plates/iron", "A": "create:andesite_casing"}, "radiator_fins")
shaped("flywheel_capacitor", ["PFP", "PCP", "PEP"], {"P": "#c:plates/brass", "F": "create:flywheel", "C": "create:brass_casing",
                                                     "E": "create:electron_tube"}, "flywheel_capacitor")
shaped("signal_interface", [" R ", "ECE", " T "], {"R": "minecraft:comparator", "E": "create:electron_tube",
                                                   "C": "create:brass_casing", "T": "minecraft:redstone_torch"}, "signal_interface")

shaped("threat_relay", [" C ", "ETE", " R "], {"C": "minecraft:compass", "E": "create:electron_tube",
                                               "T": "create:brass_casing", "R": "minecraft:redstone"}, "threat_relay")

shaped("frequency_modulator", [" T ", "ECE", " T "], {"T": "create:redstone_link", "E": "create:electron_tube",
                                                      "C": "create:brass_casing"}, "frequency_modulator")

shaped("pattern_projector", [" G ", "ECE", " L "], {"G": "minecraft:glass_pane", "E": "create:electron_tube",
                                                    "C": "create:brass_casing", "L": "minecraft:glowstone_dust"}, "pattern_projector")
put(D("recipe/style_card_blank.json"), {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": [" P ", "PSP", " P "],
                                        "key": {"P": {"item": "minecraft:paper"}, "S": {"tag": "c:plates/brass"}},
                                        "result": {"id": "%s:style_card" % NS, "count": 4}})
put(D("recipe/style_card_riveted_bulkhead.json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [{"item": "" + NS + ":style_card"}, {"item": "minecraft:iron_ingot"}],
    "result": {"id": "" + NS + ":style_card", "count": 1, "components": {"" + NS + ":style": "" + NS + ":riveted_bulkhead"}}})
put(D("recipe/style_card_glass_bubble.json"), {"type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [{"item": "" + NS + ":style_card"}, {"item": "minecraft:glass_pane"}],
    "result": {"id": "" + NS + ":style_card", "count": 1, "components": {"" + NS + ":style": "" + NS + ":glass_bubble"}}})

for b in BLOCKS:
    if b == "creative_field_cell":
        continue
    put(D("loot_table/blocks/%s.json" % b), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:item", "name": "%s:%s" % (NS, b)}], "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
put("data/minecraft/tags/block/mineable/pickaxe.json", {"replace": False, "values": ["%s:%s" % (NS, b) for b in BLOCKS]})

TYPES = {
    "kinetic": (1.0, 0.2, 0, 1.0), "explosive": (1.0, 0.1, 0, 0.5), "piercing": (1.25, 0.3, 0, 1.5),
    "thermal": (0.6, 1.0, 100, 0.75), "energy": (1.0, 0.6, 0, 1.25), "shrapnel": (0.8, 0.2, 40, 0.5),
    "impact": (1.0, 0.2, 0, 1.25), "environmental": (1.0, 0.5, 0, 0.25), "arcane": (1.2, 0.4, 80, 1.0), "fluid": (0.5, -0.5, 40, 0.25),
}
for t, (i, h, r, ps) in TYPES.items():
    put(D("bulwark/damage_type/%s.json" % t), {"schema": 1, "integrity": i, "heat_per_10": h, "regen_delay_ticks": r,
                                               "panel_stress": ps, "penetration": 0.0})


def prof(match, dtype, dmg, **kw):
    p = {"match": match, "damage_type": "%s:%s" % (NS, dtype), "damage": dmg}
    p.update(kw)
    return p


put(D("bulwark/projectile_profile/vanilla.json"), {"schema": 1, "profiles": [
    prof({"entity": "minecraft:arrow"}, "kinetic", 4, speed_reference=3.0, speed_exponent=2.0),
    prof({"entity": "minecraft:spectral_arrow"}, "kinetic", 4, speed_reference=3.0, speed_exponent=2.0),
    prof({"entity": "minecraft:trident"}, "kinetic", 12, speed_reference=2.5, speed_exponent=2.0),
    prof({"entity": "minecraft:small_fireball"}, "thermal", 10),
    prof({"entity": "minecraft:fireball"}, "explosive", 60, on_shield="impact"),
    prof({"entity": "minecraft:wither_skull"}, "arcane", 120, on_shield="impact"),
    prof({"entity": "minecraft:dragon_fireball"}, "arcane", 80, on_shield="impact"),
    prof({"entity": "minecraft:shulker_bullet"}, "energy", 8),
    prof({"entity": "minecraft:llama_spit"}, "fluid", 1),
    prof({"entity": "minecraft:snowball"}, "kinetic", 0.5),
    prof({"entity": "minecraft:egg"}, "kinetic", 0.5),
    prof({"entity": "minecraft:ender_pearl"}, "kinetic", 1),
    prof({"entity": "minecraft:potion"}, "fluid", 2),
    prof({"entity": "minecraft:firework_rocket"}, "explosive", 30, on_shield="impact"),
    prof({"entity": "minecraft:wind_charge"}, "impact", 6, on_shield="impact"),
    prof({"entity": "minecraft:breeze_wind_charge"}, "impact", 8, on_shield="impact"),
]})
put(D("bulwark/projectile_profile/createbigcannons.json"), {"schema": 1, "profiles": [
    prof({"class": "rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile"}, "piercing", 300,
         speed_reference=5.0, speed_exponent=1.0, on_shield="detonate"),
    prof({"class": "rbasamoyai.createbigcannons.munitions.autocannon.AbstractAutocannonProjectile"}, "kinetic", 30,
         speed_reference=5.0, speed_exponent=1.0, on_shield="stop", max_reflections=0),
    prof({"entity": "createbigcannons:he_shell"}, "explosive", 250, priority=10),
    prof({"entity": "createbigcannons:ap_shell"}, "piercing", 450, priority=10, speed_reference=5.0, speed_exponent=1.0),
    prof({"entity": "createbigcannons:ap_shot"}, "piercing", 450, priority=10, speed_reference=5.0, speed_exponent=1.0),
    prof({"entity": "createbigcannons:shrapnel_shell"}, "shrapnel", 240, priority=10),
    prof({"entity": "createbigcannons:smoke_shell"}, "kinetic", 5, priority=10),
    prof({"entity": "createbigcannons:fluid_shell"}, "fluid", 60, priority=10),
    prof({"entity": "createbigcannons:drop_mortar_shell"}, "explosive", 250, priority=10),
    prof({"entity": "createbigcannons:flak_autocannon"}, "shrapnel", 30, priority=10, on_shield="detonate", max_reflections=0),
    prof({"entity": "createbigcannons:machine_gun_bullet"}, "kinetic", 10, priority=10, on_shield="stop", max_reflections=0),
    prof({"class": "com.dsvv.cbcat.cannon.heavy_autocannon.munitions.AbstractHeavyAutocannonProjectile"}, "kinetic", 60,
         speed_reference=5.0, speed_exponent=1.0, on_shield="stop", max_reflections=0),
]})
put(D("bulwark/projectile_profile/other_mods.json"), {"schema": 1, "profiles": [
    prof({"class": "com.nukateam.ntgl.common.foundation.entity.ProjectileEntity"}, "kinetic", 8, on_shield="stop", max_reflections=0),
    prof({"class": "com.nukateam.ntgl.common.foundation.entity.LaserProjectile"}, "energy", 10, priority=10),
    prof({"class": "com.nukateam.ntgl.common.foundation.entity.ContinuousLaserProjectile"}, "thermal", 4, priority=10),
    prof({"class": "com.nukateam.ntgl.common.foundation.entity.TeslaProjectile"}, "energy", 14, priority=10),
    prof({"class": "com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity"}, "kinetic", 6),
    prof({"class": "net.mehvahdjukaar.supplementaries.common.entities.CannonBallEntity"}, "kinetic", 40),
    prof({"class": "net.mehvahdjukaar.supplementaries.common.entities.BombEntity"}, "explosive", 60),
    prof({"class": "net.mehvahdjukaar.supplementaries.common.entities.SlingshotProjectileEntity"}, "kinetic", 3),
    prof({"class": "immersive_aircraft.entity.bullet.BulletEntity"}, "kinetic", 12),
    prof({"class": "com.jesz.createdieselgenerators.content.tools.ChemicalSprayerProjectileEntity"}, "thermal", 6),
    prof({"class": "com.drmangotea.tfmg.content.items.weapons.explosives.pipe_bomb.PipeBomb"}, "explosive", 40),
    prof({"class": "com.example.cbcenhancedshells.rack.SmallMissileEntity"}, "explosive", 120, on_shield="detonate"),
    prof({"class": "com.example.cbcenhancedshells.rack.ClusterBombletEntity"}, "explosive", 40, on_shield="detonate", max_reflections=0),
    prof({"class": "com.example.cbcenhancedshells.rocket.RocketEntity"}, "explosive", 200, priority=10, on_shield="detonate"),
    prof({"class": "com.nukateam.ntgl.common.foundation.entity.MissileEntity"}, "explosive", 120, priority=10, on_shield="detonate"),
]})

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from compat_profiles import profiles as _compat_profiles
put(D("bulwark/projectile_profile/compat_more.json"), {"schema": 1, "profiles": _compat_profiles()})

for _af in sorted(_glob.glob(os.path.join(_TOOLS, "assets_extra", "*.py"))):
    with open(_af, encoding="utf-8") as _fh:
        exec(compile(_fh.read(), _af, "exec"), globals())

BUS_CONNECTABLES = [
    "field_dynamo", "integrity_matrix", "regenerator_coil", "radiator_fins", "flywheel_capacitor",
    "signal_interface", "creative_field_cell", "threat_relay", "frequency_modulator", "pattern_projector",
    "field_link", "field_energy_port", "shape_lens", "field_impact_sensor", "sector_distributor",
    "field_architect_table", "lightning_collector", "overcharge_coil", "field_analyzer",
    "shield_generator_part",
]
put(D("tags/block/field_bus_connectable.json"), {
    "replace": False,
    "values": ["%s:%s" % (NS, block) for block in BUS_CONNECTABLES],
})

print("wrote %d files (%d Blockbench-owned models left alone)" % (written, skipped))
