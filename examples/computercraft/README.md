# Computer programs for Bulwark fields

Programs for [CC: Tweaked](https://tweaked.cc). The mod ships them: with CC: Tweaked installed every computer has them:
`bulwark` lists them, and `help bulwark` prints the whole interface ([help.txt](help.txt)). Bulwark works the same without
CC: Tweaked.

| Program | What it does | Needs permission |
| --- | --- | --- |
| `bulwark status_monitor [seconds]` | Shows the field on the screen or an attached monitor | no |
| `bulwark redstone_alarm [side] [integrity %]` | Redstone, and a speaker if there is one, while the field is in danger | no |
| `bulwark base_defence [seconds]` | Fortifies under attack, strengthens the side that is hit, heals and saves energy afterwards | yes |
| `bulwark energy_manager [lowest] [highest]` | Lowers and raises the field's strength with the energy supply | yes |
| `bulwark ship_panel` | Buttons for standby, protocol and open sides; advanced computer or monitor | yes |

1. Put the computer, or a wired modem, on the generator, a Field Anchor, a Signal Interface, a Field Link, an Impact
   Sensor or a Threat Relay of the field.
2. Run a program. One that controls the field asks its owner in chat; click **Allow** once.
3. To start it with the computer: `edit startup.lua` and write `shell.run("bulwark status_monitor")`.

To change a program, copy it first: `cp rom/programs/bulwark/status_monitor.lua mine.lua`.

## Rules worth knowing

- Permission belongs to the number of a computer (`id`), not to the player who uses it. Whoever can type on an allowed
  computer controls the field. A broken computer keeps its number, so once it is placed again it counts only while the
  player who placed it may change the field; otherwise the owner has to allow it anew. **Field access** at the Field Architect's Table lists the allowed computers and
  takes the permission back (`/bulwark_access revoke <number>` does the same while you look at the field). A new owner
  starts with an empty list.
- Standby, size, style, shield type and open sides last while the computer is on and connected. Power, protocol and
  passage rules stay.
- A field takes a changed size, style, type or open side at once and then at most every half second. The last value counts.
- A call takes a tick, and events that arrive meanwhile are lost. Use `getStatus()` instead of many single calls, and
  `parallel` to listen and call at the same time.

## The first computer stays blank

The first computer after the game or server starts needs several seconds, because CC: Tweaked loads its own files then.
Two things can go wrong in that time, with or without Bulwark:

- The screen stays black although the computer is on: it was clicked a second time while it was still starting.
- It says `Too long without yielding`: the machine was too busy, and CC: Tweaked stops a start after 7 seconds.

Hold **Ctrl+R** in the computer's screen for a second to restart it. It then starts at once.
