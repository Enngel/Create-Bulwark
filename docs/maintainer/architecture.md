# Bulwark architecture

Six generator blocks own the same native field simulation. The outer parts route interaction, redstone and automation to a controller. The controller owns configuration, energy, scan state and the field.

- Follow content/generator/BulwarkGeneratorBlockEntity into core/CoreAssembly for server ticks. FieldEnergy resolves the live destination even when cable mods cache a capability. A Field Energy Port owns a rate limit and depends on a valid controller scan.
- Geometry passes through shape/ShapeServer. The ship worker reads immutable snapshots. The field engine, impact hooks and shot sweep enforce passage and damage. Never access a live level on a geometry worker.
- Registration and access checks start at Bulwark and core/FieldAccessService. The Table reads current server values. Edit payloads validate access again. Whitelisting an editor is independent from being able to pass a projectile through a gate.
- ArchitectSession binds all tabs to the original client level, Table block entity and linked generator position. Look and Shape are independent write groups. The server checks the current Table selection and reach on receipt. There is no revision token on the wire, so edits within one group still use the last accepted values.
- A generator's own input checks the live block entity identity. A pipe or cable on a part keeps only its address and resolves the loaded controller on each operation, including simulation. A detached route takes nothing. Fuel and the spent container share one slot.
- visibility/FieldPresence handles distant observers. A local block entity drives the machine animation. A distant field snapshot can provide a boundary without a loaded client controller. Discard state on a level change.
- The active generator IDs end in _shield_generator. The prefixes are small, medium, big, large, gigantic and hull. Outer parts use shield_generator_part. The creative cell is for creative use.

## Client and structure invariants

* The main block and its parts turn together around the vertical axis. Part links point inward. At equal horizontal
  distances either inward step may be correct after a rotation. The four Gigantic wing anchors follow the transformed
  corners. Replacing the main block rebinds overlapping cells before removing surplus parts.
* Cached redstone probes contain only offsets and directions. The normal poll still reads the current signal at
  each loaded outer neighbour until it finds full strength. No signal value is cached across polls.
* The lamp and crystal use the last compatible status. A lockout pilot can remain on with the field down. The
  client may interpolate a cold start for ten ticks and cannot complete it. A status older than 125 ticks stops
  driving the rotor. Loaded and distant rendering reject another generator class at a reused position.
* The Field Impact Sensor compresses when powered. The small red lenses repeat the event on all sides. Its redstone
  output still follows the selected mode and direction. The Signal Interface retains its separate status lamp.
* A rendered field's world may refer back to its block entity. ClientFields removes that relationship on unload.
  DistantFields retains the shared animation while subscribed, even when its first announcement followed a local draw.
  Level exit clears renderer state, queued draws, weather, geometry and editor replies.

## Block catalog


| Role | Registered blocks |
| --- | --- |
| Assembly, charge and energy | `field_bus`, `field_dynamo`, `field_energy_port`, `flywheel_capacitor`, `lightning_collector`, `creative_field_cell` |
| Integrity, heat and overcharge | `integrity_matrix`, `regenerator_coil`, `radiator_fins`, `frequency_modulator`, `overcharge_coil`, `sector_distributor` |
| Remote protection | `field_anchor` (its own generator class, see [below](#field-anchor)) |
| Field Reactor | `field_reactor_console` with casings, channels, rod drive, injector, circulator and coupling (see [field-reactor.md](field-reactor.md)) |
| Appearance and shape | `pattern_projector`, `shape_lens`, `field_architect_table` |
| Signals, diagnostics and threats | `signal_interface`, `threat_relay`, `field_link`, `field_impact_sensor`, `field_analyzer` |

[Packaged assets](../../src/main/resources/assets/create_bulwark/) include 16-pixel-scale textures, blockstate/model JSON, client looks, sound events, translations, Ponder NBT and the Field Manual. [Packaged data](../../src/main/resources/data/) includes recipes, tags, loot and reloadable gameplay definitions. Java/Python task inputs live in [tools](../../tools/) and [Blockbench](../../art/blockbench/). The current build generates NeoForge metadata from [templates](../../src/main/templates/) and ships ordinary checked-in resources alongside it. Since 0.9.15, modules whose model leaves the full cube are registered with `noOcclusion()` and keep full light blocking through `BulwarkModuleBlock#getLightBlock` (Field Energy Port and Field Link override it too); the Table, Analyzer and Impact Sensor were non-occluding before and keep the vanilla rule. Evolve the mechanical cues already present in the Matrix, Dynamo and Relay: visible in-world state, brass and dark iron, readable moving parts, and energy effects tied to actual game state. Verify powered, idle and disconnected states, reduced motion and distance fallbacks.

## Field Anchor

`content/anchor` is a one-block generator class (`GeneratorClass.ANCHOR`, always the last value: ordinals are saved and sent). It uses the whole field pipeline of the other generators and differs in where its FE comes from.

- `AnchorRules` holds every decision without Minecraft types. `AnchorRulesTest` covers it.
- The anchor pulls. In its own tick it checks the line in `draw()`, takes FE from the generator with `CoreAssembly.payAnchor` and books what arrives with `acceptFe` before the tick ends. Nothing is in flight, so a line that breaks loses and duplicates nothing.
- A generator counts only while it is loaded and has ticked in the last two ticks. The anchor never loads a chunk to look for it.
- The link holds dimension, position and the generator's own id (`LinkId`). The id finds it again after a ship is assembled or taken apart.
- `AnchorSeats` lives on the generator. The oldest anchors keep their places, and a claim that is not renewed for two seconds is dropped.
- The store is receive-only: no energy capability, no fuel, no Field Bus. FE made from an Emergency Cell can therefore never leave the anchor again.
- A cell has one price, `emergencyFePerPulse`, here and in the Emergency Rack. `takeCell()` leaves a `spent_emergency_cell` that a rack can charge.

## Personal Field Unit

`content/personal` is one item with one data component (`UnitState`: charge, protocol, and the times of the last hit and of Emergency). It is not a field: it has no generator, no shell and no entity.

- `UnitRules` holds every number and decision without Minecraft types. `UnitRulesTest` covers it, and `PersonalRules` in the server lab proves it with real damage.
- `PersonalEvents` works on `LivingDamageEvent.Pre`, so on what armour, enchantments and effects leave, and only for the unit in the off hand. The damage type tag `personal_field_ignores` (whatever ignores armour, and fire) passes it.
- The charge is Pulse, and one Emergency Cell fills it exactly. The cell leaves a `spent_emergency_cell` like everywhere else.
- Only the Grid protocol takes Pulse from a field, in `inventoryTick`, and only from one that counts the wearer as its own (`Affiliation.entityOnSide`). The field pays through `payAura` in the same tick, keeps half of its Pulse, and gives nothing while its coils are hot.
- Emergency rests for the item, not for the stack (`ItemCooldowns`), so a bag full of units opens once.
- The server config has `personal.enabled` and `personal.pulsePerHealthPoint`. Switched off, a unit keeps its charge and does nothing: it stops no hit, takes no Pulse and no cell, and its tooltip says so.

## Development

Use the [build instructions](../../README.md), [verification procedure](validation.md) and [data guide](../../DATA_FORMATS.md). Historical design studies and specifications record earlier iterations. Verify current behavior against registrations, packets, tests and the exact installed JAR.
