# Test report

What is tested, what each group proves, how the last run went, and what nobody has checked. For server owners who want to know how far to trust a version, and for maintainers who have to repeat it. How to run things: [validation](validation.md), [server lab](../../tools/server_lab/README.md), [client lab](../../tools/client_lab/README.md).

## Last run

| | |
| --- | --- |
| JAR | `create_bulwark-0.12.0-rc.1.jar`, built from commit f93d0e6 |
| SHA-256 | `f621c7c09cf37020d6592a6b3911fa6435795f7cd2237532578a2caf174502a2` |
| Date | 2026-12-23 |
| Game | Minecraft 1.21.1, NeoForge 21.1.252, Create 6.0.10, Sable 2.0.6; Create: Big Cannons 5.11.7 for the GameTests |
| Machine | Windows 11, i7-12650H, dedicated server with 3 GB on localhost |

The GameTests and the load ran on exactly this JAR. The unit tests, the server scripts and the pictures ran on the build just before it, which differs only in the version number (compared file by file).

**0.12.0-rc.2** adds the MIT licence and the sound credits to this JAR. Compared file by file, only the metadata and the version differ, and these two texts are new. Its unit tests and `perfCheck` ran again and passed; the rest was not repeated.

**0.12.0-rc.3** changes the author name to Enngel_0. All 762 compiled classes are the same as in rc.2; the other differences are the author, the version and five removed notes in sound files. Its 801 unit tests and the release check ran again and passed (4 skipped, as before); the rest was not repeated.

Three words are used strictly here. **Automatic**: a script decided. **Seen**: somebody looked at pictures from the real game. **By reading**: only the code was read.

## Unit tests (automatic): 801, 0 failed, 4 skipped

They run with every build and need no game. The four that are skipped are measurements and picture comparisons that only run when asked for.

| Group | Tests | What holds when they pass |
| --- | --- | --- |
| `core` | 320 | Energy and Pulse accounts, heat, sectors, perks, protocols, permissions, saved data with broken values, redstone and computer commands |
| `client`, `visual` | 174 | Field pictures, Hull Skin, screens, map, sounds, Ponder scenes; English and Spanish have the same keys and placeholders |
| `shape` | 78 | Domes, bubbles and hull surfaces are closed, inside is inside, sizes stay in range |
| `field`, `damage` | 67 | Which shots cross a shell and from which side, also on a moving ship; blast strength, cannon shells |
| `content/reactor` | 34 | The Field Reactor: heat, fuel, limits; no setting of the config makes energy |
| the rest of `content` | 70 | Anchors, buses, generators, modules, sensors, the Personal Field Unit, the price of a Service Meter |
| `network` | 13 | Packets read what was written; long texts are shortened instead of disconnecting a player |
| the rest | 45 | Mixins fit the game's code, optional mods, visibility, recipes |

## GameTests (automatic): 138, all 138 passed in one run

A real server world with nobody in it. Each class attacks one rule; the test's name says which.

| Class | Tests | What holds when they pass |
| --- | --- | --- |
| `FieldRules` | 12 | FE and Pulse are conserved. Switching off and on, changing cards, sectors or fleets heals nothing and forgives nothing |
| `LastStandRules` | 10 | A Ward Plate puts a collapse off once and only around itself; no reload, card, fleet or ship prolongs it |
| `ShotRules` | 10 | Hundreds of shots from all sides: none slips through a field on the ground, on a turned ship, on one that flies, or where two fields overlap. A stopped shot is not charged again and again, an arrow that sticks in a block is not charged at all. Blasts beside a fast ship stay outside |
| `AllyRules`, `CannonRules` | 6 | The defenders' shots, dispensers and unmanned cannons fire out; strangers' do not. `CannonRules` needs Create: Big Cannons |
| `ReactorVesselRules` | 16 | A Field Reactor makes FE from fuel only, gives it to fields only, comes apart without losing or doubling anything, and a trip breaks no block |
| `ReactorGuestRules` | 6 | Strangers attach nothing to a reactor and take no fuel; two vessels side by side do not disturb each other |
| `PersonalRules` | 12 | The Personal Field Unit is filled by its owner's field only, takes nothing that ignores armour, and rests after an emergency, also after leaving and coming back |
| `ServiceRules` | 9 | One payment buys its time once; paid time cannot be printed, carried off or overflow |
| `RackRules` | 8 | Emergency Cells move one by one, save a field once each and create no energy |
| `ShipRules`, `CargoRules` | 9 | Every generator and every machine that holds something boards a ship or a bearing once, whole. The next block placed is judged by itself |
| `CommandRules` | 6 | Strangers attach nothing, change nothing, give no orders and pay nothing with a lever |
| `PacketRules` | 6 | A changed client gets nothing it may not have: permission, distance, range, size, broken bytes, floods |
| `WireRules` | 2 | Everything a player is sent can be written, also with names of 5400 characters |
| `AnchorLineRules`, `AnchorLinkRules`, `LinkRules` | 12 | Links to anchors and other fields lose energy and never make any; trust is asked all the time |
| `DockRules` | 5 | The same for the Mooring Coupler; the giving side decides |
| `CrossingRules` | 2 | Nobody rides a stranger in, nobody is too fast for a field that stands still |
| `PeopleRules` | 5 | Hearth, Sentry and Feather Field work for friends only, for Pulse only |
| `StandaloneInteractions` | 2 | Old handles to a replaced machine are dead; edits ask for permission |

Two things to know when repeating them:

- GameTest rooms lie at a random place, up to 15 million blocks out, and Sable's physics is coarse there. The same flight was measured at several places: near the middle of the world the ship went 7.6 blocks smoothly, 3 million blocks out it jumped up to 9 blocks in one tick, and from 6 million on it did not move sideways at all. The five tests of `ShotRules` with a ship that really flies therefore run near the middle, over chunks they load themselves; the rest stay in their rooms. Before that change the slow-ship test let up to 37 of 480 shots through far out. The lower number since then is not a repair: near the middle the same test on the build without the repair gave 0 of 480, too.
- Some red runs had a real cause. The packet test's field, 48 blocks in radius, reached into other rooms, and where two fields overlapped shots did get through: 99 of 480 with two fields 5 blocks apart. That is repaired (0 of 480), and the packet test now runs on its own, so that the rooms do not disturb each other.
- Another number that is no defect: up to 19 of 480 arrows "got through" on a standing ship. They were stuck in its hull, and a block of a ship has its position in another part of the world. The test now asks where they really are.

## Server scripts (automatic)

Played on the server's console. `PASS` lines are counted.

| Script | What it shows | Last result |
| --- | --- | --- |
| `persist` | Save, stop, kill and unloaded chunks lose nothing | 17 checks passed, 0 failed, 0 problem lines in the server log |
| `broken_save` | Broken numbers and types in a save neither crash nor pay | 6 checks passed, 0 failed, 0 problem lines in the server log |
| `upgrade` | A 0.11 world with six generators, their machines and three changed settings opens unchanged | 71 checks passed, 0 failed, 0 problem lines in the server log |
| `downgrade` | The way back to 0.11. Not supported: new machines vanish, new settings are lost, fields stay | 62 checks passed, 0 failed, 1 problem line in the server log (0.11 names the blocks it does not know) |
| `two_players` | An owner and a stranger join over a real connection; the stranger changes nothing | 5 checks passed, 0 failed, 0 problem lines in the server log |
| `screens` | The screens open over a real connection with only Create and Sable installed | 3 checks passed, 0 failed, 0 problem lines in the server log |

## Load (automatic, no other game or build running)

Milliseconds a server tick takes: average / 95 % are faster / 99 % are faster / worst of 400. A tick may take 50. Fields have radius 8 unless named.

| Load | 0.12 | 0.11 |
| --- | --- | --- |
| Nothing | 0.5 / 1.1 / 4.6 / 5.8 | 0.5 / 1.2 / 5.4 / 7.5 |
| 50 fields | 0.7 / 1.3 / 5.1 / 13.9 | 0.7 / 1.2 / 5.0 / 16.4 |
| 50 fields, 50 arrows every tick | 4.1 / 9.5 / 18.6 / 29.0 | 3.9 / 8.9 / 18.3 / 23.5 |
| 50 fields, 40 players | 8.0 / 15.3 / 61.7 / 243.3 | 6.5 / 12.7 / 53.0 / 103.3 |
| 50 fields, 40 players, 50 arrows every tick | 10.7 / 13.6 / 81.9 / 106.7 | 9.8 / 12.9 / 57.0 / 102.3 |
| 200 fields | 3.8 / 5.0 / 7.0 / 11.6 | 3.8 / 5.1 / 7.3 / 10.1 |
| 4 fields of radius 128 | 1.1 / 1.6 / 1.9 / 7.3 | 1.1 / 1.6 / 1.9 / 2.5 |
| 4 fields of radius 128, 50 arrows every tick | 1.5 / 1.9 / 5.5 / 30.4 | 1.4 / 1.8 / 2.2 / 27.8 |

- The table is one run each. Without players 0.12 costs what 0.11 cost.
- With forty players one run says little, so that part was repeated three times with each version, in turns. Milliseconds per tick, lowest to highest average and the average of all: calm 5 to 12 and 6.9 with 0.12, 6 to 13 and 9.3 with 0.11; under fire 11 to 31 and 20.5 with 0.12, 13 to 27 and 21.2 with 0.11. One JAR differs more from run to run than the two versions differ from each other. These runs show no slowdown, and a small one would not be visible in them.
- Under fire with forty players the average stays below 50 ms, single ticks do not: the slowest one in a hundred took 44 to 355 ms or more with 0.12, and 46 to 239 or more with 0.11, depending on the run.
- The forty players are simulated inside the server, without a network. All of them jump to another field at the same moment every five seconds; the slowest ticks are probably those, but that was not traced. Each player was sent 3.5 kB per second, 10 kB under fire (0.11: 3.3 and 10.3).
- In the runs of the table the server fell behind twice, by 2.5 and 2.1 seconds: when the script let forty players join in one tick, and when it placed 200 generators in one. With 0.11 it was once, 2.4 seconds, when the players joined.

## Pictures (seen)

Taken in the game, with Create and Sable only:

- Eight fixed scenes (dome by day, by night, from inside and worn; bubble; the Architect dome; machines; modules) compared by script with the pictures kept from before: none changed.
- Two players at once: both see the same dome, both see it break and come back.
- Screens opened over a real connection: Shield Generator, Field Architect's Table (Overview, Shape, Passage, Field access), Field Analyzer (simple and advanced), Field Anchor, Sector Distributor. Texts fit and can be read.

## Not covered

Known limits, left as they are in 0.12:

- **People and a ship that passes over them.** The passage rules stop who moves through a shell. Somebody who stands still, or walks the same way as a ship and slower, is inside when the shell has passed (by reading; no test).
- **A stranger's shot from inside a flying ship.** Once the ship has moved on from where it was fired, it counts as the crew's own and leaves. It harms nobody aboard (by reading; no test).
- **A ship that takes off with its field up** has no shell until its first Hull Skin is worked out. Measured on the small test deck: 9 to 23 ms in most runs, about one tick, 96 ms in the last full run, and 117 and 505 ms while other games ran on the same computer. For a ship of 5,900 blocks `perfCheck` measured 2.0 ms for the geometry alone in this run and 4.4 ms in an earlier one. The work is done beside the server's ticks, so a busy server stretches it.
- **A Field Anchor whose ship is gone** may take the next generator that Sable puts in the same place, if the anchor's owner may use that one anyway. It then also takes one of its seats. The way out: pick the anchor up and right-click the right generator with it.
- **After a last stand** a panel broken by the last hit stays open until it is mended (by reading).

By reading only, no test:

- The Personal Field Unit in creative mode, inside other containers, and with keepInventory.
- A reactor whose chunk unloads while its field stays loaded, and the other way round.

Not verified by anybody:

- Real play. No survival world has been played with 0.12; prices, strength and pace are calculated, not felt.
- Several real people at once. Two scripted clients have joined; forty were simulated on the server without a network.
- Networks with delay, loss or a proxy.
- Shaders, other graphics cards, macOS and Linux.
- Most mods of a large pack. Only Create, Sable and Create: Big Cannons ran next to it in these tests; claims mods never did.
- A server that runs for days. The longest run of these tests lasted 8.5 minutes. `week` plays seven compressed days and was not run on this version.
