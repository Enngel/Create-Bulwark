# Client lab

Plays a scene script in a real Minecraft client with the packaged Bulwark jar and collects screenshots and frame times. The window stays hidden. World, options and home folder are new for every run and live under `<out>/<label>`: a player's own game is never read or written. Internet access is blocked through a dead proxy.

```
python tools/build_locked.py run --owner <you> -- python tools/client_lab/client_lab.py <label> tools/client_lab/scenes/smoke.txt --jar J --mods M --classpath C --out O
```

| Option | Meaning |
| --- | --- |
| `--jar` | the packaged Bulwark jar to look at |
| `--mods` | folder with Create, Sable and optional mods. Create and Sable always load, others with `--with jade,jei`; `--with all` loads the whole folder |
| `--classpath` | folder with `client.cp`, `client.vm` and `legacy.txt`, as ModDevGradle writes them for NeoForge 21.1.252 |
| `--out` | where runs go. The pictures are in `<out>/<label>/screenshots`, the log is `<out>/<label>/client.log` |
| `--size`, `--render-distance`, `--lang`, `--config`, `--heap`, `--timeout` | window size (1280x720), chunks (12), language (`en_us`), a config folder to copy, memory (4G), seconds (420) |
| `--join 127.0.0.1:<port> --user <Name>` | join a server of the [server lab](../server_lab/README.md) instead of making a world |

The exit code is 0 only when the whole scene was played. Lines that begin with `LAB` are the lab's own; warnings and errors of the mod are listed at the end.

## Scene scripts

The world is flat (grass at y -61), in creative mode, without mobs, weather or a moving sun. One instruction per line, `#` starts a comment.

| Line | Meaning |
| --- | --- |
| `wait 40` | client ticks (20 are one second) |
| `cmd setblock 0 -60 0 ...` | a command with full rights |
| `cam x y z tx ty tz` | put the eye at x y z and look at tx ty tz |
| `fov 70`, `render 12`, `hud off`, `hud on` | view |
| `snap name` | one screenshot. `STALE` in the log means that no new frame was drawn since the last one |
| `burst name 12 2` | 12 screenshots, one every 2 ticks |
| `perf name 200` | frame times and server tick times over 200 ticks |
| `slow 20` | from now on every `perf` also lists what the server did in ticks longer than 20 ms, the processor time by thread, and the share of Bulwark's methods in drawing (single player only) |
| `fe x y z 500000` | give a block this much FE every tick; 0 ends it |
| `fuel x y z minecraft:coal 16` | put items into a block |
| `field x y z [regex]` | log what server and client know about a generator. With a regex, the client's line must match it |
| `slot 0`, `use x y z up` | choose a hotbar slot, right click a face of a block |
| `screen`, `click x y`, `close` | name the open screen, click in it (GUI pixels), close it |
| `ponder create_bulwark:<item>` | open a Ponder scene |
| `chat text`, `hear text` | say something, wait until a chat line contains the text |

With `--join`, `cmd` and `cam` need an operator, and `fe` and `fuel` do not work: the server's console script does that part.

## Demo worlds

`scenes/demo_*.txt` are small worlds that show what the mod is for: a factory, a settlement, a truck, a ship, a submarine, an airship, an expedition, a guard post, a very large shield, a control room and a reactor plant. `tools/gen_demo_scenes.py` writes them; change them there. `demo_control` needs `--with cc-tweaked --data tools/client_lab/demo_data`.

`demo_reactor` feeds a Large field from one Field Reactor over a Field Bus. A display board shows state, output, temperature and fuel; then the load rises, a lever drops the rods, and the reactor comes back. It takes about seven minutes, so give it `--timeout 1200`.

With `--with all` the folder must also hold the libraries of its mods: Create Radar needs Create Big Cannons and Ritchie's Projectile Library, this JEI needs `mezz_config`, Vista needs Moonlight. A welcome screen that a mod puts over the title screen is skipped after 20 seconds and named in the log.

## Has the look changed?

`scenes/regression.txt` takes the same pictures every time: all machines, a dome by day, by night, worn and from inside, a bubble, and the Field Architect screen. `compare.py` holds them against the kept ones in `reference/`.

```
python tools/client_lab/compare.py <out>/<label> --sheet diff.png
python tools/client_lab/compare.py <out>/<label> --accept
```

It compares at a quarter of the size, so ripples and turning rods do not count. Accept new reference pictures only after looking at them, in the same commit as the change that caused them.
