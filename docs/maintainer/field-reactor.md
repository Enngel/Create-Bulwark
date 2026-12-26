# Field Reactor

A multiblock that burns processed fuel and feeds shield fields only. This page holds the design rules and the balance tables. Players find the rest in the Field Manual.

## Rules the code keeps

- **Fields only.** No reactor block has an energy capability. The Reactor Field Coupling writes into the store of the one field that claimed it, and never into a Field Anchor: anchors live on what their generator spares, so a reactor cannot become a wireless power line.
- **Nothing for free.** FE is counted in whole units. Each FE leaves the charge of one fuel item, passes the buffer and leaves it only when a field really took it. Each used item gives one spent item. Spent items recycle to less than went in.
- **The server decides.** The client gets numbers twice a second and moves its parts after them.
- **No forced chunks.** The console checks its vessel every half second without loading anything. While part of it is unloaded the reactor stands still: it burns, cools and delivers nothing.
- **Blocks are the truth.** A casing keeps its place in the vessel in its block state, and every part finds its console from the blocks around it. No position is saved, so contraptions and ships can carry a reactor.
- **A failure harms nobody.** At 1000 degrees the rods drop, the vents open and the charge in the core is lost. No block breaks.
- **Permission.** The controls ask the server: whoever may build there and may edit every field the reactor feeds.

## Where things are

| Part | File |
| --- | --- |
| Simulation without Minecraft | `content/reactor/ReactorCore`, `ReactorRules`, `FuelGrade` |
| Vessel shape | `content/reactor/ReactorStructure`, `ReactorCell`, `ReactorLookup` |
| World side | `content/reactor/ReactorConsoleBlockEntity` and the three machines on the shell |
| Client | `content/reactor/ReactorView` (numbers, easing, goggles), `client/block/ReactorRenderers`, `client/block/ReactorGuide` |
| Registration | `registry/ReactorRegistry` |
| Computers | `compat/cc/ReactorPeripheral` (`bulwark_reactor`) |
| Tests | `ReactorCoreTest`, `ReactorRulesTest`, `ReactorStructureTest`; GameTests in `bwprobe/ReactorVesselRules` |
| Models | `art/blockbench/machines/reactor_*.bbmodel`, `field_reactor_console.bbmodel` |

Fuel grades are item tags, so a pack can add its own fuel: `create_bulwark:reactor_fuel/crude`, `clad` and `resonant`. Coolants are the fluid tag `create_bulwark:reactor_coolant`. Output, energy per item, heat, the number of fins and the circulator's stress are in the `reactor` section of the server config.

## Balance

Calculated by `python -B tools/reactor_model.py --markdown`. Three rows were checked in the game: three resonant stages with three circulators at 256 RPM settle at 688 degrees and trip 27 seconds after the water is gone (`tools/server_lab/scripts/reactor_heat.txt`), and a Large field at r 48 takes 5748 FE/t (`tools/client_lab/scenes/demo_reactor.txt`). The others are not measured. `ReactorCoreTest` ties the Java code to these numbers. Temperatures are in degrees, output in FE per tick.

### Full output by fuel and stages (FE/t), and how long one fuel item lasts at full output

| fuel | energy per item | 1 stage | 2 stages | 3 stages | least level | 0 to 100 % | decay heat |
|---|---|---|---|---|---|---|---|
| crude | 10.0M FE | 20k (25.0 s) | 50k (10.0 s) | 100k (5.0 s) | 10 % | 67 s | 0 % |
| clad | 800.0M FE | 640k (62.5 s) | 1.6M (25.0 s) | 3.2M (12.5 s) | 15 % | 25 s | 5 % |
| resonant | 25.00G FE | 20.0M (62.5 s) | 50.0M (25.0 s) | 100.0M (12.5 s) | 25 % | 10 s | 15 % |

### Temperature after 40 minutes at full demand (degrees), or the trips on the way

| fuel and stages | dry | 16 fins | 1 circulator, 64 RPM | 1 circulator, 256 RPM | 3 circulators, 256 RPM |
|---|---|---|---|---|---|
| crude, 1 | 788, 100 % | 435, 100 % | 527, 100 % | 507, 100 % | 502, 100 % |
| crude, 2 | 938, 77 % | 480, 100 % | 580, 100 % | 522, 100 % | 507, 100 % |
| crude, 3 | 988, 63 % | 527, 100 % | 643, 100 % | 540, 100 % | 514, 100 % |
| clad, 1 | 5 trips | 537, 100 % | 665, 100 % | 544, 100 % | 515, 100 % |
| clad, 2 | 8 trips | 740, 100 % | 960, 71 % | 595, 100 % | 532, 100 % |
| clad, 3 | 9 trips | 918, 82 % | 6 trips | 655, 100 % | 553, 100 % |
| resonant, 1 | 21 trips | 949, 74 % | 17 trips | 672, 100 % | 558, 100 % |
| resonant, 2 | 24 trips | 19 trips | 22 trips | 995, 61 % | 619, 100 % |
| resonant, 3 | 26 trips | 24 trips | 25 trips | 21 trips | 691, 100 % |

### What a field needs (the smallest reactor that holds it at 80 % load or less; the field's own store covers its peaks)

| field | holds at FE/t | peak FE/t | reactors | load | fuel items per hour | coal for the same FE per hour |
|---|---|---|---|---|---|---|
| Big, r 32, x1 | 1920 | 3360 | 1 x crude, 1 | 10 % | 13.8 | 2880 |
| Large, r 48, x1 | 5748 | 9197 | 1 x crude, 1 | 29 % | 41.4 | 8622 |
| Gigantic, r 64, x1 | 12k | 18k | 1 x crude, 1 | 62 % | 89.2 | 19k |
| Large, r 96, x4, 16 matrices | 736k | 1.2M | 1 x clad, 2 | 46 % | 66.2 | 1.1M |
| Gigantic, r 128, x5, 16 matrices | 2.2M | 3.2M | 1 x clad, 3 | 69 % | 199.4 | 3.3M |
| Gigantic, r 192, x12, 40 matrices | 48.7M | 70.6M | 1 x resonant, 3 | 49 % | 140.1 | 73.0M |
| Gigantic, r 256, x20, 64 matrices | 354.5M | 514.0M | 5 x resonant, 3 | 71 % | 1021.0 | 531.8M |

### Cold start and loss of coolant

| case | result |
|---|---|
| crude, 1: one full-output second delivered after | 71 s, 0.54 items |
| crude, 3: one full-output second delivered after | 71 s, 0.69 items |
| clad, 1: one full-output second delivered after | 46 s, 0.80 items |
| clad, 3: one full-output second delivered after | 46 s, 0.86 items |
| resonant, 1: one full-output second delivered after | 34 s, 0.60 items |
| resonant, 3: one full-output second delivered after | 34 s, 0.66 items |
| crude, 3: coolant lost at full output (514 degrees) | 759 degrees, 100 % after 5 minutes |
| crude, 3: coolant lost and scrammed at once | peaks at 514 degrees |
| clad, 3: coolant lost at full output (553 degrees) | trips after 147 s |
| clad, 3: coolant lost and scrammed at once | peaks at 553 degrees |
| resonant, 3: coolant lost at full output (691 degrees) | trips after 27 s |
| resonant, 3: coolant lost and scrammed at once | peaks at 733 degrees |

### Against Field Dynamos built from the same metal (a dynamo gives Pulse, not FE; 2 FE per Pulse is what an Emergency Cell charges)

| reactor | metal, ingots | FE/t: crude, clad, resonant | dynamos for that metal | their Pulse/t at 256 RPM | worth in FE/t | stress they need |
|---|---|---|---|---|---|---|
| 1 stage, injector, coupling, circulator | 79 | 20k, 640k, 20.0M | 15 | 1895 | 3791 | 30k SU |
| 2 stages, injector, coupling, circulator | 96 | 50k, 1.6M, 50.0M | 18 | 2296 | 4592 | 37k SU |
| 3 stages, injector, coupling, circulator | 112 | 100k, 3.2M, 100.0M | 21 | 2697 | 5393 | 43k SU |

### What the fuel costs per hour (raw materials)

| field | fuel | items | coal | cinder flour | redstone | copper | resonant brass | sturdy sheets | lava, buckets |
|---|---|---|---|---|---|---|---|---|---|
| Big, r 32, x1 | crude | 13.8 | 14 | 14 | 6.9 | 0 | 0 | 0 | 0 |
| Large, r 48, x1 | crude | 41.4 | 41 | 41 | 21 | 0 | 0 | 0 | 0 |
| Gigantic, r 64, x1 | crude | 89.2 | 89 | 89 | 45 | 0 | 0 | 0 | 0 |
| Large, r 96, x4, 16 matrices | clad | 66.2 | 199 | 199 | 99 | 66 | 0 | 0 | 0 |
| Gigantic, r 128, x5, 16 matrices | clad | 199.4 | 598 | 598 | 299 | 199 | 0 | 0 | 0 |
| Gigantic, r 192, x12, 40 matrices | resonant | 140.1 | 841 | 841 | 420 | 280 | 280 | 140 | 70 |
| Gigantic, r 256, x20, 64 matrices | resonant | 1021.0 | 6126 | 6126 | 3063 | 2042 | 2042 | 1021 | 510 |

### What a failure costs

| fuel, 3 stages | warning before the trip | lost fuel | worth | no output for | buffer covers | full output again after |
|---|---|---|---|---|---|---|
| crude | never trips | half an item on average | 5.0M FE | 20 s | 7 s at full demand | 86 s |
| clad | 147 s | half an item on average | 400.0M FE | 20 s | 7 s at full demand | 45 s |
| resonant | 27 s | half an item on average | 12.50G FE | 20 s | 7 s at full demand | 30 s |

After three trips within ten minutes of running, a player has to reset the console. No block is harmed by a trip.

### Target checks

| check | result | value |
|---|---|---|
| R1 the largest Gigantic needs more than one and at most six of the largest reactors | PASS | 5 |
| R2 a one-stage crude reactor runs dry without tripping | PASS | 788 degrees |
| R3 no three-stage reactor above crude holds full output dry | PASS |  |
| R4 three circulators hold every reactor below the derating temperature at full output | PASS |  |
| R5 a cold start gives power within two minutes | PASS | 71 s |
| R6 losing the coolant leaves at least 15 s before a trip | PASS |  |
| R7 a scram in time never trips, even without coolant | PASS |  |
| R9 even the poorest reactor beats dynamos of the same metal at least five times | PASS | 5 times |
| R10 a trip costs less than two minutes of output | PASS | 86 s |
| R8 every field above needs at most one fuel item every 2 s | PASS |  |

