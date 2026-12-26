# Sound

What each sound means, when it plays, and how to rebuild or extend the set. Origins and licences: [SOUND_CREDITS.md](../../SOUND_CREDITS.md). Re-voicing by resource pack: [DATA_FORMATS.md](../../DATA_FORMATS.md) (sound sets).

## Palette

Every sound has a mechanical body (iron parts seating, pawls, gear teeth, valves, a brass drone) and, where energy moves, one quiet energy layer over it.

- **Brass speaks.** Rising fourths and fifths round C are good news (online, cell charged, link made). Falling pairs are bad news (low energy, link lost). Only the critical heartbeat and the scram horn are alarms.
- **Tails are short.** Impacts end within 1.1 s, cues within 1.4 s, state changes within 2.5 s.
- **One loudness scale.** `gen_sounds.loudness` is the loudest 100 ms, K-weighted. Collapse -10 dB; overflow, broken layer, cell discharge and scram -11 to -11.5; state changes -12.5 to -14.5; hits -10 to -18; perk cues and machine parts -13.5 to -17; shape answers -18.5; loops -18; rain -24. The game volume is applied on top.
- **Loops stay out of the way.** Mono, 6 or 8 s, no fixed tone above 400 Hz, less than -28 dB of their energy between 2 and 6 kHz, and at most four field loops and three machine loops at once.

## What plays when

| Moment | Event | Played by |
| --- | --- | --- |
| Field switched on, off | `field.activate`, `field.deactivate` | server, at the generator |
| Cold start done, collapse | `field.online`, `field.collapse` | server, at the generator |
| Hum of a healthy field | `field.hum` (dome), `field.hum_bubble`, `field.hum_hull` | client, `FieldHum` |
| Hum of a strained, critical field | `field.hum_strained`, `field.hum_critical` | client, `FieldHum`; cross-fades |
| Critical heartbeat | `field.critical` | look file (animation) |
| FE store runs low | `field.low_energy` | server, with the chat warning: at most every 10 s |
| A hit, by damage type and look | `field.impact_*` | client, look file and sound set |
| A solid hit, by shape | `field.body_dome`, `_bubble`, `_hull` | client, `FieldState`; at most every 5 ticks, no subtitle |
| Heavy hit, broken layer, overload | `field.hit_heavy`, `field.layer_lost`, `field.overflow` | server, at the hit |
| The field holds back a creature or vehicle | `field.repel` | server, at the contact |
| Sector Distributor moves strength | `field.redistribute` | server, at the distributor |
| A perk works | `perk.<ability>`; Rebound is `field.reflect`; Silent Running also has `perk.silent_end` | server, see below |
| A dynamo turns too slowly | `machine.strain` | server, at the dynamo |
| Shape Lens set | `module.lens_click` | server |

`core/PerkCues` decides when a perk is heard. It follows the value that lights the shell (`PerkState.charge`), keeps a rest between two cues and says nothing about what was already going on when the world loaded. Feather Field, Blast Skirt, Rebound and Second Dawn are played where they happen instead.

## For new machines

- One-shots, server side: `level.playSound(null, pos, BulwarkSounds.MACHINE_STARTUP.get(), SoundSource.BLOCKS, 1f, 1f)`. Also `MACHINE_SHUTDOWN`, `MACHINE_VENT`, `MACHINE_SCRAM`, `MACHINE_LINK_LOST`, `MACHINE_LINK_FOUND`, `MACHINE_STRAIN`, `MACHINE_LATCH` and the `EMERGENCY_*` events. A volume above 1 does not play louder; it carries farther (16 blocks each).
- Running noise, client side: call `MachineHum.run(this, BulwarkSounds.MACHINE_LOOP.get(), load)` from the block entity's client ticker on every tick it works. It fades in, follows the load, fades out when the calls stop, plays only for the three nearest machines and obeys the hum volume option. `MACHINE_LOOP_HEAVY` is for multiblocks. Never play a loop with `playSound`.
- Give a state change one sound. Do not repeat a warning faster than every 10 s.

## Rebuild

```
python tools/gen_sound_palette.py src/main/resources --samples "<folder with the .mp3 files>"
python tools/gen_sound_palette.py src/main/resources --synth
python tools/gen_sounds.py src/main/resources
python tools/gen_sound_sets.py src/main/resources
python tools/check_sounds.py --table
```

The first line builds states, perks, cells and machines with their licensed layers; it refuses a recording whose SHA-256 differs. `--synth` builds the same files from computed stand-ins only, for a release without third-party audio. `gen_sounds.py` makes impacts, rain and the style variants. `gen_sound_sets.py` writes `sounds.json` and the sound sets from `tools/sound_table.py`. All need numpy; all but the sets need ffmpeg.

To add a sound: a recipe and a row in `FILES` (`gen_sound_palette.py`), a row in `sound_table.py`, a holder in `BulwarkSounds`, both subtitles in `lang/*.json` and `tools/lang/sounds.json`, then the lines above. `SoundSetsDataTest` checks that the lists agree.

`check_sounds.py` measures length, loudness, peaks, cut-off ends, loop seams, harshness and size. It cannot hear. `SoundDecodeTest` reads every file with the game's own Ogg decoder and checks the loops again. In the client lab, `sounds on` in a scene logs every Bulwark sound the client is asked to play.
