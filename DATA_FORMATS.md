# Create: Bulwark | Standalone field data

The server owns field simulation, inventory, energy, permissions and shape selection. Pack authors can define damage profiles, visuals and sounds. Use a separate resource pack for client assets and a data pack for gameplay. Test the latter with /reload on a copy of the world. Check the log for rejected entries.

## Hardware, shapes and passage

A generator saves its own controller state under create_bulwark, including ClassRadius and FeStored. The generator class follows the block ID. Do not copy a controller's tag to outer parts. Those parts refer to the central block. The field_owner and field_trusted attachments belong to the generator. Preserve the entire block entity, inventory and attachment data when moving a structure.

The three active definitions live under data/create_bulwark/bulwark/shield_type. Dome is open underneath and Bubble encloses its volume. Both work on land and aboard ships. Hull Skin needs an assembled ship. A bare controller defaults to Dome on land and Hull Skin on ships. An old card may refer to a disabled ID. Keep the ID to read old saves and select a supported card before flight. Rebound is a Bubble perk and spends Pulse.

For functional clearance add optional entries to the block tag create_bulwark:hull_clearance. Use create_bulwark:hull_structure to protect a structural part even if another pack lists it as a moving tool. Do not replace these tags wholesale. When the clearance option is enabled, inspect the exterior after reassembly. An operating surface beyond the field is exposed to attacks.

The projectile rules use the direction at the crossing. Lockout passes shots. A matching allied origin on the same frequency passes. Own outgoing shots normally pay for exit, an open side lets them through, and a denied exit turns them back. Hostile shots encounter the damage pipeline unless passage or an opening lets them through. Passage gates, sectors and perks are evaluated by the server.

The server generates config/create_bulwark-server.toml; [the configuration page](docs/CONFIG.md) lists every setting with its default and limits. Review the comments before changing energy, damage, ownership or collision settings. Keep a complete backup before any version change.

## Damage types: `data/<namespace>/bulwark/damage_type/<id>.json`

The type id is `<namespace>:<id>`. Built-in: `create_bulwark:kinetic, explosive, piercing, thermal, energy,
shrapnel, impact, environmental, arcane, fluid`.

```json
{
  "schema": 1,
  "integrity": 1.25,
  "heat_per_10": 0.3,
  "regen_delay_ticks": 0
}
```

| Key | Meaning | Default |
|---|---|---|
| `integrity` | Multiplier on integrity damage | 1.0 |
| `heat_per_10` | °C of coil temperature per 10 damage (negative cools, e.g. fluid) | 0.2 |
| `regen_delay_ticks` | Overrides the config regen delay after a hit of this type (0 = config) | 0 |
| `panel_stress` | (0.8.7) Multiplier on the panel stress a hit adds (breaches): piercing 1.5, energy and impact 1.25, thermal 0.75, explosive and shrapnel 0.5, environmental and fluid 0.25 | 1.0 |
| `penetration` | (0.8.7) Chance (0 to 1) that a hit punches through a holding field: it still costs its integrity and goes on. 0 for every built-in type | 0.0 |
| `category` | (0.12) What an Impact Sensor's filter calls it: `shot`, `blast`, `ram`, `energy` or `heat` | `shot` |

The built-in explosive damage type currently adds `0.1 °C` per 10 damage (down from `0.4`); this reduces blast-driven
temperature spikes without changing explosive integrity damage.

## Projectile profiles: `data/<namespace>/bulwark/projectile_profile/<file>.json`

A file holds a list. Each profile matches projectiles by entity id, entity tag or Java class (the class
also matches every subclass; the closest class wins). Exact id beats tag, tag beats class; `priority` breaks ties.

```json
{
  "schema": 1,
  "profiles": [
    { "match": { "entity": "minecraft:arrow" }, "damage_type": "create_bulwark:kinetic", "damage": 4,
      "speed_reference": 3.0, "speed_exponent": 2.0 },
    { "match": { "entity_tag": "#minecraft:arrows" }, "damage_type": "create_bulwark:kinetic", "damage": 4 },
    { "match": { "class": "rbasamoyai.createbigcannons.munitions.big_cannon.AbstractBigCannonProjectile" },
      "damage_type": "create_bulwark:piercing", "damage": 300, "speed_reference": 5.0, "speed_exponent": 1.0 }
  ]
}
```

| Key | Meaning | Default |
|---|---|---|
| `match.entity` / `match.entity_tag` / `match.class` | What it applies to (at least one) | — |
| `damage_type` | A damage type id | `create_bulwark:kinetic` |
| `damage` | Base damage (required) | — |
| `speed_reference`, `speed_exponent` | Damage × (speed / reference)^exponent; 0 disables | 0 |
| `speed_factor_min`, `speed_factor_max` | Clamp on that factor | 0.25, 4.0 |
| `priority` | Tie-breaker | 0 |

**Final damage** = profile damage × speed factor × type `integrity` × angle factor (|cos θ| between the
projectile's path and the surface normal, floored at the config `angleMin`, 0.25).
Projectiles without a profile use `k × ½ × mass × speed²` (config `defaultK`), mass estimated from the hitbox.

**Without a profile of your own** (0.12): add your projectile to an entity type tag and it takes that damage type with a
moderate base damage: `#create_bulwark:projectile/kinetic` (6), `piercing` (20), `explosive` (30), `shrapnel` (10),
`impact` (8), `thermal` (8), `energy` (12), `arcane` (12), `fluid` (2).

```json
// data/create_bulwark/tags/entity_type/projectile/energy.json
{ "values": [ { "id": "some_mod:plasma_bolt", "required": false } ] }
```

For a direct projectile hit on a moving Sable field, damage uses the projectile speed relative to the shield at
contact. This includes rotation of the ship and uses the same blocks-per-tick units as the reference. Fixed profile
damage, incidence, passage decisions and blast damage keep their existing rules.

**Explosions** outside the field deal `explosionPerRadius2 × radius²` explosive damage (TNT ≈ 320).

## Perks of a shield type

Each file in `data/create_bulwark/bulwark/shield_type` lists its `perks`. A Shape Lens holds one Perk Card, and the card
names one of them.

```json
{ "id": "create_bulwark:elastic_shell", "cost": 0.5, "resist": { "create_bulwark:piercing": 1.15 },
  "ability": "elastic", "params": { "share": 0.5, "seconds": 6 } }
```

| Key | Meaning |
|---|---|
| `cost` | Pulse for each point of damage saved |
| `resist` | Multiplier per damage type. Below 1 it is paid in Pulse, above 1 it always applies |
| `zones` | The same for a zone of the field, such as `rim` |
| `ability` | What the card does. An unknown name rejects the file |
| `params` | Numbers of the ability. A missing one takes the built-in value |

| Ability | Effect | Values in the built-in perks |
|---|---|---|
| `rebound` | Blocked shots fly back. `create_bulwark:rebound` has it without naming it. | - |
| `hit_cap` | One hit on the rim costs at most `cap` of the field's maximum. | `cap` 0.08 |
| `deep_skirt` | Blasts cannot dig under the edge. Protection reaches `depth` blocks below the base. | `depth` 3 |
| `sentry` | Outlines monsters within `range` blocks and strangers inside. Costs `upkeep` Pulse a second. | `range` 12, `upkeep` 40 |
| `hearth` | Heals friends inside once `calm` seconds have passed without a hit: `heal` health a time for `pulse` Pulse each. | `calm` 10, `pulse` 60, `heal` 1 |
| `second_dawn` | After a collapse, lockout and cold start take `share` of their time, once every `cooldown` seconds. Costs `reserve` of the Pulse capacity. | `share` 0.5, `cooldown` 600, `reserve` 0.25 |
| `cool_hits` | Lasers and energy hits do not warm the coils. | - |
| `elastic` | `share` of each hit is paid over the next `seconds`. | `share` 0.5, `seconds` 6 |
| `memory` | Each repeated hit of one kind costs `step` less, up to `max`. A new kind costs `first`. The memory lasts `window` seconds. | `step` 0.07, `max` 0.42, `window` 10, `first` 1.1 |
| `feather` | Friends inside take no fall damage, for `pulse` Pulse for each block past the third. | `pulse` 40 |
| `chain_blast` | A blast within `window` seconds of the last one costs `share`. | `share` 0.5, `window` 2 |
| `ram_energy` | After a crash (`knock` blocks a second lost at once) or a ship hitting the field, every hit costs `brace` for `hold` seconds. A ship hitting the field also returns `fe_share` of its repair cost as FE. | `fe_share` 0.5, `brace` 0.75, `hold` 6, `knock` 5 |
| `slipstream` | Solid and piercing shots cost less with speed: nothing at `from` blocks a second, `max` less at `full`. Slower than `from` they cost `still`. | `max` 0.4, `from` 4, `full` 20, `still` 1.1 |
| `dock` | After `wait` seconds at rest the ship regenerates `boost` times as fast. Under way it regenerates `moving` times as fast. | `boost` 2, `wait` 5, `moving` 0.75 |
| `silent` | The shell is hidden until it is hit, then for `reveal` seconds it shows. Mobs notice the crew from `notice` of the usual distance. Costs `upkeep` Pulse a second. | `reveal` 10, `upkeep` 40, `notice` 0.5 |

In look files `perk` is the number of the fitted ability, in the order of this table starting at 1. `perk_level` runs from
0 to 1 and says how strongly it works. Computers read them with `getPerk()` and `getPerkLevel()`.

## Field Bus cable appearance

The arm shown by a Field Bus next to a block is controlled by the block tag
`data/create_bulwark/tags/block/field_bus_connectable.json`. Add blocks there to opt into the physical cable
connection appearance. This tag is cosmetic: it does not make a block a functional Bulwark module. Functional
modules must mark their block with `BulwarkModuleBlockProvider` and have a block entity implement the `BulwarkModule`
contract with its `ModuleType`. A third-party mod can extend the connectable tag, but registering a new module type
still requires Bulwark API support.

---

## Shield looks (resource packs, reloaded with F3+T)

Folders: `assets/<namespace>/create_bulwark/{pattern,animation,reaction,style}/<id>.json`. The id is `<namespace>:<id>`.
Built-in examples: `assets/create_bulwark/create_bulwark/` (7 styles) and `examples/resourcepack/` (Emerald Grid).
Add `"$schema": "<path>/docs/schema/<kind>.schema.json"` for autocompletion in VS Code.
Problems are reported as `file → json.path: message` in the log, in chat and as a toast; the field falls back to the default look.
No custom shaders are used (textures are generated on the CPU), so every look works under Iris/Complementary and Veil.

## Expressions
Any number field marked *expr* can be a string such as `"clamp(strength * 0.08, 2, 12)"`.
Variables: `strength, damage, integrity, integrity_pct, temperature, speed, mass, distance, time, sector_pct, resonance, power, perk, perk_level`.
Functions: `min max clamp lerp abs sin cos pow sqrt smoothstep floor fract`; operators `+ - * / % ^ < > <= >= == != && || !`.

## Pattern: stack of layers drawn in order
| Key | Meaning |
|---|---|
| `base_opacity` | Opacity of an implicit film tinted with the style colour (0 = none) |
| `ramps.<name>` | `[[stop, "#RRGGBB"], ...]` sampled by integrity (or by temperature for `temperature`) |
| `lod` | `[{"distance": 48, "drop": ["create_bulwark:scanline"]}]` |
| `layers[].type` | `fill, fresnel_rim, edge_glow, hex_lattice, tri_lattice, voronoi_cells, brick_plates, grid, dots, noise_flow, caustics, scanline, ripple_field, heat_shimmer, texture` |
| `color` | `#RRGGBB`, `integrity`, `temperature`, `style` or a ramp name |
| `opacity` (*expr*), `emissive` | Alpha and brightness |
| `blend` | `alpha` or `additive` (default additive, except fill/texture/brick_plates) |
| `cell_size`, `scale`, `line_width`, `cells`, `octaves`, `power`, `speed`, `width`, `direction` | Layer parameters |
| `scroll` | `[u, v]` per second; `pulse`: `{speed, amplitude}` |
| `visible_when` | Expression; the layer is drawn only when it is non-zero |
| `texture` | For `type: texture`: `namespace:path` of a PNG under `textures/` (tiled triplanar) |

## Animation: one timeline per state
`crossfade` at the animation root blends track values when moving between states (ticks; default 6). States: `spool_up` (after the field comes up), `idle`, `strained`, `critical`, `collapse` (plays on the last mesh after a collapse), `shutdown` (graceful one-shot when projection stops), `cold_start`, `lockout`, `standby` (dim, looping field outline).
Each: `duration` (ticks), `loop`, `probability` (chance a loop iteration plays: flicker), `tracks`, `events`.
Tracks (keyframes `[tick, value, "easing"]`): `opacity`, `scale`, `emissive`, `sweep` (0→1 reveal from the bottom), `noise_amplitude` / `distortion` (procedural surface motion), `layer:<index|id>.opacity|speed|scale`.
Easings: `linear, step, ease_in_/ease_out_/ease_in_out_` + `sine quad cubic expo back elastic bounce`.
Events: `{"at": tick, "sound": id, "volume", "pitch", "particles": id, "count", "where": core|surface_random, "reaction": name}`.
The `collapse` timeline remains a one-shot on the cached mesh and is not cross-faded.

## Reaction set: rules → effects
Events: `hit` (blocked hit), `overflow` (hit that collapsed the field), `friendly_pass`, `collapse`, `online` (cold start finished).
Repeated damaging hits in the same area also send a client-local `sustained_pressure` reaction. Its damage filters describe the hit that triggered the pressure mark. The `scorch {radius*, duration*, color, intensity*}` effect leaves a fading patch on the surface.
An applied glancing bounce sends `deflect` to clients that support the directional-effect channel. Its strength is the outgoing speed relative to the field, in blocks per tick. The `streak {particle, length*, speed*, count*}` follows the outgoing direction.
Filters (`when`): `damage_type` (one or a list), `strength` `[min, max]`, `inside_viewer`. Rules run by `priority`; `exclusive` stops at the first match.
Effects: `ripple {radius*, speed*, thickness*, duration*, color, intensity*}`, `hex_flash`, `heat_glow`, `particles {particle, count*, spread*}`,
`spark_arcs {count*, length*}`, `sound {sound, volume [min,max], pitch [min,max]}`, `camera_shake {intensity*, duration*, inside_only}`,
`color_override {color, duration*}`, `light_flash {intensity*, duration*}`, `shatter {fragments*, particle}`. (* = expr)
Budgets and accessibility (client config): max ripples per field, particles per second, reduced flashing, colour-blind ramp, effect intensity.

## Style: the bundle
`{"name": "lang key or text", "pattern": id, "animation": id, "reactions": id, "card_color": "#RRGGBB", "extends": id}` — missing parts are inherited from `extends`.

## Sound sets

A **sound set** gives a look its own sounds. It maps fixed **keys** (the moments a field makes a sound) to **sound event ids**, so a resource pack can re-voice a style without touching its pattern or reactions.

**Where:** `assets/<namespace>/create_bulwark/sound_set/<path>.json` is the set of the style `<namespace>:<path>` (the same id as its `style/<path>.json`). Reloads with F3+T.

```json
{
  "schema": 1,
  "sounds": {
    "impact_light": "create_bulwark:field.impact_light_glass",
    "impact_kinetic": "mypack:shield.thud",
    "rain": "minecraft:intentionally_empty"
  }
}
```

**Fallbacks**, per key:
1. the style's own set; a style with no set file uses the set of the style it `extends` (nearest ancestor that has one);
2. then `create_bulwark:default` (`sound_set/default.json`, which names every key);
3. then the built-in event `create_bulwark:field.<key>`.

An id that no loaded pack defines as a sound event is skipped (the next step is used) and logged once. Use `minecraft:intentionally_empty` to silence a key.

**Several packs:** when more than one pack ships the same set file, they merge key by key and the higher pack wins. Add `"replace": true` to ignore what the packs below said. Other top-level fields (`schema`, `$schema`, `_comment`) are ignored.

**Keys** (fixed vocabulary; unknown keys are ignored with a warning):

| Key | Intended moment |
|---|---|
| `impact_light` | small kinetic hit (arrows, bullets): a tick or ping |
| `impact_kinetic` | solid kinetic hit: a dull thud |
| `impact_piercing` | piercing hit: a sharp thin "tsk" |
| `impact_thermal` | fire/heat on the field: a sizzle |
| `impact_energy` | energy weapon: a zap and crackle |
| `impact_shrapnel` | shrapnel: peppered ticks |
| `impact_explosive` | blast close by: a deep compressed thump |
| `impact_heavy` | any big hit (built-in: the v0.3 heavy-hit sound) |
| `boom_far` | a big hit heard from far away (the built-in event carries 96 blocks) |
| `crackle_near` | a big hit heard up close: an energy crackle layer |
| `overflow` | the hit that empties the field |
| `layer_lost` | Layered Shell: the outer shell breaks |
| `reflect` | Mirror Shell throws a shot back |
| `leak` | something passes through (Mesh Net, porous types) |
| `recharge_start` | the field starts regenerating |
| `recharge_full` | the field is full again |
| `overheat` | the coils overheat |
| `critical` | one heartbeat of the critical state (about 0.5 s, played once per heartbeat) |
| `type_change` | the shield type changes (Shape Lens / Field Architect's Table) |
| `online` | the cold start finishes |
| `rain` | a raindrop on the field (very quiet) |

Which moment actually plays which key is decided by the mod's code and the built-in reactions; the table is the intended meaning, so a pack's sound fits wherever the key is used.

**Built-in sets:** `default` names every key with the Create-mechanical sounds (brass, gears, steam, relays under an energy layer). Each built-in style overrides only a few keys:

| Style | Overrides |
|---|---|
| `riveted_bulkhead` | `impact_light`, `impact_kinetic`, `impact_shrapnel`, `impact_explosive` → rivet tinks, plate gongs, ricochets |
| `glass_bubble` | `impact_light`, `impact_kinetic`, `impact_shrapnel`, `rain` → glass pings, tonks and grains |
| `deflector_screen` | `impact_light` → crisp cell blips; `impact_energy` → sharp energy snaps |
| `kinetic_barrier` | `impact_light`, `impact_kinetic` → muffled, soft hits |

The sets are generated from `tools/sound_table.py` by `tools/gen_sound_sets.py` (also run by `tools/gen_assets.py`); the sounds come from `tools/gen_sounds.py` and `tools/gen_sound_palette.py` and are listed in `SOUND_CREDITS.md`. Schema: `docs/schema/sound_set.schema.json`.

**Outside the sets:** hums (`field.hum*`), shape answers (`field.body_*`), perk cues (`perk.*`), Emergency Rack (`emergency.*`) and machine sounds (`machine.*`) are the same for every look. Replace them by redefining the event in your pack's `sounds.json`. A hum must be a seamless mono loop.

**For code:** `SoundSets.resolve(styleId, key)` (client) returns the sound event id for a style and a key (without `@`). It never returns null and, after the first call per style, is a cached lookup.
