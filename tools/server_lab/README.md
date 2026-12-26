# Server lab

Runs the packaged Bulwark jar on a disposable dedicated server, without a window and without a client. It never touches a real server: it listens on 127.0.0.1 only and writes everything under `<out>/<label>`.

```
python tools/build_locked.py run --owner <you> -- python tools/server_lab/server_lab.py tests <label> --jar J --mods M --launch L --neoforge N --out O
python tools/build_locked.py run --owner <you> -- python tools/server_lab/server_lab.py play <label> tools/server_lab/scripts/persist.txt --jar J --mods M --launch L --neoforge N --out O --eula FILE
```

| Option | Meaning |
| --- | --- |
| `--jar` | the packaged Bulwark jar to test |
| `--mods` | folder with Create, Sable and optional mods. Create and Sable always load, others only with `--with jade,cc-tweaked` |
| `--launch` | folder with `gameTestServerRunVmArgs.txt` and `gameTestServerRunProgramArgs.txt`, as ModDevGradle writes them for NeoForge 21.1.252 |
| `--neoforge` | `build/moddev/artifacts/neoforge-21.1.252.jar` of the same version |
| `--classes` | compiled test classes (default for `tests`: `build/classes/java/test`). With `play` they add the `bwprobe` console commands |
| `--only` | test classes to run, comma separated, for example `ShipRules,FieldRules` |
| `--eula` | a file in which you accepted the Minecraft EULA |
| `--old` | an older Bulwark jar for the script word `jar old` |
| `--with`, `--config`, `--heap`, `--jvm`, `--port`, `--view`, `--timeout`, `--keep` | extra mods (parts of names in `--mods`, or a folder of jars), a config folder to copy, memory, more JVM options, port, view distance, seconds, keep the last world |

Run `gradle testClasses jar` first. The exit code is 0 only when every test or check passed and the log holds no Bulwark error.

## GameTests

They live in `src/test/java/com/en001/bwprobe`. The lab turns that package into a small mod of its own, so the shipped jar stays as it is. `bwprobe:room` is an empty 9x9x9 room, `bwprobe:hall` an empty 40x24x40 one. `Rig` builds one powered field (on the ground or on a Sable ship) and opens the few private doors of the core that a test needs.

| Class | Rule it guards |
| --- | --- |
| `FieldRules` | nothing makes energy, Pulse or integrity for free; broken damage numbers do no harm |
| `PacketRules` | what a client sends is checked for permission, reach, numbers, size and cost |
| `AllyRules` | the field that is hit decides whose shots pass |
| `CrossingRules` | who gets through a shut field, in what company and at what speed |
| `PeopleRules` | perks that act on people: friends only, for Pulse only |
| `ShipRules` | assembling a ship neither drops, doubles nor loses a machine or what is in it |
| `LinkRules` | a module behind a cut bus says so to the clients, remembers its generator, and comes back with the bus |
| `RackRules` | an Emergency Cell never appears, vanishes or counts twice, and saves one field once |
| `ServiceRules` | the Service Meter: one payment buys time once, a full meter takes none, time runs only while the field stands |
| `ReactorVesselRules` | the Field Reactor: every FE comes out of fuel and only fields get it; forming, pistons, bearings, ships and reload lose nothing; a trip harms no block |
| `AnchorLinkRules` | the Field Anchor: its line survives a ship built around either end and ends at a portal, one cell is used once |
| `PersonalRules` | the Personal Field Unit: what each protocol takes after armour, what it costs, and that only the own field fills it |
| `StandaloneInteractions` | using the machines by hand |

A failing test prints `PROBE ... FAIL` with the numbers. The whole log is `<out>/<label>/server.log`.

## Console scripts

One line is one console command. A few words are the lab's own:

| Line | Meaning |
| --- | --- |
| `restart` / `kill` | stop properly, or end the process at once, then start again on the same world |
| `jar old` / `jar new` | the same world with another Bulwark jar. As the first line: start with the old one |
| `wait 3` | seconds |
| `until 60 <regex>` | wait for a log line |
| `expect <regex> <- <command>` | the answer of this command must match |
| `await <seconds> <regex> <- <command>` | the same, asked again every second until it matches |
| `keep <regex> <- <command>` | the first time: note what matches. Later, with the same line: it must be the same |
| `config <key> = <value>` / `config <key> is <value>` | change or check one line of the server config; the last part of the key is enough |
| `include field.txt` | play another script first |
| `client <Name> <scene.txt>` | a hidden player joins and plays a scene of the [client lab](../client_lab/README.md); needs `--classpath` |
| `clients` | wait until every player has finished its scene |
| `# ...` | a comment |

Scripts: `persist.txt` (save, stop, kill, unloaded chunk), `reactor.txt` (the same for a hot Field Reactor on a chunk border), `reactor_heat.txt` (three resonant stages at full output with three circulators, then without; about four minutes), `broken_save.txt` (broken numbers and types), `upgrade.txt` (a world of an older jar with every machine it had, and its settings), `downgrade.txt` (the way back, which is not supported: shows what is lost), `load.txt` (tick times, also with forty players; needs `--classes`), `week.txt` (a server left alone, as fast as it can run; needs `--classes`), `screens.txt` (every screen once over a real connection, after a mob with an endless name shot; needs `--classpath`), `two_players.txt` (an owner and a stranger see the same field; needs `--classpath`).
