import json
import os
import sys

if "--force" not in sys.argv:
    sys.exit("gen_manual.py writes shipped files that have since been edited by hand (standalone build, 0.11.0-sa.3). "
             "See docs/maintainer/generators.md: run it with --force into a scratch folder and compare first.")
sys.argv = [a for a in sys.argv if a != "--force"]

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from shapes_roster import TYPES as SHIELD_TYPES, COVERAGE_TEXT, DISABLED as _DISABLED_TYPES

HIDDEN_FLAG = "%s:disabled_shield_types" % "create_bulwark"

NS = "create_bulwark"
BOOK = "field_manual"
ROOT = sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"
n = 0


def put(rel, obj):
    global n
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")
    n += 1


put("data/%s/patchouli_books/%s/book.json" % (NS, BOOK), {
    "name": "create_bulwark.book.name",
    "landing_text": "create_bulwark.book.landing",
    "version": 1,
    "i18n": True,
    "use_resource_pack": True,
    "model": "patchouli:book_brown",
    "book_texture": "patchouli:textures/gui/book_brown.png",
    "show_progress": False,
    "creative_tab": "%s:main" % NS,
})

CATEGORIES = {
    "basics": (("Getting started", "Empezar"), "create_bulwark:field_bus", 0),
    "modules": (("Modules", "Módulos"), "create_bulwark:field_dynamo", 1),
    "mechanics": (("How the field behaves", "Cómo se comporta el campo"), "create_bulwark:integrity_matrix", 2),
    "control": (("Control and automation", "Control y automatización"), "create_bulwark:signal_interface", 3),
    "shapes": (("Shield types", "Tipos de escudo"), "create_bulwark:shape_lens", 4),
}
CAT_DESC = {
    "basics": ("Build your first Bulwark shield.", "Monta tu primer escudo Bulwark."),
    "modules": ("Every block you can connect to a core.", "Cada bloque que puedes conectar a un núcleo."),
    "mechanics": ("Integrity, collapse, resonance, heat and damage.", "Integridad, colapso, resonancia, calor y daño."),
    "control": ("Redstone, cockpits, displays and radar.", "Redstone, cabinas, pantallas y radar."),
    "shapes": ("Change the shape of the field: every type has strengths and weaknesses.",
               "Cambia la forma del campo: cada tipo tiene ventajas y desventajas."),
}

ENTRIES = {
    "first_shield": ("basics", "create_bulwark:field_bus", None, 0, [
        ("A $(item)Shield Generator$() is the $(thing)core$(). Connect $(item)Field Bus$() to it and touch the bus with modules: they join the core's $(thing)assembly$().",
         "Un $(item)Generador de escudo$() es el $(thing)núcleo$(). Conéctale $(item)Bus de campo$() y toca el bus con módulos: se unen al $(thing)ensamblaje$() del núcleo."),
        ("Minimum shield:$(br)1. Generator + redstone signal.$(br)2. Field Bus.$(br)3. $(item)Field Dynamo$() on a shaft at 32 RPM or more.$(br)4. $(item)Integrity Matrix$().$(br)5. FE into the generator.$(br2)No crystals needed.",
         "Escudo mínimo:$(br)1. Generador + señal de redstone.$(br)2. Bus de campo.$(br)3. $(item)Dinamo de campo$() en un eje a 32 RPM o más.$(br)4. $(item)Matriz de integridad$().$(br)5. FE al generador.$(br2)No hacen falta cristales."),
        ("Wear $(item)Engineer's Goggles$() and look at the generator or any module: state, integrity, Pulse, temperature and plain-language warnings with the fix.",
         "Ponte las $(item)Gafas de ingeniero$() y mira el generador o cualquier módulo: estado, integridad, pulso, temperatura y avisos que dicen cómo arreglar cada problema."),
        ("Everything is done in the world: goggles to read the field, the $(item)Field Architect's Table$() to change it, and redstone, Field Links or a computer to automate it.",
         "Todo se hace en el mundo: las gafas para leer el campo, la $(item)Mesa del arquitecto de campo$() para cambiarlo, y redstone, Enlaces de campo o un ordenador para automatizarlo."),
    ]),
    "field_bus": ("modules", "create_bulwark:field_bus", "create_bulwark:field_bus", 0, [
        ("Conduit that links modules to a core. Modules touching the bus or the core join it. A module belongs to one core only.",
         "Conducto que une módulos a un núcleo. Los módulos que tocan el bus o el núcleo se unen. Cada módulo pertenece a un solo núcleo."),
    ]),
    "field_energy_port": ("modules", "create_bulwark:field_energy_port", "create_bulwark:field_energy_port", 8, [
        ("Use: place the port touching the Shield Generator or a Field Bus connected to it. Connect an FE cable or battery to any side. The port only receives FE; it cannot output or extract energy. Set the value box to choose this port's maximum intake per tick; 0 disables intake. Each port has an independent limit, separate from the generator/Field Bus shared 100,000 FE/t allowance; several ports can accept from separate sources in parallel. The server-configured cap is up to 1,000,000 FE/t by default, but actual transfer never exceeds the connected source's output or the reserve's free capacity. Current available sources may not reach that maximum: the port sets an input limit, it does not create power. Use it for a separate FE connection, multiple sources, or a compatible higher-output source. It adds no storage; the shared reserve holds up to 30 seconds of calculated maintenance.",
         "Uso: coloca el puerto tocando el Generador de escudo o un Bus de campo conectado a él. Conecta un cable o una batería de FE a cualquier lado. El puerto solo recibe FE: no puede extraerla ni enviarla. El selector fija la entrada máxima de este puerto por tick; 0 desactiva la entrada. Cada puerto tiene un límite independiente del cupo compartido de 100.000 FE/t del Generador/Bus; varios puertos pueden aceptar energía de fuentes distintas en paralelo. El límite configurado por el servidor llega a 1.000.000 FE/t por defecto, pero el caudal real nunca supera lo que entrega la fuente conectada ni el espacio libre de la reserva. Las fuentes disponibles actualmente quizá no alcancen ese máximo: el puerto limita la entrada, no genera energía. Úsalo para conectar una fuente FE por separado, combinar varias o conectar una fuente compatible de mayor salida. No añade almacén; la reserva compartida equivale a hasta 30 segundos de mantenimiento calculado."),
        ("With Goggles, Input limit is the configured maximum; Received is the average FE accepted per tick during the last second; Field reserve is the shield's stored FE and capacity. FE fills while the field is off, but a full reserve accepts no more. When active, FE pays field maintenance and the generator's own burn; neither outbound shots nor other actions consume FE.",
         "Con las gafas, «Límite de entrada» es el máximo configurado; «Recibido» es la media de FE aceptada por tick durante el último segundo; «Reserva del campo» muestra la FE almacenada y la capacidad. La FE se acumula con el campo apagado, pero la reserva llena no acepta más. Al activarse, la FE paga el mantenimiento del campo y la quema del generador; los disparos salientes y las demás acciones no gastan FE."),
    ]),
    "field_dynamo": ("modules", "create_bulwark:field_dynamo", "create_bulwark:field_dynamo", 1, [
        ("Turns rotation into $(thing)Pulse$() (FC): 0.5 FC/t per RPM (10 FC/s per RPM), using 8 SU of stress per RPM. Below 32 RPM, or overstressed, it stops. Pulse powers outbound shots, Bubble's Rebound, pushes and regeneration.",
         "Convierte rotación en $(thing)pulso$() (FC): 0,5 FC/t por RPM (10 FC/s por RPM), con 8 SU de estrés por RPM. Por debajo de 32 RPM o con sobreesfuerzo, se para. El pulso paga disparos salientes, el Rebote de la Burbuja, empujes y regeneración."),
    ]),
    "integrity_matrix": ("modules", "create_bulwark:integrity_matrix", "create_bulwark:integrity_matrix", 2, [
        ("Gives the field 1,000 integrity. Every hit spends integrity; at 0 the field collapses. Without a matrix the field works like the base mod.",
         "Da 1.000 de integridad al campo. Cada impacto gasta integridad; a 0 el campo colapsa. Sin matriz, el campo funciona como el mod base."),
    ]),
    "regenerator_coil": ("modules", "create_bulwark:regenerator_coil", "create_bulwark:regenerator_coil", 3, [
        ("Speeds up regeneration (up to 4 coils). Regen starts 3 s after the last hit, is fastest around half integrity and costs 2 FC per point by default. Regeneration competes with shots and pushes for Pulse.",
         "Acelera la regeneración (hasta 4 bobinas). Empieza 3 s después del último impacto, es más rápida a media integridad y cuesta 2 FC por punto por defecto. La regeneración compite con disparos y empujes por el pulso."),
    ]),
    "radiator_fins": ("modules", "create_bulwark:radiator_fins", "create_bulwark:radiator_fins", 4, [
        ("Cools the coils. Each face open to the air cools more, so don't bury them.",
         "Enfría las bobinas. Cada cara al aire enfría más, así que no las entierres."),
    ]),
    "flywheel_capacitor": ("modules", "create_bulwark:flywheel_capacitor", "create_bulwark:flywheel_capacitor", 5, [
        ("Stores 20,000 Pulse (FC) per capacitor for bursts and when the shafts stop. Capacity is 2,000 FC in the core plus 20,000 FC per capacitor.",
         "Guarda 20.000 FC por condensador para picos y cuando paran los ejes. La capacidad es 2.000 FC en el núcleo más 20.000 FC por condensador."),
    ]),
    "signal_interface": ("modules", "create_bulwark:signal_interface", "create_bulwark:signal_interface", 6, [
        ("A comparator reads integrity (0-15). In $(thing)level mode$(), redstone holds the field in standby while it is powered. Other controls or a lack of resources can still keep the field down.",
         "Un comparador lee la integridad (0-15). En $(thing)modo nivel$(), la señal mantiene el campo en espera mientras está activa. Otros controles o la falta de recursos pueden impedir que se levante."),
        ("Sneak-use with an empty hand to switch to $(thing)pulse mode$(). Wire a button to this Interface. Its latch takes the place of the generator's held redstone signal. Each press flips it. Empty-hand use also flips it.",
         "Interactúa agachado con la mano vacía para seleccionar el $(thing)modo pulso$(). Conecta un botón a la interfaz. El modo pulso sustituye la señal permanente del generador. Cada pulsación cambia su estado. También puedes cambiarlo con la mano vacía."),
    ]),
    "threat_relay": ("modules", "create_bulwark:threat_relay", "create_bulwark:threat_relay", 7, [
        ("Place it touching a $(item)Create Radar$() Network Controller (or a radar or monitor of that network) and on the Field Bus. Hostiles in 128 blocks raise the field; with only friendlies, or nobody for 30 s, the field goes to standby.",
         "Colócalo tocando un Controlador de red de $(item)Create Radar$() (o un radar o monitor de esa red) y en el Bus de campo. Los hostiles a 128 bloques levantan el campo; con solo aliados, o nadie durante 30 s, el campo pasa a espera."),
    ]),
    "frequency_modulator": ("modules", "create_bulwark:frequency_modulator", "create_bulwark:frequency_modulator", 8, [
        ("Right-click its upper half with an item and its lower half with another: that pair is the field's $(thing)frequency$(). Shots fired from inside another field on the same frequency pass without damage if this field accepts that field's owner and, when it is known, whoever fired: you, your allies and the people this field trusts.",
         "Haz clic derecho en su mitad de arriba con un objeto y en la de abajo con otro: ese par es la $(thing)frecuencia$() del campo. Los disparos hechos desde dentro de otro campo con la misma frecuencia pasan sin hacer daño si este campo acepta a su dueño y, cuando se conoce, a quien dispara: tú, tus aliados y la gente en la que confía este campo."),
        ("Known crystals have a role without being consumed: one $(item)Amethyst Shard$() raises maximum integrity by 10 %, while Rose Quartz raises regeneration by 10 %. They remain in the modulator and also keep its frequency.",
         "Los cristales conocidos tienen un uso sin consumirse: una $(item)Esquirla de amatista$() sube un 10 % la integridad máxima, y el Cuarzo rosa sube un 10 % la regeneración. Quedan en el modulador y mantienen su frecuencia."),
    ]),
    "module_limit": ("modules", "create_bulwark:integrity_matrix", None, 10, [
        ("$(thing)Module limit$(): each core accepts 24 modules by default. Modules above the limit are ignored. Remove extra modules or raise the server limit; shape and style configuration is kept on the core.",
         "$(thing)Límite de módulos$(): cada núcleo acepta 24 módulos por defecto. Los módulos por encima del límite se ignoran. Retira módulos de sobra o aumenta el límite del servidor; la configuración de forma y aspecto se conserva en el núcleo."),
    ]),
    "pattern_projector": ("modules", "create_bulwark:pattern_projector", "create_bulwark:pattern_projector", 9, [
        ("Decides how the field $(thing)looks$(): put a $(item)Style Card$() in it and the field takes the card's style. Colour, intensity, speed and texture scale (look only) are set at the $(item)Field Architect's Table$(), $(thing)Look$() tab. Sneak and right-click with an empty hand to take the card out.",
         "Decide el $(thing)aspecto$() del campo: mete una $(item)Tarjeta de estilo$() y el campo toma el estilo de la tarjeta. El color, la intensidad, la velocidad y la escala de textura (solo aspecto) se ajustan en la $(item)Mesa del arquitecto de campo$(), pestaña $(thing)Aspecto$(). Agachado y con la mano vacía, sacas la tarjeta."),
    ]),
    "custom_looks": ("control", "create_bulwark:style_card", None, 2, [
        ("$(thing)Your own looks$(): open the $(item)Field Architect's Table$(), $(thing)Look$() tab. Pick a colour, the intensity, the speed and the texture scale (look only; the shield's size is in the Shape tab); the style too, unless a $(item)Pattern Projector$() gives it with its card.",
         "$(thing)Tus propios aspectos$(): abre la $(item)Mesa del arquitecto de campo$(), pestaña $(thing)Aspecto$(). Elige color, intensidad, velocidad y escala de textura (solo aspecto; el tamaño del escudo está en la pestaña Forma); también el estilo, salvo que lo dé la tarjeta de un $(item)Proyector de patrones$()."),
        ("$(thing)Share a look$(): in the table's Look tab, $(thing)Copy code$() gives a code; $(thing)Paste code$() it at another table, or send it to a friend, to get the same field. Modpacks can add styles of their own: they show up next to the built-in ones.",
         "$(thing)Compartir un aspecto$(): en la pestaña Aspecto de la mesa, $(thing)Copiar código$() da un código; $(thing)Pégalo$() en otra mesa, o pásaselo a un amigo, para tener el mismo campo. Los modpacks pueden añadir estilos propios: salen junto a los de serie."),
    ]),
    "integrity": ("mechanics", "create_bulwark:integrity_matrix", None, 0, [
        ("$(thing)States$(): Online above 50 %, Strained 25-50 %, Critical below 25 % (the field flickers red).$(br2)A hit bigger than what is left goes partly through and the field $(thing)collapses$().",
         "$(thing)Estados$(): Activo por encima del 50 %, Forzado 25-50 %, Crítico por debajo del 25 % (el campo parpadea en rojo).$(br2)Un impacto mayor que lo que queda pasa en parte y el campo $(thing)colapsa$()."),
        ("$(thing)Collapse$(): 10 s lockout, +5 s per collapse in the last 2 minutes (max 60 s). Then a 6 s $(thing)cold start$() to 10 %: visible but leaky.",
         "$(thing)Colapso$(): 10 s de bloqueo, +5 s por cada colapso en los últimos 2 minutos (máx. 60 s). Después 6 s de $(thing)arranque en frío$() hasta el 10 %: visible pero con fugas."),
    ]),
    "resonance": ("mechanics", "minecraft:amethyst_shard", None, 1, [
        ("$(thing)Dual resonance$(): feed the core with rotation $(l)and$() a crystal/fuel/FE source at the same time. It gives $(thing)x1.75$() integrity and regenerates $(thing)x1.5$(). A fuel/FE source without rotation gives half regen.",
         "$(thing)Resonancia dual$(): alimenta el núcleo con rotación $(l)y$() una fuente de cristales, combustible o FE a la vez. Da $(thing)x1,75$() de integridad y regenera $(thing)x1,5$(). Combustible/FE sin rotación da la mitad de regeneración."),
    ]),
    "heat": ("mechanics", "create_bulwark:radiator_fins", None, 2, [
        ("Coils heat up with load and hits (lasers and fire much more than arrows). Warm 90 °C: slower regen. Hot 140 °C: no regen, -20 % max. Overheat 190 °C for 5 s, or 240 °C: collapse.",
         "Las bobinas se calientan con la carga y los impactos (láseres y fuego mucho más que flechas). Templado 90 °C: regenera menos. Caliente 140 °C: no regenera, -20 % de máximo. Sobrecalentado 190 °C durante 5 s, o 240 °C: colapso."),
    ]),
    "damage": ("mechanics", "minecraft:arrow", None, 3, [
        ("Each projectile has a damage type: kinetic, explosive, piercing, thermal, energy, shrapnel… Big Cannons shells, Gunsmithing bullets and vanilla projectiles all have profiles. Hits at a shallow angle do less damage.",
         "Cada proyectil tiene un tipo de daño: cinético, explosivo, perforante, térmico, energía, metralla… Los proyectiles de Big Cannons, las balas de Gunsmithing y los de vanilla tienen perfil. Los impactos de refilón hacen menos daño."),
    ]),
    "cockpit": ("control", "create_bulwark:signal_interface", None, 0, [
        ("$(thing)Cockpit control$() (no code needed):$(br)- On/off: a Redstone Link receiver next to the generator.$(br)- Standby: a receiver next to a Signal Interface.$(br)Bind them to Aeroworks keypads, Tweaked Controllers, Linked Controllers or Create Connected levers.",
         "$(thing)Control desde cabina$() (sin código):$(br)- Encender/apagar: un receptor de Redstone Link junto al generador.$(br)- Espera: un receptor junto a una Interfaz de señales.$(br)Enlázalos con teclados de Aeroworks, Tweaked Controllers, mandos de Create o palancas de Create Connected."),
        ("$(thing)Drive By Wire$(): run a cable from your cockpit hub to the generator or the Signal Interface.$(br2)$(thing)Feedback$(): a Display Link on the generator or the Signal Interface shows integrity, state, Pulse, temperature, the sector map or the passage rules on nixie tubes or display boards.",
         "$(thing)Drive By Wire$(): lleva un cable desde el hub de la cabina al generador o a la Interfaz de señales.$(br2)$(thing)Respuesta$(): un Display Link en el generador o en la Interfaz muestra integridad, estado, carga, temperatura, el mapa de sectores o las reglas de paso en tubos nixie o pantallas."),
    ]),
    "impact_sensor": ("control", "create_bulwark:field_impact_sensor", "create_bulwark:field_impact_sensor", 4, [
        ("The $(item)Field Impact Sensor$() joins the Field Bus and gives a $(thing)redstone signal$() whenever its field is hit: alarms, blast doors, turrets, lights. Comparators read it too, and a Redstone Link carries it anywhere.",
         "El $(item)Sensor de impactos del campo$() se une al Bus de campo y da una $(thing)señal de redstone$() cada vez que golpean su campo: alarmas, compuertas, torretas, luces. También lo leen los comparadores, y un Redstone Link lo lleva a cualquier parte."),
        ("Empty hand: change the mode. $(thing)Pulse$(): a short signal per hit, 15 for a hit of a tenth of the field or more. $(thing)Alarm$(): stays on 5 s after the last hit. $(thing)Directional$(): only the face toward the side that was hit lights up.",
         "Mano vacía: cambia el modo. $(thing)Pulso$(): una señal corta por impacto, 15 si el golpe se lleva una décima del campo o más. $(thing)Alarma$(): sigue encendido 5 s tras el último impacto. $(thing)Direccional$(): solo se enciende la cara hacia el lado golpeado."),
    ]),
    "radar": ("control", "create_bulwark:threat_relay", None, 1, [
        ("$(thing)Radar auto-shield$(): Radar → Network Controller with an Identification Filter listing your transponder codes → Threat Relay touching it → Field Bus → core. Friends never raise the field; hostiles do.",
         "$(thing)Escudo automático por radar$(): radar → Controlador de red con un Filtro de identificación con tus códigos de transpondedor → Relé de amenazas tocándolo → Bus de campo → núcleo. Los aliados nunca levantan el campo; los hostiles sí."),
    ]),
}

ENTRIES["shape_lens"] = ("shapes", "create_bulwark:shape_lens", "create_bulwark:shape_lens", 0, [
    ("Put a $(item)Shape Lens$() with a $(item)Shape Card$() on the Field Bus to give the field its $(thing)shield type$(): the card sets the type. Without a lens with a card the type cannot be changed. Sneak + right-click takes the card out.",
     "Pon una $(item)Lente de forma$() con una $(item)Tarjeta de forma$() en el Bus de campo para darle al campo su $(thing)tipo de escudo$(): la tarjeta fija el tipo. Sin lente con tarjeta no se puede cambiar el tipo. Agachado + clic derecho saca la tarjeta."),
    ("The three shield types surround what they protect, so the lens has no direction to set. With no lens, the generator keeps its own dome, or its hull on a ship.",
     "Los tres tipos de escudo rodean lo que protegen, así que la lente no tiene dirección que ajustar. Sin lente, el generador mantiene su cúpula, o su envolvente en una nave."),
    ("No type is best at everything. Goggles on the lens or the generator show the type, what it protects and, on ships, how much of the ship it covers. Sneak with goggles for the numbers.",
     "Ningún tipo es el mejor en todo. Las gafas sobre la lente o el generador muestran el tipo, qué protege y, en naves, cuánto de la nave cubre. Agáchate con las gafas para ver las cifras."),
])
for _i, _t in enumerate(SHIELD_TYPES):
    _cov = COVERAGE_TEXT[_t["coverage"]]
    _where = (" Ground only." if _t["ship"] == "none" else " Ships only." if _t["ground"] == "none" else "",
              " Solo en tierra." if _t["ship"] == "none" else " Solo en naves." if _t["ground"] == "none" else "")
    ENTRIES["type_" + _t["id"]] = ("shapes", "create_bulwark:shape_card", None, 10 + _i, [
        ("$(thing)Protects$(): %s.%s$(br2)$(2)+ %s$()$(br2)$(4)- %s$()" % (_cov[0], _where[0], _t["en"][1], _t["en"][2]),
         "$(thing)Protege$(): %s.%s$(br2)$(2)+ %s$()$(br2)$(4)- %s$()" % (_cov[1], _where[1], _t["es"][1], _t["es"][2])),
    ])
ENTRIES["architect_table"] = ("shapes", "create_bulwark:field_architect_table", "create_bulwark:field_architect_table", 1, [
    ("The $(item)Field Architect's Table$() edits its field with buttons and sliders. $(thing)Look$(): style, colour, intensity, speed, texture scale (look only). $(thing)Shape$(): the shield's radius, size and strength (the shield type comes from the Shape Lens card). $(thing)Passage$() and $(thing)Sides$(): see the next pages. Connect it to the Field Bus; on its own it says how.",
     "La $(item)Mesa del arquitecto de campo$() edita su campo con botones y deslizadores. $(thing)Aspecto$(): estilo, color, intensidad, velocidad, escala de textura (solo aspecto). $(thing)Forma$(): radio, tamaño y fuerza del escudo (el tipo de escudo lo da la tarjeta de la Lente de forma). $(thing)Paso$() y $(thing)Lados$(): mira las páginas siguientes. Conéctala al Bus de campo; sola te dice cómo."),
    ("Turn on $(thing)Live$() to see every change on the real field at once. Everything you apply is kept by the field itself (on its Shield Generator), so adding or removing modules never loses it. The look works with or without a Pattern Projector.",
     "Activa $(thing)En vivo$() para ver cada cambio en el campo real al momento. Todo lo que aplicas lo guarda el propio campo (en su Generador de escudo), así que añadir o quitar módulos nunca lo pierde. El aspecto funciona con o sin Proyector de patrones."),
    ("$(thing)Sides$() tab: open any side of the field on purpose (the bottom to land a ship, one side as a door), see what each side has left, and read the $(thing)last hits$(): what hit the field, how hard, and whether it got through. A side button acts at once, like a lever.",
     "Pestaña $(thing)Lados$(): abre a propósito cualquier lado del campo (el de abajo para aterrizar una nave, uno como puerta), mira lo que le queda a cada lado y lee los $(thing)últimos golpes$(): qué golpeó el campo, con cuánta fuerza y si pasó. Un botón de lado actúa al momento, como una palanca."),
    ("Open $(thing)Overview$() and choose $(thing)Field access$(). As the owner, invite an online player by name to edit this field. Invited players can adjust it and swap cards. Use $(thing)Revoke$() to withdraw access, even if they are offline. Owners manage their own list.",
     "En $(thing)Resumen$(), abre $(thing)Acceso al campo$(). Como dueño, invita por nombre a un jugador en línea. Podrá editar este campo e intercambiar tarjetas. Pulsa $(thing)Revocar$() para retirarle el permiso, aunque esté desconectado. Cada dueño gestiona su propia lista."),
])
ENTRIES["sectors"] = ("shapes", "minecraft:compass", None, 3, [
    ("When the server splits fields into $(thing)sectors$(), a field has six sides: fore (where the Shape Lens points), aft, port, starboard, top and bottom. Each holds a sixth of the integrity. The goggles and the table's Sides tab show every side.",
     "Cuando el servidor divide los campos en $(thing)sectores$(), un campo tiene seis lados: proa (hacia donde mira la Lente de forma), popa, babor, estribor, arriba y abajo. Cada uno guarda una sexta parte de la integridad. Las gafas y la pestaña Lados de la mesa muestran todos los lados."),
    ("A side that runs out $(thing)opens$(): shots go through there while the rest holds, and half of the excess spills to its neighbours. Integrity slowly flows to the side being hit; a broken side closes again once regeneration refills it. All six down = collapse.",
     "Un lado que se agota $(thing)se abre$(): por ahí pasan los disparos mientras el resto aguanta, y la mitad del exceso se reparte a sus vecinos. La integridad fluye poco a poco hacia el lado golpeado; un lado roto se cierra cuando la regeneración lo rellena. Los seis caídos = colapso."),
    ("$(thing)Gates$(): a side can also be opened on purpose, for example the bottom to land or dock a ship. It lets everything through and costs nothing, with or without sectors. Open it on the $(item)Field Architect's Table$() ($(thing)Sides$() tab), or with a $(item)Field Link$() on an Open side channel while its signal is on.",
     "$(thing)Compuertas$(): también se puede abrir un lado a propósito, por ejemplo el de abajo para aterrizar o atracar una nave. Deja pasar todo y no gasta nada, haya sectores o no. Ábrelo en la $(item)Mesa del arquitecto de campo$() (pestaña $(thing)Lados$()), o con un $(item)Enlace de campo$() en un canal de Abrir lado mientras su señal esté encendida."),
])
ENTRIES["ship_cover"] = ("shapes", "minecraft:compass", None, 2, [
    ("On an assembled ship, $(thing)Dome$() leaves the underside open and $(thing)Bubble$() covers all sides. Both fit the measured structure. With no card the ship uses $(thing)Hull Skin$(). On the ground the default is Dome.",
     "En una nave ensamblada la $(thing)Cúpula$() deja abierta la base y la $(thing)Burbuja$() cubre todos los lados. Ambas se ajustan a la estructura. Sin tarjeta, la nave usa $(thing)Piel de casco$(). En tierra se usa Cúpula."),
    ("Hull Skin follows exterior blocks. Wheels, tools and exposed fittings may extend outside it. Check the bridge, doors and working parts after rebuilding. The hull margin for a fitted Dome or Bubble does not move this skin.",
     "La Piel de casco sigue los bloques exteriores. Ruedas, herramientas y piezas expuestas pueden sobresalir. Revisa el puente, las puertas y las piezas móviles tras reconstruir. El margen para Cúpula y Burbuja no desplaza la piel."),
])

NAMES = {
    "first_shield": ("Your first shield", "Tu primer escudo"),
    "field_bus": ("Field Bus", "Bus de campo"),
    "field_energy_port": ("Field Energy Port", "Puerto de energía del campo"),
    "field_dynamo": ("Field Dynamo", "Dinamo de campo"),
    "integrity_matrix": ("Integrity Matrix", "Matriz de integridad"),
    "regenerator_coil": ("Regenerator Coil", "Bobina regeneradora"),
    "radiator_fins": ("Radiator Fins", "Aletas de radiador"),
    "flywheel_capacitor": ("Flywheel Capacitor", "Condensador de volante"),
    "signal_interface": ("Signal Interface", "Interfaz de señales"),
    "threat_relay": ("Threat Relay", "Relé de amenazas"),
    "frequency_modulator": ("Frequency Modulator", "Modulador de frecuencia"),
    "pattern_projector": ("Pattern Projector", "Proyector de patrones"),
    "module_limit": ("Module limit", "Límite de módulos"),
    "custom_looks": ("Custom looks", "Aspectos propios"),
    "integrity": ("Integrity and collapse", "Integridad y colapso"),
    "resonance": ("Dual resonance", "Resonancia dual"),
    "heat": ("Coil temperature", "Temperatura de bobinas"),
    "damage": ("Damage types", "Tipos de daño"),
    "cockpit": ("Cockpit control", "Control desde cabina"),
    "radar": ("Radar auto-shield", "Escudo automático por radar"),
    "impact_sensor": ("Field Impact Sensor", "Sensor de impactos del campo"),
    "sectors": ("Field sectors", "Sectores del campo"),
    "shape_lens": ("Shape Lens", "Lente de forma"),
    "architect_table": ("Field Architect's Table", "Mesa del arquitecto de campo"),
    "ship_cover": ("Shields on ships", "Escudos en naves"),
}
for _t in SHIELD_TYPES:
    NAMES["type_" + _t["id"]] = (_t["en"][0], _t["es"][0])
ENTRIES["field_link"] = ("control", "create_bulwark:field_link", "create_bulwark:field_link", 5, [
    ("The $(item)Field Link$() joins the Field Bus like any module and has Create's two $(thing)frequency slots$() on its front: put two items in them, exactly like a Redstone Link. The dial under the slots chooses what the link $(thing)carries$().",
     "El $(item)Enlace de campo$() se une al Bus de campo como cualquier módulo y lleva en el frente las dos $(thing)ranuras de frecuencia$() de Create: pon dos objetos, igual que en un Redstone Link. El selector de debajo elige qué $(thing)lleva$() el enlace."),
    ("$(thing)It listens$() for a signal: Standby, Enable (the field only runs while it is on), Size (0 = the lens size, 1-15 = x0.5 to x3), Style (0 = the projector's, 1-11 = the built-in styles), Shield type (0 = the lens type, 1-13 = the types in manual order), Strength, Landing mode and Open side.",
     "$(thing)Escucha$() una señal: Espera, Activar (el campo solo funciona mientras esté encendido), Tamaño (0 = el de la lente, 1-15 = x0,5 a x3), Estilo (0 = el del proyector, 1-11 = los estilos de serie), Tipo de escudo (0 = el de la lente, 1-13 = los tipos en el orden del manual), Fuerza, Modo aterrizaje y Abrir lado."),
    ("$(thing)It sends$() a signal: integrity 0-15, online, strained, critical, collapsed, a pulse per hit, coil temperature, stored charge, hostile on radar and how close it is (15 = on top of you). Goggles show what the signal means and its range; comparators read it too.",
     "$(thing)Envía$() una señal: integridad 0-15, activo, forzado, crítico, colapsado, un pulso por impacto, temperatura de bobinas, pulso almacenado, hostil en el radar y lo cerca que está (15 = encima). Las gafas dicen qué significa la señal y su rango; los comparadores también la leen."),
    ("Cockpit: a Linked Controller button on the Enable frequency raises the shield; an analog lever on Size grows it; a Field Link sending Critical lights an alarm anywhere on the ship.",
     "Cabina: un botón del Mando enlazado en la frecuencia de Activar levanta el escudo; una palanca analógica en Tamaño lo agranda; un Enlace de campo que envía Crítico enciende una alarma en cualquier parte de la nave."),
])
NAMES["field_link"] = ("Field Link", "Enlace de campo")

ENTRIES["passage"] = ("mechanics", "create_bulwark:field_architect_table", None, 20, [
    ("The $(item)Field Architect's Table$() has a $(thing)Passage$() tab: what may cross the field, and which way. Each kind of thing (players, hostile and passive mobs, villagers, items, XP, shots, vehicles, contraptions on carts, falling blocks, TNT) can $(2)pass$(), be $(4)blocked$(), only come $(6)in$() or only go $(6)out$().",
     "La $(item)Mesa del arquitecto de campo$() tiene una pestaña $(thing)Paso$(): qué puede cruzar el campo y en qué sentido. Cada tipo de cosa (jugadores, mobs hostiles y pasivos, aldeanos, objetos, experiencia, disparos, vehículos, artefactos en vagoneta, bloques que caen, TNT) puede $(2)pasar$(), quedar $(4)bloqueado$(), solo $(6)entrar$() o solo $(6)salir$()."),
    ("Things that may not cross bounce back where they came from. $(thing)Shots$() are stopped by speed: slower than the threshold of their direction, they pass. Blocking shots also turns your own shots back in. $(thing)Walk-through$() lets anything slower than it pass: sneak in, runners bounce off.",
     "Lo que no puede cruzar rebota hacia donde venía. Los $(thing)disparos$() se paran según su velocidad: si van más lentos que el umbral de su sentido, pasan. Bloquear los disparos también devuelve hacia dentro los tuyos. $(thing)Atravesar$() deja pasar todo lo que vaya más lento: se entra agachado y quien corre rebota."),
    ("The rules are kept by the generator itself and stay if you remove the table. With no rules the field behaves like plain Shield Generators. A fallen sector lets everything through on its side.",
     "Las reglas las guarda el propio generador y se mantienen aunque quites la mesa. Sin reglas, el campo se comporta como uno normal de Shield Generators. Un sector caído deja pasar todo por su lado."),
])
NAMES["passage"] = ("Passage rules", "Reglas de paso")

ENTRIES["computers"] = ("control", "create_bulwark:signal_interface", None, 6, [
    ("With $(item)CC: Tweaked$(), the Shield Generator, the Signal Interface, the Field Link and the Threat Relay are $(thing)bulwark_field$() peripherals: read the state, integrity, temperature, Pulse and the damage log, and control the field: setStandby, setSize, setStyle, setShieldType. The existing getFieldCharge methods remain as API names.",
     "Con $(item)CC: Tweaked$(), el Generador de escudo, la Interfaz de señales, el Enlace de campo y el Relé de amenazas son periféricos $(thing)bulwark_field$(): lee el estado, la integridad, la temperatura, el pulso y el registro de daños, y da órdenes: setStandby, setSize, setStyle, setShieldType. Los métodos getFieldCharge se conservan como nombres de la API."),
    ("Events: $(thing)bulwark_hit$(), $(thing)bulwark_state$(), $(thing)bulwark_collapse$() and $(thing)bulwark_hostile$(). A computer's settings last while it stays attached, and win over Field Links for size, style and type.$(br2)local f = peripheral.find(\"bulwark_field\")$(br)print(f.getState(), f.getIntegrityPercent())",
     "Eventos: $(thing)bulwark_hit$(), $(thing)bulwark_state$(), $(thing)bulwark_collapse$() y $(thing)bulwark_hostile$(). Las órdenes de un ordenador duran mientras siga conectado, y ganan a los Enlaces de campo en tamaño, estilo y tipo.$(br2)local f = peripheral.find(\"bulwark_field\")$(br)print(f.getState(), f.getIntegrityPercent())"),
])
NAMES["computers"] = ("Computers", "Ordenadores")

ENTRIES["energy"] = ("mechanics", "minecraft:redstone", None, 21, [
    ("$(thing)FE$() pays only continuous field maintenance and the generator's own fuel burn. At the default scale, a radius-8 dome at x1 needs about 199 FE/t (~3,990 FE/s or ~239,000 FE/min) for Bulwark upkeep, plus about 126 FE/t for the base generator at maximum heat. Goggles show the live total using the last measured base burn.",
     "La $(thing)FE$() paga únicamente el mantenimiento continuo del campo y la quema propia del generador. Con la escala predeterminada, una cúpula de radio 8 a x1 necesita unos 199 FE/t (~3.990 FE/s o ~239.000 FE/min) de mantenimiento Bulwark, más unos 126 FE/t del generador base a calor máximo. Las gafas muestran el total actual usando la última quema base medida."),
    ("Goggles show one $(thing)draw$() (holding the field + the generator's burn) against one $(thing)intake$() (every source: generator, Field Bus, Energy Ports), the balance, and how long the FE store lasts. The store holds 30 seconds of the field's full draw; lowering a setting never deletes stored FE.",
     "Las gafas muestran un $(thing)consumo$() (mantener el campo + la quema del generador) frente a una $(thing)entrada$() (todas las fuentes: generador, Bus de campo, Puertos de energía), el balance y cuánto dura el almacén de FE. El almacén guarda 30 segundos del consumo completo del campo; bajar un ajuste nunca borra FE guardada."),
    ("$(thing)When FE runs short$() (Field Architect's Table, Shape tab): $(thing)weaken$() lowers the running strength until the draw fits the intake (default), $(thing)shrink$() makes a ground shield smaller, $(thing)drop sides$() opens one side after another, $(thing)hold$() keeps full strength until the store is empty and then the field falls. You are warned on screen before it happens.",
     "$(thing)Si falta FE$() (Mesa del arquitecto, pestaña Forma): $(thing)debilitar$() baja la fuerza hasta que el consumo cabe en la entrada (por defecto), $(thing)encoger$() hace más pequeño un escudo en el suelo, $(thing)soltar lados$() abre un lado tras otro, $(thing)aguantar$() mantiene la fuerza hasta vaciar el almacén y entonces el campo cae. Un aviso en pantalla te lo dice antes."),
    ("Standby costs 5 % of normal maintenance; reactivating costs 10 seconds of maintenance. $(thing)Pulse priority$(): balanced, regeneration first (shots, reflections and pushes leave the last 30 % of Pulse to healing) or defense first (healing leaves it to them).",
     "La espera cuesta un 5 % del mantenimiento normal; reactivar cuesta 10 segundos de mantenimiento. $(thing)Prioridad del pulso$(): equilibrada, primero regenerar (disparos, reflejos y empujes dejan el último 30 % del pulso para curar) o primero defender (la curación se lo deja a ellos)."),
    ("$(thing)Pulse$() (FC) pays actions: your own shots leaving the field (priced by their damage: 5 % of capacity for an HE shell, less for lighter shots), Bubble's Rebound (about 15 % for reference HE and 34 % for reference AP), pushes and regeneration. Capacity is 2,000 FC in the core plus 20,000 per Flywheel Capacitor. All compete for the same store.",
     "El $(thing)pulso$() (FC) paga acciones: tus disparos que salen del campo (según su daño: 5 % de la capacidad por un proyectil HE, menos los ligeros), el Rebote de la Burbuja (unos 15 % para HE de referencia y 34 % para AP), empujes y regeneración. La capacidad es 2.000 FC en el núcleo más 20.000 por Condensador de volante. Todo compite por el mismo almacén."),
    ("Every outbound shot and paid reflection also adds heat. Radiator Fins and open faces are essential for sustained firing. Resonance boosts integrity by up to 75 % while Pulse stays at or above 25 % of capacity; it turns off below 20 % to prevent rapid toggling.",
     "Cada disparo saliente y reflejo pagado también genera calor. Las Aletas de radiador y sus caras al aire son esenciales para disparar de forma sostenida. La resonancia aumenta la integridad hasta un 75 % mientras el pulso esté al 25 % o más; se apaga por debajo del 20 % para evitar cambios rápidos."),
    ("$(thing)Opacity$() is visual only: it does not add integrity, damage resistance or FE upkeep. Use Shield Strength for power and the shield type for field roles.",
     "La $(thing)opacidad$() es solo visual: no añade integridad, resistencia al daño ni consumo de FE. Usa Fuerza del escudo para potencia y el tipo de escudo para sus roles."),
    ("Shields are $(thing)late-game$() kit: mid-game power holds a small shield, or a normal one only for a fight from an accumulator. Keeping a strong or large field up all the time needs a big power plant.",
     "Los escudos son equipo de $(thing)final de partida$(): con la energía de mitad de partida mantienes uno pequeño, o uno normal solo durante un combate tirando de un acumulador. Tener uno fuerte o grande siempre encendido pide una central grande."),
    ("A Shield Generator $(thing)without$() Bulwark modules is weaker and needs FE too: it switches off when its FE runs short, and it can't hold very large fields. Connect modules to get the full strength.",
     "Un Generador de escudos $(thing)sin$() módulos Bulwark es más débil y también necesita FE: se apaga cuando le falta y no puede sostener campos muy grandes. Conecta módulos para tener toda la fuerza."),
])
NAMES["energy"] = ("Field energy", "Energía del campo")
assert set(NAMES) == set(ENTRIES)

ENTRIES["field_analyzer"] = ("control", "create_bulwark:field_analyzer", "create_bulwark:field_analyzer", 7, [
    ("The $(item)Field Analyzer$() joins the Field Bus like a module but takes $(thing)no slot$(). Its nixie glass shows the field's $(thing)integrity$() and $(thing)state$(), glowing red when the field is critical or locked out.",
     "El $(item)Analizador de campo$() se une al Bus de campo como un módulo pero $(thing)no ocupa ranura$(). Su cristal nixie muestra la $(thing)integridad$() y el $(thing)estado$() del campo, en rojo cuando está crítico o bloqueado."),
    ("Right-click it for the data screen: the last $(thing)60 seconds$() of integrity, Pulse, FE and heat; the $(thing)breach map$() (32 panels, yellow to red as they are stressed, bright red when a breach is open); the $(thing)sector map$(); and the $(thing)damage log$(), newest first, with the side, the source and whether it held.",
     "Clic derecho para la pantalla de datos: los últimos $(thing)60 segundos$() de integridad, pulso, FE y calor; el $(thing)mapa de brechas$() (32 paneles, de amarillo a rojo según su estrés, rojo vivo con una brecha abierta); el $(thing)mapa de sectores$(); y el $(thing)registro de daños$(), lo más nuevo arriba, con el lado, el origen y si aguantó."),
])
NAMES["field_analyzer"] = ("Field Analyzer", "Analizador de campo")

ENTRIES["generator_classes"] = ("basics", "create_bulwark:small_shield_generator", None, 1, [
    ("The normal $(item)Shield Generator$() is the first tier. Bulwark's own generators are $(thing)upgrades$() crafted from it: each runs a full Bulwark field by itself, $(thing)no modules needed$(), and is better than the normal one in every way. Bigger classes cover more ground and take more modules, but need far more power.",
     "El $(item)Generador de escudo$() normal es el primer nivel. Los generadores de Bulwark son $(thing)mejoras$() que se fabrican a partir de él: cada uno mantiene un campo Bulwark completo por sí solo, $(thing)sin módulos$(), y supera al normal en todo. Las clases mayores cubren más terreno y admiten más módulos, pero necesitan mucha más energía."),
    ("$(thing)Cost$(): they burn fuel or FE like the normal generator, and less than it for the same shield. Past the normal generator's 50-block reach the cost grows with the area squared and with the strength, so a city-sized field at full strength needs a power plant of hundreds of millions of FE per tick.",
     "$(thing)Coste$(): queman combustible o FE como el generador normal, y menos que él para el mismo escudo. Más allá de los 50 bloques del normal, el coste crece con el cuadrado del área y con la fuerza, así que un campo del tamaño de una ciudad a plena fuerza necesita una central de cientos de millones de FE por tick."),
    ("$(thing)Collapse$(): when integrity runs out the Bulwark layer drops, but the generator keeps the $(thing)normal shield$() up at the same size until the field is back, so it is never weaker than the generator it replaced. It also starts that way: a few seconds of normal shield, then the full field.",
     "$(thing)Colapso$(): cuando se agota la integridad cae la capa de Bulwark, pero el generador mantiene el $(thing)escudo normal$() al mismo tamaño hasta que el campo vuelve, así que nunca es más débil que el generador que sustituye. También arranca así: unos segundos de escudo normal y luego el campo completo."),
    ("$(thing)Size and strength$() are set at the $(item)Field Architect's Table$(): the radius in blocks within the class's range, and the strength (integrity times the strength, cost rising faster). Modules on a Field Bus still add to it: matrices add integrity, coils regeneration, and so on.",
     "El $(thing)tamaño y la fuerza$() se ajustan en la $(item)Mesa del arquitecto de campo$(): el radio en bloques dentro del rango de la clase, y la fuerza (la integridad se multiplica por la fuerza y el coste sube más deprisa). Los módulos en un Bus de campo siguen sumando: matrices dan integridad, bobinas regeneración, etc."),
])
ENTRIES["small_shield_generator"] = ("basics", "create_bulwark:small_shield_generator", "create_bulwark:small_shield_generator", 2, [
    ("The first upgrade. $(thing)4,000 integrity$() and $(thing)4 %/s$() regeneration paid by its own fuel, strength up to $(thing)x3$(), radius $(thing)1 to 64 blocks$() (8 by default), up to $(thing)8 modules$(). 80 % of the normal generator's burn for the same shield.",
     "La primera mejora. $(thing)4.000 de integridad$() y $(thing)4 %/s$() de regeneración pagada con su propio combustible, fuerza hasta $(thing)x3$(), radio de $(thing)1 a 64 bloques$() (8 por defecto), hasta $(thing)8 módulos$(). Gasta el 80 % que el generador normal para el mismo escudo."),
    ("Craft: a normal $(item)Shield Generator$() in the middle, $(item)Resonant Brass$() in the corners, $(item)Polished Rose Quartz$() on the sides, a $(item)Precision Mechanism$() on top and an $(item)Electron Tube$() below. Power it like the normal one (redstone signal plus fuel or FE). After a collapse it is back in 5 seconds (3 s down, 2 s cold start).",
     "Receta: un $(item)Generador de escudo$() normal en el centro, $(item)Latón resonante$() en las esquinas, $(item)Cuarzo rosa pulido$() a los lados, un $(item)Mecanismo de precisión$() arriba y un $(item)Tubo de electrones$() abajo. Se alimenta como el normal (señal de redstone y combustible o FE). Tras un colapso vuelve en 5 segundos (3 s caído, 2 s de arranque en frío)."),
])
NAMES["generator_classes"] = ("Bulwark generators", "Generadores de Bulwark")
NAMES["small_shield_generator"] = ("Small Shield Generator", "Generador de escudo pequeño")

LANG = {"en_us": 0, "es_es": 1}
for lang, li in LANG.items():
    base = "assets/%s/patchouli_books/%s/%s" % (NS, BOOK, lang)
    for cid, (names, icon, sort) in CATEGORIES.items():
        put("%s/categories/%s.json" % (base, cid), {"name": names[li], "description": CAT_DESC[cid][li], "icon": icon,
                                                    "sortnum": sort})
    for eid, (cat, icon, spot, sort, pages) in ENTRIES.items():
        pl = []
        for i, p in enumerate(pages):
            if i == 0 and spot:
                pl.append({"type": "patchouli:spotlight", "item": spot, "text": p[li]})
            else:
                pl.append({"type": "patchouli:text", "text": p[li]})
        entry = {"name": NAMES[eid][li], "icon": icon, "category": "%s:%s" % (NS, cat), "sortnum": sort, "pages": pl}
        if eid.startswith("type_") and eid[5:] in _DISABLED_TYPES:
            entry["flag"] = HIDDEN_FLAG
        put("%s/entries/%s.json" % (base, eid), entry)

put("data/%s/recipe/field_manual.json" % NS, {
    "type": "minecraft:crafting_shapeless", "category": "misc",
    "ingredients": [{"item": "minecraft:book"}, {"item": "%s:field_coil" % NS}],
    "result": {"id": "patchouli:guide_book", "components": {"patchouli:book": "%s:%s" % (NS, BOOK)}},
    "neoforge:conditions": [{"type": "neoforge:mod_loaded", "modid": "patchouli"}]})
print("wrote %d manual files" % n)
