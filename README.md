# Create: Bulwark

Energy shields as machines. Build a Shield Generator, feed it fuel or Forge Energy, connect modules with a Field Bus, and it protects a workshop, a town or a moving Sable ship. A shield here is something you run: it uses power, heats up, takes damage in the place where it is hit, and falls when you neglect it.

[Español](LEEME.md) · [Changelog](CHANGELOG.md) · [Install](docs/INSTALL.md) · [Configuration](docs/CONFIG.md) · [Data formats](DATA_FORMATS.md) · [Contributing](CONTRIBUTING.md) · [Sound credits](SOUND_CREDITS.md)

**AI was [used to help](#use-of-ai) create this mod.** The mod is young: keep a copy of your world. The [acceptance checklist](docs/maintainer/manual-tests-0.12.md) says what to try before you use it on a shared server.

## Requirements

| Component | Reference version |
| --- | --- |
| Minecraft | 1.21.1 |
| Java | 21 |
| NeoForge | 21.1.252 |
| Create | 6.0.10 |
| Sable | 2.0.6 with bundled Companion 1.6.0 |

Use the same Bulwark JAR on the server and on every client. Nothing else is needed. These mods add to it when they are installed: Create: Numismatics (paid protection), CC: Tweaked (computers), Create Radar (threat warnings), Jade, JEI, Patchouli (the Field Manual), Vista (camera feeds) and Xaero's maps.

There is no conversion of blocks from the mod Shield Generators. Keep an untouched copy of any world you care about, together with its mods and configuration.

## First field

1. Craft a Small Shield Generator and place it. Put coal in it, or connect an FE cable, and give it a redstone signal.
2. Put on Engineer's Goggles and look at it. They show the shield's strength, the FE it needs and what is missing.
3. Place Field Bus next to it. Every Bulwark module that touches the bus joins the field.
4. Add a Shape Lens and a Field Architect's Table. A Shape Card in the lens chooses the shield, and the Table sets its size, strength, look and access.

If the field falls, look at supply, heat and the restart time in the goggles. Keep the generator powered while it restarts. Ponder explains most blocks, and a book with a Field Coil makes the Field Manual.

| Class | Footprint W × D × H | Ground radius | Base integrity | Body input FE/t |
| --- | --- | --- | --- | --- |
| Small | 1 × 1 × 1 | 1–64 | 4,000 | 500 |
| Medium | 1 × 1 × 2 | 8–96 | 8,000 | 5,000 |
| Big | 3 × 3 × 2 | 16–128 | 16,000 | 20,000 |
| Large | 3 × 3 × 3 | 32–192 | 32,000 | 50,000 |
| Gigantic | 5 × 5 × 3 | 48–256 | 64,000 | 100,000 |
| Hull | 1 × 1 × 1 | 1–8 | 3,000 | 2,000 |

Each class is crafted from the one before. Hull is a separate branch for vehicles: its radius is the distance it keeps from the ship.

## Shapes and perks

- **Dome** covers a place on the ground and is open below. **Bubble** closes every side. **Hull Skin** follows the outside of a ship. Without a card, a generator makes a Dome on land and a Hull Skin on a ship.
- A Perk Card in the lens gives the shield one of five behaviours made for its shape. They change how it takes damage, and Pulse pays for them. The Field Manual lists all fifteen.
- An operating protocol sets the field's priorities: Balanced, Conservation, Fortify, Recovery or Automatic.

## The machines

| To | Use |
| --- | --- |
| hold more and recover faster | Integrity Matrix, Regenerator Coil, Radiator Fins, Overcharge Coil |
| make and store Pulse | Field Dynamo, Flywheel Capacitor, Lightning Rod Collector |
| take in more FE | Field Energy Port |
| feed the largest fields | Field Reactor, with fuel made in Create machines |
| survive a bad moment | Emergency Rack with Emergency Cells, Ward Plate |
| protect a place far from the generator | Field Anchor |
| carry a small field yourself | Personal Field Unit |
| charge a docked ship | Mooring Coupler |
| choose what each side does | Sector Distributor |
| change the look | Pattern Projector with a Style Card |
| let your own shots out | Frequency Modulator |
| see what happens | Field Analyzer, Impact Sensor, Display Links, goggles |
| automate | Signal Interface, Field Link, Threat Relay, [computers](examples/computercraft/README.md) |
| sell protection | Service Meter |

## Sharing a field

A field belongs to the player who placed its generator. At the Table, **Overview → Field access** lets the owner invite players, and take that back later, also while they are offline. Invited players can edit the field but cannot invite others. Computers need the owner's permission once before they can change anything. Who may walk or shoot through is a separate setting. On a flying ship it stops people who move into the shield, but a shield that passes over somebody standing still does not push them away.

When two people edit the same section at the same time, the last accepted change stays.

## Build and verification

Use JDK 21, Gradle 8.14.2 and Python 3.11 or later. Set `JAVA_HOME` and `BULWARK_GRADLE_HOME` to the extracted JDK and Gradle directories. Point `BULWARK_INSTANCE_MODS` at a separate directory containing the [nine compile inputs](CONTRIBUTING.md#compile-inputs). The build extracts the embedded libraries from Create and Sable. Run the following from the repository root with the declared Gradle dependencies already cached.

~~~text
python -I tools/bulwark_check.py deps
python -I tools/build_locked.py gradle --owner release -- --offline --max-workers=2 build
python -I tools/bulwark_check.py assets
python -I tools/bulwark_check.py release
~~~

Compare the compile inputs with the local pack using the deps command of bulwark_check.py with --pack and --hashes. Use a disposable server and client for gameplay tests. Keep the lock for either session. Performance and preview tasks require the matching desktop native libraries.

The universal JAR is written to `build/libs/`. Its version comes from [gradle.properties](gradle.properties). See the [architecture](docs/maintainer/architecture.md) and [validation guide](docs/maintainer/validation.md) for further checks.

## Use of AI

AI was used to help create this mod. The idea and the decisions are mine. Automatic tests check the rules of the game with every build, and I test the mod on my own server. Mistakes are still possible, so please report what you find.

Enngel_0

## License

[MIT](LICENSE): use it, change it, share it and put it in modpacks, and keep the licence text with it.

One exception: 40 sound files contain a layer cut from Pixabay recordings. The MIT licence does not cover those files. You may share them as part of this mod, but not as a sound collection; [SOUND_CREDITS.md](SOUND_CREDITS.md) names them and shows how to build the mod without them.

Bulwark is an independent addon. It is not made or approved by the authors of Create, Sable or Minecraft. The mods it works with are not included and keep their own licences.
