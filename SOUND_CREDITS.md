# Sound credits — Create: Bulwark

The mod has 86 sound events. Their sounds come from two scripts:

- `tools/gen_sounds.py` computes impacts, rain and the style variants from sines, noise and envelopes. They contain no recording and are part of the mod.
- `tools/gen_sound_palette.py` computes the mechanical body of every state, perk, cell and machine sound the same way. Some of them also carry a quiet layer cut from the recordings below.

## Recordings used as layers

Eight files from Pixabay, used under the [Pixabay Content License](https://pixabay.com/service/license-summary/) (read on 22 December 2026; [full terms](https://pixabay.com/service/terms/), last updated 20 October 2026). Thank you to their authors.

| Pixabay id | Title | Author | Published | Heard in |
|---|---|---|---|---|
| 112787 | [Teleportation beam](https://pixabay.com/sound-effects/film-special-effects-teleportation-beam-112787/) | Kalle_Kula | 2022-06-06 | `field.activate`, `field.hum_bubble`, `perk.second_dawn`, `emergency.discharge` |
| 270037 | [Sci-Fi Ambience - Stars Are Blinking](https://pixabay.com/sound-effects/film-special-effects-sci-fi-ambience-stars-are-blinking-270037/) | KitsuneMusic | 2024-11-29 | `field.hum`, `perk.hearth`, `machine.loop_heavy` |
| 200825 | [Sci-Fi Sound Effect - Designed Circuits - Hum 24](https://pixabay.com/sound-effects/film-special-effects-sci-fi-sound-effect-designed-circuits-hum-24-200825/) | GregorQuendel | 2024-04-08 | `field.hum_hull`, `field.hum_strained`, `field.low_energy`, `machine.startup`, `machine.loop` |
| 228295 | [Cinematic Designed Sci-Fi Whoosh - Transition - NexaWave](https://pixabay.com/sound-effects/film-special-effects-cinematic-designed-sci-fi-whoosh-transition-nexawave-228295/) | RescopicSound | 2024-07-31 | `field.activate`, `field.deactivate`, `field.collapse`, `field.layer_lost`, `field.redistribute`, `perk.elastic`, `perk.silent`, `emergency.discharge` |
| 233853 | [Sci-Fi Weapon - Projectile - Flyby Plasma 02](https://pixabay.com/sound-effects/film-special-effects-sci-fi-weapon-projectile-flyby-plasma-02-233853/) | RescopicSound | 2024-08-21 | `field.reflect`, `perk.slipstream` |
| 499653 | [Futuristic Transition](https://pixabay.com/sound-effects/technology-futuristic-transition-499653/) | DRAGON-STUDIO | 2026-03-12 | `field.online`, `perk.second_dawn`, `emergency.cell_charged`, `machine.link_lost` |
| 416161 | [Sci-fi Portal Jump 04](https://pixabay.com/sound-effects/film-special-effects-sci-fi-portal-jump-04-416161/) | DRAGON-STUDIO | 2025-10-13 | `field.hit_heavy`, `field.overflow`, `field.collapse`, `perk.ram_energy` |
| 405451 | [Sci-Fi Swipe](https://pixabay.com/sound-effects/film-special-effects-sci-fi-swipe-405451/) | DRAGON-STUDIO | 2025-09-17 | `field.repel`, `perk.sentry`, `perk.cool_hits`, `perk.feather`, `perk.silent_end`, `emergency.link_receive`, `machine.vent` |

**What the licence allows:** free use, also commercial, and changing the content into new works. Credit is not required; we give it anyway.

**What it forbids:** "You cannot sell or distribute Content (either in digital or physical form) on a Standalone basis", where standalone means that "no creative effort has been applied to the Content and it remains in substantially the same form". A filter or a crop alone is not enough; combining it with other audio into a new work is.

**What we do about it:**

- Every recording is cut, filtered, faded and mixed under a computed sound. No file is a recording alone: the recorded part is at most 35 % of a file's loudness-weighted energy (`tools/sound_manifest.json` lists it per file).
- The original .mp3 files are not in the repository or the jar. The script names them with their SHA-256.
- The recorded layers are not ours and no licence of this project covers them. Do not extract these mixes to publish them as a sound collection. The project's MIT licence does not cover the 40 files made with them: every sound below that names a Pixabay id in the column "Recorded layer" (`tools/sound_manifest.json` lists the files). All other sounds are under the MIT licence.
- `python tools/gen_sound_palette.py src/main/resources --synth` rebuilds every file without any recording.

**Not used:** the four `freesound_community` files among the downloads (re-uploads of other people's Freesound files; Pixabay does not show the licence they had there), and the recordings of weapon shots.

## States, perks, cells and machines

Recorded layer: the Pixabay id and its share of the sound's energy.

| Sound event | What it is | Recorded layer |
|---|---|---|
| `field.activate` | Gear teeth speeding up under a rising brass drone, then two brass notes and an iron part seating | 112787, 228295 (up to 23 %) |
| `field.deactivate` | Relay, falling drone, gear teeth running down | 228295 (up to 8 %) |
| `field.hit_heavy` | Deep boom, damped plate, faint brass (three takes) | 416161 (up to 12 %) |
| `field.overflow` | Crack, falling tone, arc buzz over a low push | 416161 (up to 17 %) |
| `field.collapse` | Glass grains and a deep push, long power-down, gears stopping, steam, a last clunk | 228295, 416161 (up to 17 %) |
| `field.online` | Three rising brass notes (C, E, G) over a soft low swell | 499653 (up to 2 %) |
| `field.layer_lost` | Crack, falling thump, glass grains; one brass note says the inner layer holds | 228295 (up to 17 %) |
| `field.reflect` | Rising tone with two brass notes and a passing rush | 233853 (up to 28 %) |
| `field.hum` | Dome loop: C2 to G4 drone with slow beats | 270037 (up to 21 %) |
| `field.hum_bubble` | Bubble loop: a fifth higher, slow swell, airy top | 112787 (up to 11 %) |
| `field.hum_hull` | Hull loop: deeper, closer to a ship's engine room | 200825 (up to 19 %) |
| `field.hum_strained` | Uneven loop: drone with beats that rub, level wavers | 200825 (up to 32 %) |
| `field.hum_critical` | Throbbing loop with a few dry sparks | none |
| `module.lens_click` | Three pawl clicks and a small glass note | none |
| `field.low_energy` | Relay and two soft falling brass notes (G, E) | 200825 (up to 3 %) |
| `field.redistribute` | Relay, sideways rush, iron part seating | 228295 (up to 27 %) |
| `field.repel` | Soft rising push, no crack (two takes) | 405451 (up to 4 %) |
| `field.body_dome` | Wide low ring, slow to die away (two takes) | none |
| `field.body_bubble` | Elastic wobble that settles (two takes) | none |
| `field.body_hull` | Plates answering, three small rattles (two takes) | none |
| `perk.hit_cap` | Rim Bracing: a strut locks (two takes) | none |
| `perk.deep_skirt` | Blast Skirt: buried thump, loose earth | none |
| `perk.sentry` | Sentry Light: shutter click, two high soft notes | 405451 (up to 5 %) |
| `perk.hearth` | Hearth: a warm low chord, slow in and out | 270037 (up to 3 %) |
| `perk.second_dawn` | Second Dawn: slow rise to two brass notes | 112787, 499653 (up to 11 %) |
| `perk.cool_hits` | Thermal Lining: short cool breath (two takes) | 405451 (up to 12 %) |
| `perk.elastic` | Elastic Shell: a stretch that wobbles (two takes) | 228295 (up to 5 %) |
| `perk.memory` | Resonant Memory: three clicks fall into step, the last note an octave up | none |
| `perk.feather` | Feather Field: a cushion of air (two takes) | 405451 (up to 5 %) |
| `perk.chain_blast` | Blast Baffles: four louvres closing (two takes) | none |
| `perk.ram_energy` | Ram Plating: bow shock, plates bracing | 416161 (up to 4 %) |
| `perk.slipstream` | Slipstream: air closing round the hull | 233853 (up to 35 %) |
| `perk.dock` | Dock Crew: two clamps, a ratchet, a valve, one brass note | none |
| `perk.silent` | Silent Running begins: everything sinks, the last valve shuts | 228295 (up to 7 %) |
| `perk.silent_end` | Silent Running ends: a click and a short rise | 405451 (up to 4 %) |
| `emergency.cell_in` | A cell slides home and locks | none |
| `emergency.cell_out` | The lock opens, the cell comes free | none |
| `emergency.cell_charged` | Relay and a small rising fifth | 499653 (up to 4 %) |
| `emergency.discharge` | Breaker, surge, then a settled low chord | 112787, 228295 (up to 19 %) |
| `emergency.link_receive` | A rush from far away that seats here, rising fourth | 405451 (up to 8 %) |
| `mooring.join` | Mooring Coupler: head slides in, collar turns shut, the line fills | none |
| `mooring.release` | Mooring Coupler: collar opens, one breath of pressure, head drops back | none |
| `machine.startup` | Relay, gear teeth speeding up, rising drone | 200825 (up to 7 %) |
| `machine.shutdown` | Relay, falling drone, gear teeth running down | none |
| `machine.loop` | Rotor with a pump stroke twice a second (loop) | 200825 (up to 17 %) |
| `machine.loop_heavy` | Deep rotor, moving coolant, one soft stroke a second (loop) | 270037 (up to 16 %) |
| `machine.vent` | Valve lifts, a breath of steam, valve seats (two takes) | 405451 (up to 21 %) |
| `machine.scram` | Rods drop, three rounded horn calls (A over E) | none |
| `machine.link_lost` | Two falling notes, a relay that keeps searching | 499653 (up to 7 %) |
| `machine.link_found` | Relay and a rising fourth | none |
| `machine.strain` | A slow shaft groans and slips a tooth (three takes) | none |
| `machine.latch` | Pawl over tooth (two takes) | none |

## Impacts, rain and styles

Every file below is synthesised by `tools/gen_sounds.py` (numpy + ffmpeg/libvorbis); nothing is recorded, sampled or copied. Each new sound has its own random generator seeded from its file name, so the takes are reproducible. Loudness is matched by the script: the loudest 100 ms of a loudness-weighted copy lands on a target level, and the few transient peaks above it are softly limited at -1 dBFS.

Building blocks used below: **tick** (a few ms of band-passed noise), **noise burst** (band-passed noise with an exponential decay), **tone** (a sine or a few harmonics, optionally gliding), **modal ring** (a struck object: decaying sine modes in brass-bar, steel-plate or glass ratios), **crackle** (random impulses of heavy-tailed size, each ringing ~1.5 ms), **arc buzz** (a sawtooth whose pitch wanders and whose level flickers), **swept band** (noise through a band-pass that moves over time).

| Sound event | Files | Made by | What it is |
|---|---|---|---|
| `field.impact_light` | field/impact_light1–3 | gen_sounds.py | Brass tick, small brass-bar ping (1.3–1.7 kHz), fizz, the field's little falling "bloop" |
| `field.impact_kinetic` | field/impact_kinetic1–3 | gen_sounds.py | Dull thud: tone falling ~115→52 Hz, low noise thump, damped steel-plate "tonk" (~190–240 Hz), faint field resonance; soft-saturated |
| `field.impact_piercing` | field/impact_piercing1–3 | gen_sounds.py | Pinhole "tsk": hard 5–15 kHz transient, short hiss, small stop click, whistle falling ~7 kHz→4.3 kHz |
| `field.impact_thermal` | field/impact_thermal1–2 | gen_sounds.py | Contact "pff", dense frying crackle that thins out, 2.6–10 kHz hiss, low steam body |
| `field.impact_energy` | field/impact_energy1–3 | gen_sounds.py | Snap, saw-like zap falling ~2.6 kHz→340 Hz, arc buzz (~105–135 Hz), crackle |
| `field.impact_shrapnel` | field/impact_shrapnel1–2 | gen_sounds.py | 13–16 front-loaded ticks with tiny metal rings over a small thud |
| `field.impact_explosive` | field/impact_explosive1–2 | gen_sounds.py | Sub falling ~95→31 Hz, low punch, crack, rumble, all saturated ("compressed"), then a brass field ring |
| `field.impact_heavy` | (the `field.hit_heavy` files) | gen_sound_palette.py | Alias, so the sound-set key `impact_heavy` has a built-in event |
| `field.boom_far` | field/boom_far1–2 | gen_sounds.py | Distant boom: soft-attack noise below 210 Hz, ~40 Hz tone, rolling rumble, two dull echoes, nothing above 380 Hz |
| `field.crackle_near` | field/crackle_near1–2 | gen_sounds.py | Close crackle that thins out over 0.85 s, arc buzz, static hiss |
| `field.recharge_start` | field/recharge_start | gen_sounds.py | Relay (armature clunk, contact click, bounce), charge whine rising 520 Hz→2.3 kHz, dynamo spinning up 70→150 Hz, soft capacitor ticks |
| `field.recharge_full` | field/recharge_full | gen_sounds.py | Relay seating clunk, warm two-note brass chime C5 + G5 (upper partials low-passed at 4.5 kHz), soft C4 settle |
| `field.overheat` | field/overheat1–2 | gen_sounds.py | Valve pop, pressure "whoomph", steam-vent hiss whose band narrows, three metal expansion ticks |
| `field.critical` | field/critical | gen_sounds.py | One heartbeat (two low thumps 0.17 s apart) with a faint two-step alarm tone (880/740 Hz, odd harmonics); silent by 0.45 s so it repeats cleanly |
| `field.type_change` | field/type_change | gen_sounds.py | Decelerating gear ratchet engaging with a plate clack; energy dissolving (falling drone + whoosh) and re-forming (rising drone + whoosh); brass "set" ping (E5) |
| `field.leak` | field/leak1–2 | gen_sounds.py | Soft whoosh through a rising band (≈0.5→2.5 kHz), strands brushing, faint shimmer |
| `field.rain` | field/rain1–3 | gen_sounds.py | A raindrop: tiny tick and a 0.1 s sizzle, very quiet |
| `field.impact_light_glass` | field/glass/impact_light1–3 | gen_sounds.py | Glass ping (A6/B6/C#7 in glass mode ratios with a slow beat) |
| `field.impact_kinetic_glass` | field/glass/impact_kinetic1–2 | gen_sounds.py | Thick-glass "tonk" (~660/740 Hz) over a short low body |
| `field.impact_shrapnel_glass` | field/glass/impact_shrapnel1–2 | gen_sounds.py | Glass grains: 14–18 tiny glass pings |
| `field.rain_glass` | field/glass/rain1–3 | gen_sounds.py | Tiny glass tick (4.3–5.9 kHz), very quiet |
| `field.impact_light_metal` | field/metal/impact_light1–3 | gen_sounds.py | Rivet tink on a steel plate (plate ring 560–700 Hz + low plate body) |
| `field.impact_kinetic_metal` | field/metal/impact_kinetic1–3 | gen_sounds.py | Heavy metal thud: sub, strike, ringing plate gong (86–110 Hz), clank; saturated |
| `field.impact_shrapnel_metal` | field/metal/impact_shrapnel1–2 | gen_sounds.py | Ticks with plate rings (0.9–2.6 kHz) and one ricochet "pyeow" |
| `field.impact_explosive_metal` | field/metal/impact_explosive1–2 | gen_sounds.py | The explosive thump plus a big plate gong (62/70 Hz) and a clank |
| `field.impact_light_storm` | field/storm/impact_light1–3 | gen_sounds.py | Electric snap: snap, tiny falling zap, puff of crackle, short arc |
| `field.impact_kinetic_storm` | field/storm/impact_kinetic1–2 | gen_sounds.py | Zap-thud: kinetic body with an arc buzz and crackle |
| `field.impact_energy_storm` | field/storm/impact_energy1–2 | gen_sounds.py | Bigger arc: three snaps, a flickering 0.45 s arc, a deep zap, crackle |
| `field.rain_storm` | field/storm/rain1–3 | gen_sounds.py | Tiny electric tick, very quiet |
| `field.impact_light_soft` | field/soft/impact_light1–2 | gen_sounds.py | Muffled "pff": low-passed puff and a soft round tone |
| `field.impact_kinetic_soft` | field/soft/impact_kinetic1–2 | gen_sounds.py | Muted "thoom" with a slow "wub" of the field |
| `field.impact_light_hex` | field/hex/impact_light1–3 | gen_sounds.py | Crisp hex-cell blip (1.7–2.1 kHz) and a quieter neighbour blip |
| `field.impact_kinetic_hex` | field/hex/impact_kinetic1–2 | gen_sounds.py | Kinetic thud with two hex-cell "bloops" |
| `field.impact_light_ghost` | field/ghost/impact_light1–2 | gen_sounds.py | Airy whisper: rising band of breath, a barely-there tone |

Which style uses which variant is data: see the sound sets in `assets/create_bulwark/create_bulwark/sound_set/` and `DATA_FORMATS.md` (v0.4 — sound sets).

## Adding a sound

Use your own work, CC0 or CC-BY, never NC. Record the author, title, licence and link here and in the script that uses it. Do not add a file whose origin is unclear.
