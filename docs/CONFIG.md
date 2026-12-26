# Configuration

Written by `tools/gen_config_docs.py` from the files the game creates. Do not edit this page by hand.

- **Server:** `config/create_bulwark-server.toml`. It holds the rules and applies to everybody on the server. A single-player world uses it too.
- **Client:** `config/create_bulwark-client.toml`. It changes only what you see and hear.

The game reads a changed file again without a restart. Keep a copy before you change numbers that decide fights or energy. What each shield type, perk and damage type does is not here but in data packs: see [data formats](../DATA_FORMATS.md).

## Server

### power

Kinetic power and Pulse (FC)

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `dynamoStressPerRpm` | 8.0 | 0.0 to 1024.0 | Stress impact of a Field Dynamo per RPM |
| `dynamoFcPerRpm` | 0.5 | 0.0 to 100.0 | FC per tick produced per RPM |
| `dynamoMinRpm` | 32 | 0 to 256 | Below this speed a dynamo produces nothing |
| `coreBufferFc` | 2000.0 | 0.0 to 1.0E9 | FC the core itself can buffer without capacitors |
| `capacitorFc` | 20000.0 | 0.0 to 1.0E9 | FC stored per Flywheel Capacitor |
| `creativeCellFc` | 100000.0 | 0.0 to 1.0E9 | FC per tick from a Creative Field Cell |
| `capacitorDischargeShare` | 0.5 | 0.01 to 1.0 | The share of its capacity a Flywheel Capacitor can give in one tick (the core's own buffer is not capped). Capacitors add up; a burst of actions in one tick needs more flywheels |
| `emergencyCellFc` | 40000.0 | 0.0 to 1.0E9 | Pulse an Emergency Cell puts into a field's store at once (up to its capacity) |
| `emergencyRestoreShare` | 0.35 | 0.01 to 1.0 | Emergency Rack: the largest part of a field's maximum integrity one cell restores when it stops a collapse (2 Pulse per point) |
| `emergencyCooldownTicks` | 600 | 0 to 72000 | Ticks before a field can be saved by a cell again |
| `protocolChangeoverTicks` | 100 | 0 to 12000 | Ticks a field takes to change from one operating protocol to another; meanwhile it has the worse side of both |
| `emergencyRechargeRate` | 20.0 | 0.0 to 1000000.0 | Pulse per tick an Emergency Rack takes from a healthy, quiet field to charge spent cells |
| `emergencyRechargeCost` | 1.25 | 1.0 to 100.0 | Pulse paid for each Pulse a cell stores |
| `emergencyFePerPulse` | 2.0 | 0.0 to 1000.0 | FE a cell gives for each of its Pulse while it replaces a field's failed supply (Emergency Rack, Field Anchor); 0 = never |
| `emergencyLinkRange` | 128.0 | 0.0 to 4096.0 | Blocks within which linked racks of one owner send each other a cell; 0 = never |
| `emergencyLinkLoss` | 0.5 | 0.0 to 1.0 | Part of a sent charge that is lost at the edge of that range (none right next to it) |
| `mooringRate` | 2000.0 | 0.0 to 1000000.0 | Mooring Coupler: the most FE per tick one hose takes from the field that gives |
| `mooringLoss` | 0.1 | 0.0 to 0.95 | Part of that FE lost in the hose |
| `mooringReserve` | 0.25 | 0.0 to 1.0 | Part of its FE store the field that gives always keeps |
| `mooringReach` | 8.0 | 1.0 to 32.0 | Blocks between the mouths of two couplers within which they join |
| `wardRadius` | 6.0 | 1.0 to 32.0 | Ward Plate: blocks around the plate that it protects |
| `wardShare` | 0.4 | 0.0 to 0.9 | Part of a hit next to the plate that Pulse pays for (2 Pulse per point) |
| `wardStore` | 0.1 | 0.0 to 0.5 | Size of the store for the last stand, as a part of the field's maximum integrity; 0 = no last stand |
| `wardRate` | 1.0 | 0.0 to 1000.0 | Points a tick a healthy field puts into that store (2 Pulse per point) |
| `wardTicks` | 200 | 1 to 12000 | Ticks a full store lasts when nothing hits it |
| `gyroscopicTorque` | true |  | Flywheel Capacitors on a Sable ship resist its turning (gyroscopic reaction torque -W x L; a reversed capacitor, wrenched, spins the other way so pairs cancel) |
| `gyroMomentum` | 40.0 | 0.0 to 1000000.0 | Angular momentum of one full capacitor (Sable physics units) |
| `gyroMaxImpulse` | 20.0 | 0.0 to 1000000.0 | The largest torque impulse the flywheels apply in one tick (safety clamp) |
| `lightningFc` | 30000.0 | 0.0 to 1.0E9 | Pulse a lightning bolt gives a field (through its shell or a Lightning Rod Collector) |
| `lightningOverflowDamage` | 0.02 | 0.0 to 100.0 | Energy damage per Pulse of a bolt that does not fit in the store |
| `busLossPerSegment` | 0.005 | 0.0 to 0.5 | Share of a Field Dynamo's Pulse lost per Field Bus block between it and the core (compact builds lose less) |
| `busMaxLoss` | 0.5 | 0.0 to 1.0 | The most a long Field Bus can lose |

### power.service

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `mostHours` | 168 | 1 to 8760 | Hours of paid time a Service Meter can hold. When another payment no longer fits whole, it locks what stands on it. |

### integrity

Integrity pool and regeneration

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `integrityPerMatrix` | 1000.0 | 1.0 to 1.0E9 |  |
| `regenBasePct` | 0.5 | 0.0 to 100.0 | Peak regen (% of max per second) with no Regenerator Coil |
| `regenPerCoilPct` | 0.75 | 0.0 to 100.0 | Extra peak regen per Regenerator Coil (% of max per second) |
| `regenMaxCoils` | 4 | 0 to 64 |  |
| `regenFcPerPoint` | 2.0 | 0.0 to 1000.0 |  |
| `regenDelayTicks` | 60 | 0 to 72000 | Regen pauses this long after the last hit (damage types can override) |
| `regenFloor` | 0.15 | 0.0 to 1.0 | Minimum regen shape factor so an empty pool still recovers |

### resonance

Dual-feed resonance: Pulse + generator fuel (crystals or FE) together

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `resonantIntegrityMultiplier` | 1.75 | 1.0 to 10.0 |  |
| `resonantRegenMultiplier` | 1.5 | 0.0 to 10.0 |  |
| `fuelOnlyRegenMultiplier` | 0.5 | 0.0 to 10.0 | Regen multiplier when only crystals/FE feed a linked core |
| `resonanceRampTicks` | 60 | 1 to 1200 |  |
| `resonanceHeatGain` | 1.1 | 0.0 to 10.0 | Damage heat multiplier while resonant |

### collapse

Collapse, lockout and cold start

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `lockoutTicks` | 200 | 0 to 72000 |  |
| `lockoutPerRecentCollapseTicks` | 100 | 0 to 72000 |  |
| `lockoutMaxTicks` | 1200 | 0 to 72000 |  |
| `fatigueWindowTicks` | 2400 | 0 to 720000 |  |
| `coldStartTicks` | 120 | 0 to 72000 | After collapse lockout expires, ticks spent leaky while integrity ramps up; scaled by shield type spool. |
| `coldStartFraction` | 0.1 | 0.0 to 1.0 | After cold start, initial integrity as a fraction of maximum (ramped from zero during cold start). |
| `softCollapse` | false |  | Soft collapse. A field emptied by damage does not fall: a faint 'fizzle' field stays (softCollapseShare of its maximum) that stops only small hits (arrows, debris); anything bigger, blasts and beams go through it at no cost. Emptied again while fizzling, it collapses for real. It recovers at softCollapseRecover |
| `softCollapseShare` | 0.05 | 0.01 to 0.5 | The fizzle field's integrity, as a share of the maximum |
| `softCollapseMaxHit` | 8.0 | 0.0 to 1000000.0 | The biggest hit (damage, after multipliers) a fizzle field still stops |
| `softCollapseRecover` | 0.25 | 0.05 to 1.0 | A fizzling field is a normal field again once regenerated to this share of its maximum |
| `layerOverflowShare` | 0.25 | 0.0 to 1.0 | When a Layered Shell's outer shell breaks, this share of the damage it could not hold goes on into the inner shell |
| `adaptiveHarmonics` | 0.1 | 0.0 to 0.9 | A hit of the same damage type as the last one, within harmonicsWindowTicks, costs this much less (0.10 = 10 %); a different type resets it. 0 = off |
| `harmonicsWindowTicks` | 200 | 1 to 72000 | Ticks within which a repeated damage type counts as the same attack |
| `overchargePerCoil` | 0.02 | 0.0 to 1.0 | Each Overcharge Coil builds this share of max integrity per second above the maximum, while the field is full and has Pulse (it costs twice the Pulse of regeneration) |
| `overchargeMax` | 0.3 | 0.0 to 2.0 | The most overcharge, as a share of max integrity (all coils together) |
| `overchargeDecay` | 0.01 | 0.0 to 1.0 | Overcharge fades by this share of max integrity per second (always) |

### heat

Coil temperature (degrees C)

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `ambient` | 20.0 | -100.0 to 500.0 |  |
| `pulseHeatPerCapacity` | 50.0 | 0.0 to 10000.0 | Degrees added when one action spends a full pulse capacity; shots and Mirror reflections scale by their cost |
| `finCoolingPerFace` | 0.15 | 0.0 to 100.0 | Cooling coefficient per EFFECTIVE Radiator Fin face |
| `maxFinFaces` | 48 | 0 to 1024 | Most exposed fin faces that count (more faces are reported as surplus) |
| `finFaceFalloff` | 0.95 | 0.0 to 1.0 | Each further counted face cools this share of the one before (1 = no falloff) |
| `passiveCooling` | 0.25 | 0.0 to 100.0 |  |
| `bandWarm` | 90.0 | 0.0 to 10000.0 |  |
| `bandHot` | 140.0 | 0.0 to 10000.0 |  |
| `bandOverheat` | 190.0 | 0.0 to 10000.0 |  |
| `bandMeltdown` | 240.0 | 0.0 to 10000.0 |  |
| `overheatGraceTicks` | 100 | 0 to 72000 | Ticks in the OVERHEAT band before integrity starts to drain (MELTDOWN has no grace) |
| `overheatDrainPctPerSecond` | 10.0 | 0.0 to 100.0 | Redesign 1.4: past the grace period, OVERHEAT drains this % of max integrity per second. Overheating no longer collapses the field directly: it falls when the integrity reaches zero. 0 = heat never drains |
| `meltdownDrainPctPerSecond` | 30.0 | 0.0 to 100.0 | Redesign 1.4: the same drain in the MELTDOWN band, which starts at once |
| `hotIntegrityPenalty` | 0.2 | 0.0 to 1.0 |  |
| `warmRegenMultiplier` | 0.9 | 0.0 to 1.0 |  |

### damage

Damage model

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `angleMin` | 0.25 | 0.0 to 1.0 | Minimum angle-of-incidence factor |
| `defaultK` | 1.0 | 0.0 to 1000.0 | K in the fallback formula k * 1/2 * mass * speed^2 |
| `defaultMinDamage` | 1.0 | 0.0 to 1000000.0 |  |
| `defaultMaxDamage` | 400.0 | 0.0 to 1000000.0 |  |
| `explosionPerRadius2` | 20.0 | 0.0 to 1000000.0 | Explosive damage per radius squared |
| `panelStress` | true |  | The shell is split into 32 panels; focused hits stress a panel and open a persistent breach there (shots and beams go through it) until the stress fades |
| `panelCapacity` | 0.15 | 0.01 to 10.0 | The damage one panel takes before it breaks, as a share of max integrity |
| `panelStressDecay` | 0.08 | 0.0 to 10.0 | Share of a panel's capacity its stress fades by per second |
| `panelReseal` | 0.3 | 0.0 to 0.99 | An open panel reseals when its stress fell to this share of its capacity |
| `breachSpread` | 0.5 | 0.0 to 10.0 | Extra stress a hit adds to a panel next to an open breach (0.5 = +50 %) |
| `cbcExplosionRadiusScale` | 0.3333333333333333 | 0.01 to 1.0 | Create Big Cannons explosions report 3 x their power as radius (an HE shell: 36); a field takes them at this share of it (1/3 = the shell's own power, 12 for HE: 2,880 raw) |
| `explosionMaxRadius` | 16.0 | 1.0 to 256.0 | The largest blast radius a field takes damage for (20 x r^2 at the shell) |
| `interceptNtglBullets` | true |  | Let shields stop NukaTeam's Gun Lib (Create: Gunsmithing) bullets |
| `shieldStopsClasses` | ["com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBall", "com.bobmowzie.mowziesmobs.server.entity.effects.EntityPoisonBall", "com.bobmowzie.mowziesmobs.server.entity.effects.geomancy.EntityBoulderProjectile", "net.sweenus.simplyswords.entity.DawnquiverArrowEntity", "net.sweenus.simplyswords.entity.GloampiercerSpearEntity", "net.sweenus.simplyswords.entity.RunicSlashProjectileEntity", "com.drmangotea.tfmg.content.items.weapons.explosives.napalm.NapalmBombEntity"] |  | Weapon entities of other mods that are not Projectiles (so they used to fly through shields), by exact Java class name; subclasses are not included. Shields stop them like Scorched Guns bullets. Add your own; empty = none |
| `shellsDetonateAtFields` | true |  | Create Big Cannons shells (and those of its add-ons) detonate where they meet a field instead of bouncing off; solid shot and autocannon rounds stop there. What is inside is not hurt; the field takes the blast |
| `cannonExplosionsDropNoItems` | true |  | Blocks broken by an explosion of Create Big Cannons or one of its add-ons (and of Create: Energy Cannons) drop no items and no experience, wherever it happens, and their loot is never worked out, so big shells stall the game less. Chests and loaded cannon parts still give back what they hold. false = they drop as usual |
| `outwardShotBaseFraction` | 0.05 | 0.0 to 1.0 | Every projectile (each missile of a rack on its own) fired from inside pays Pulse by its own damage: this fraction of the Pulse capacity for a shot of the reference damage (mirror.refDamage, 250 = an HE shell), in proportion to its damage (profile data, or the size/speed estimate for an unknown mod). A shot that cannot be paid does not leave: it detonates or stops inside the shell. 0 = shots are free |
| `outwardShotMinFraction` | 0.001 | 0.0 to 1.0 | The cheapest a shot leaving the field can be, as a share of the Pulse capacity |
| `interceptEnergyCannonsLaser` | true |  | Let shields stop the Create: Energy Cannons laser (it no longer burns or hurts anything behind the field) |
| `interceptOpticalBeams` | true |  | Create Optical light beams coming from outside end at a raised field, unless its passage rules let shots in (beams from inside go out) |
| `energyCannonsLaserDamagePerTick` | 25.0 | 0.0 to 1000000.0 | Energy damage the Energy Cannons laser does to a Bulwark field per tick of firing (20 ticks a second) |
| `energyCannonsLaserHeatScale` | 0.25 | 0.0 to 10.0 | Coil heat of the laser, as a multiple of the energy damage type's heat (0.25 with 25 damage a tick heats about as fast as in earlier versions) |
| `energyCannonsLaserPanelScale` | 0.2 | 0.0 to 10.0 | Panel stress of the laser (breaches), as a multiple of the energy damage type's. At 0.2 a single laser drains a large field before it can open a breach; a small field breaches when it is nearly spent |
| `interceptMowzieSolarBeam` | true |  | Let shields stop Mowzie's Mobs solar beam (Umvuthi, Sol Visage): nothing behind the field is hurt. The beam is still drawn through the field on screen |
| `mowzieSolarBeamDamagePerTick` | 4.0 | 0.0 to 1000000.0 | Thermal damage the solar beam does to a Bulwark field per tick (20 ticks a second) |
| `interceptMowzieSunstrike` | true |  | A field with a top is a roof for Mowzie's Mobs sunstrikes: a strike that would land inside it fizzles and the field takes the hit once (open-topped types and an open top side let it through) |
| `mowzieSunstrikeDamage` | 40.0 | 0.0 to 1000000.0 | Thermal damage one sunstrike does to the Bulwark field that stops it |

### damage.projectiles

Projectiles a field blocks. Separate from the Repulsion slider, which only pushes entities

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `bounceStrength` | 0.35 | 0.0 to 1.0 | Speed kept by an ordinary projectile (arrow, trident...) that bounces off a field, as a share of its speed (0 = it is stopped and removed at the shield, never left resting on it) |
| `shellBounceChance` | 0.0 | 0.0 to 1.0 | Chance that a cannon shell or missile bounces off instead of detonating (or stopping) at the shield. One roll per shot and tick. 0 = always detonates |
| `maxBounces` | 3 | 0 to 64 | Most soft bounces of one projectile; after that it detonates, stops or is removed |

### damage.mirror

Mirror Shell spends Pulse. Curve B scales with projectile damage and doubles for each reflection of the same shot. A reference HE hit (250 damage) costs 15% of pulse capacity; an AP hit (562 damage) costs about 34%. Without enough Pulse or past maxReflections, the shot detonates or stops at the shield.

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `basePulseFraction` | 0.15 | 0.0 to 1.0 |  |
| `refDamage` | 250.0 | 1.0 to 1000000.0 |  |
| `growth` | 2.0 | 1.0 to 10.0 |  |
| `maxReflections` | 3 | 0 to 16 | Most times one shot can be thrown back (a projectile profile's max_reflections can lower it) |
| `minPulseFraction` | 0.001875 | 0.0 to 1.0 |  |
| `maxPerTick` | 8 | 0 to 256 | Most reflections one field makes per tick (the rest fail closed) |

### threatRelay

Create Radar Threat Relay

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `range` | 128.0 | 1.0 to 10000.0 | Hostile contacts within this many blocks raise the field |
| `quietTicks` | 600 | 0 to 72000 | With no hostile for this long, a relay puts the field on standby |

### debug

Diagnostic traces in the log; only for collecting a bug report

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `mirrorTrace` | false |  | Log Mirror impact decisions and confirmed projectile movement |
| `fieldStateTrace` | false |  | Log field state transitions with activation, FE, integrity, heat, and lockout context |

### riftborne

Create Riftborne jumps

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `riftShock` | 30.0 | 0.0 to 1000.0 | Coil temperature added by a rift jump |
| `transitTicks` | 40 | 0 to 1200 | The field is down this long during a jump |

### energy

FE pays maintenance and generator burn; Pulse (FC) pays actions

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `requireFe` | true |  | On: every field pays its FE upkeep each tick from its generator's store. Off: fields hold without FE (furnace fuel is then not burned either); Pulse action costs remain. For creative or test worlds. |
| `fePerTickBase` | 20.0 | 0.0 to 1000000.0 | FE per tick for a 64 square block shell at power x1 (a radius-8 dome is about 402 square blocks) |
| `areaExponent` | 1.25 | 0.5 to 3.0 | Upkeep grows with (area / 64) to this power: above 1, big shields cost more than their size |
| `powerRampTicks` | 60 | 0 to 1200 | Ticks the field needs to raise its running power by x1 (an overdrive from x1 to x3 takes twice this). Lowering the power is immediate. 0 = no ramp. |
| `powerExponent` | 2.0 | 0.5 to 4.0 | Upkeep grows with the power level to this power: 2 = power x2 costs x4 |
| `maxInputPerTick` | 100000 | > 0 | Unused by the six generator classes: their body intake is part of the class and Field Energy Ports add their own rate. Kept so older config files load unchanged |
| `coldStartNeedsPower` | true |  | After a lockout, a field only starts its cold start when its FE intake covers its upkeep and generator burn, or its store holds enough for the whole cold start. Otherwise it waits in lockout ("awaiting power") instead of starting, collapsing "unpowered" and locking out again every few seconds |
| `bufferSeconds` | 30.0 | 1.0 to 600.0 | Maximum FE reserve as seconds of calculated field maintenance. Energy Ports add transfer rate, not storage. |
| `standbyFraction` | 0.05 | 0.0 to 1.0 | Fraction of normal field maintenance charged while the field is in standby |
| `startupSeconds` | 10.0 | 0.0 to 600.0 | Maintenance-equivalent FE charged once when reactivating from standby |
| `portMaxRatePerTick` | 100000000 | > 1000 | The highest intake a Field Energy Port can be set to, in FE per tick (the generator body takes its class's own intake; every port adds its rate on top and takes no module slot) |
| `starveDrainPctPerSecond` | 10.0 | 0.0 to 100.0 | Without its full upkeep a field loses this % of max integrity per second (scaled by the unpaid share). Values below 1 are raised to 1: a field without power always falls |
| `starveGraceTicks` | 20 | 0 to 1200 | Number of short FE ticks before integrity drains. Repairs pause immediately. Grace recharges when the store holds enough FE for the configured number of upkeep and burn ticks. |
| `upkeepScale` | 1.0 | 0.0 to 100.0 | Multiplies every generator's FE upkeep. 1 = the balance in docs/maintainer/energy-model.md |
| `linkedUpkeepScale` | 0.75 | 0.0 to 4.0 | Upkeep multiplier of the pre-0.10 area formula. The six generator classes do not use it (their upkeep follows upkeepScale); kept so older config files load unchanged |
| `strengthRefMatrices` | 8.0 | 1.0 to 1024.0 | The upkeep also follows the field's strength. A field with this many Integrity Matrices pays the area-based upkeep as it is; fewer pay less, more pay more (see strengthExponent / strengthMin). |
| `strengthExponent` | 1.0 | 0.0 to 4.0 | Upkeep x (matrices / strengthRefMatrices)^this (1 = in proportion to the matrices) |
| `strengthMin` | 0.25 | 0.0 to 1.0 | The smallest strength factor (a field with 0-2 matrices still pays this share) |
| `fuelFePerBurnTick` | 30 | 0 to 10000 | A generator burns furnace fuel from its fuel slot into its FE store: this much FE per burn tick (coal = 1600 burn ticks). Fuel burns only while the store has room. 0 = fuel does nothing |
| `fuelBurnTicksPerTick` | 8 | 1 to 1000 | The most burn ticks a generator uses per game tick (its fuel power cap is this x fuelFePerBurnTick) |
| `defaultBrownout` | "weaken" |  | What a field gives up when its FE intake cannot hold its draw, until its owner picks one: weaken = lower the running power (down to x0.5), shrink = lower the size (down to x0.5; ships and the Hull Skin weaken), sectors = drop sides (ventral, aft, dorsal, port, starboard; never fore), hold = full strength until the FE store is empty, then it starves and collapses (the rule before 0.8) |
| `brownoutTargetFill` | 0.5 | 0.0 to 1.0 | The share of its FE store a governed field steers toward (the rest covers short dips) |
| `brownoutGain` | 1.0 | 0.0 to 10.0 | How hard the governor steers: the field may draw intake x (1 + gain x (fill - target)) |
| `pulseReserveShare` | 0.3 | 0.0 to 1.0 | With the Pulse priority 'regeneration', actions leave this share of the Pulse store to regeneration; with 'defense', regeneration leaves it to shots, reflections and pushes |
| `alertSeconds` | 15.0 | 0.0 to 600.0 | Warn the owner and nearby players when the FE store will be empty within this many seconds (also when the brownout starts holding the field back). 0 = no warnings |

### sectors

Field sectors: six sides, each with its own share of the integrity pool

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `sectorMode` | false |  | Split every field into 6 sectors (fore, aft, port, starboard, dorsal, ventral). A sector that runs out opens on its side while the others hold; the field collapses when all six are down. Off = one shared pool (as before) |
| `spill` | 0.5 | 0.0 to 1.0 | Share of the damage beyond a broken sector that spills to its 4 neighbours (the rest goes through) |
| `balancePerSecond` | 0.2 | 0.0 to 5.0 | How fast integrity flows from full sectors to drained ones (fraction of the gap per second) |
| `reopenAt` | 0.25 | 0.01 to 1.0 | A broken sector closes again once regeneration refills it to this fraction of its share |
| `threatFocusShare` | 0.5 | 0.0 to 1.0 | With a Threat Relay, the sector facing the nearest hostile gets at least this share of regeneration |

### caps

Caps

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `maxModulesPerCore` | 24 | 1 to 4096 |  |
| `accessOperatorBypass` | true |  | Operators may edit any field (and manage its trust list) |
| `accessCreativeBypass` | true |  | Players in creative may edit any field |
| `accessGuardPlacement` | true |  | Players who may not edit a field cannot attach machines or Field Buses to its generator or bus |
| `accessComputerApproval` | true |  | A ComputerCraft computer controls a field only after its owner, or a player they trust, approves it. Off = any computer connected to a field controls it |
| `hullSkinGlued` | true |  | On ships the Hull Skin follows and merges the exposed outer block faces. Off = a rounded box fitted around the ship |
| `hullSkinRenderOffset` | 0.004 | 0.0 to 0.1 | Visual-only gap between the block surface and the Hull Skin, in blocks. Collision stays on the exact outer block faces. This does not scale with Size. Old default 0.01 uses the new 0.004 gap. |
| `hullSkinPartialBlocks` | false |  | Fit the drawn Hull Skin to slab and stair profiles (more work to build the mesh). Collision is unchanged. The usual block mesh is used if the detailed mesh exceeds its budget. |
| `hullSkinSealOpenings` | 1 | 0 to 2 | Drawn Hull Skin only: bridge openings up to 2 x this many blocks wide (doors, windows, hatches), so the rooms behind them count as inside the ship and their walls are not coated. 0 = coat every surface the outside air reaches. Collision is unchanged: it stays on the exact outer block faces |
| `hullSkinSkipAppendages` | true |  | The Hull Skin wraps the hull, not its thin parts. A block is wrapped when it lies in a solid 2 x 2 square of the ship; antennas, masts, cannon barrels and lone blocks (a wheel mount) stick out. The generator is always wrapped. Off = wrap every block |
| `hullSkinMaxTriangles` | 8000 | 1000 to 8192 | Most triangles of the drawn skin. The server sends at most 8192 to the players (HullMeshPayload), so this cannot go higher |
| `hullSkinMaxCollisionTriangles` | 4000 | 200 to 8192 | Most triangles of the collision skin. Every entity and projectile near the ship is tested against the ones near it (caps.collisionIndex; without the index, against all of them). Past it a coarser 2x2x2 skin is used (up to 1 block of clearance) |
| `maxFieldsPerOwner` | 0 | 0 to 4096 | Most Bulwark fields (generators with modules) one player may own across the server. A field over the limit stays down and its modules stay unclaimed. 0 = no limit |
| `maxBusBlocksPerCore` | 128 | 1 to 65536 |  |

### reactor

Field Reactor (0.12). The numbers behind it: tools/reactor_model.py

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `outputScale` | 1.0 | 0.01 to 20.0 | Multiplies every reactor's output; fuel lasts as long as before |
| `fuelScale` | 1.0 | 0.01 to 100.0 | Multiplies the energy of every fuel item |
| `heatScale` | 1.0 | 0.0 to 10.0 | Multiplies the heat every fuel makes |
| `maxFins` | 16 | 0 to 60 | Radiator Fins on the shell that cool one reactor |
| `circulatorStressPerRpm` | 4.0 | 0.0 to 1024.0 | Stress of a Reactor Circulator, SU per RPM |

### passage

Passage rules (Field Architect's Table, Passage tab)

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `enabled` | true |  | Master switch. Off: every field behaves like the base mod, whatever its rules say |
| `entityChecksPerTick` | 96 | 0 to 4096 | Most entity crossings tested per field per tick (players, mobs, items...). Projectiles are not counted: the base mod tests those |
| `globalEntityChecksPerTick` | 2048 | 0 to 1048576 | Most entity crossings tested per tick by ALL fields of a dimension together. The fields take turns starting first, so a server with many fields shares the work fairly |
| `defaultRepel` | 0.35 | 0.0 to 1.0 | Repulsion of a field whose own setting is not set: how hard the passage rules push back ENTITIES they refuse (players, mobs, items...). It does not touch projectiles; their bounce is damage.projectiles.* (bounceStrength, shellBounceChance) |
| `repelPulsePerBounce` | 40.0 | 0.0 to 1000000.0 | Pulse a field spends to throw back something moving at 1 block per tick at full Repel (scales with speed and the Repel setting) |
| `shipRamDamage` | 2.0 | 0.0 to 1000000.0 | Impact damage a physics object (Aeronautics ship, block with physics) does when it rams a field whose rules shut it out, per block/second of speed into the field and per block of its size (cube root of its volume) |

### passage.options

Field options (Passage tab, second page). Upkeep values are extra shares of the field's FE upkeep while the option is on and the field is up (0.5 = +50 %)

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `solidUpkeep` | 0.5 | 0.0 to 100.0 | Solid: nothing crosses either way |
| `sanctuaryUpkeep` | 0.25 | 0.0 to 100.0 | Sanctuary: no hostile mob spawns inside |
| `teleportUpkeep` | 0.05 | 0.0 to 100.0 | Teleport blocking |
| `weatherUpkeep` | 0.05 | 0.0 to 100.0 | Weather: no rain or snow inside |
| `fluidsUpkeep` | 0.1 | 0.0 to 100.0 | Fluid blocking (and the air pocket) |
| `fluidDepthUpkeep` | 0.01 | 0.0 to 10.0 | Extra share per block of water above an underwater field (deep fields cost more) |
| `pocketColumnsPerTick` | 16 | 1 to 1024 | Air pocket: columns of the field cleared of water per tick (higher = faster, more work) |
| `repulsePulsePerPush` | 60.0 | 0.0 to 1000000.0 | Hostile repulsion: Pulse per push |
| `repulseDamage` | 1.0 | 0.0 to 1000.0 | Hostile repulsion: damage a pushed mob takes (at most once a second per mob) |
| `lightningDamage` | 40.0 | 0.0 to 1000000.0 | Weather: integrity damage when lightning strikes the field instead of the inside |

### visibility

Large fields seen from far away

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `distantFields` | true |  | Players also receive the look of a large field while its generator is outside the area their game has loaded. Off = such a field can be an invisible wall. No chunk is ever loaded for this |
| `minimumRadius` | 32.0 | 1.0 to 1024.0 | Only fields at least this large (blocks of radius) |
| `maximumRange` | 384.0 | 16.0 to 4096.0 | Farthest distance from the field's surface at which a player receives it. The range grows with the field (4 blocks per block of radius, at least 112) |
| `buriedFields` | false |  | Also send fields that lie completely under the ground. Off keeps underground bases secret |
| `mapAccess` | "NEARBY" | OFF, ALLIES, NEARBY | Who may see large fields on Xaero's Minimap and World Map: OFF, ALLIES (the owner, trusted players and the owner's team) or NEARBY (everyone who is near enough to see the field in the world) |

### anchor

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `range` | 96 | 8 to 1024 | How far from its generator a Field Anchor can be fed, in blocks |
| `lossAtRange` | 0.5 | 0.0 to 0.95 | Share of the FE lost at the full range; nearer anchors lose less, in proportion to the distance |
| `generatorKeeps` | 0.5 | 0.0 to 1.0 | A generator sends FE only from the part of its store above this share |
| `anchorsPerGenerator` | -1 | -1 to 64 | Field Anchors one generator feeds at once. -1 = by class: Small 1, Hull and Medium 2, Big 4, Large 6, Gigantic 8 |

### personal

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `enabled` | true |  | Personal Field Units work: they protect their wearer, fill up and take cells. Off: they keep their charge and do nothing |
| `pulsePerHealthPoint` | 1000.0 | 1.0 to 40000.0 | Pulse a Personal Field Unit pays per health point it takes (a full unit holds 40,000) |

## Client

### visuals

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `customRenderer` | true |  | Draw Bulwark-linked fields with Bulwark's data-driven renderer (false = base mod look) |
| `defaultStyle` | "create_bulwark:riveted_bulkhead" |  | Style used when a field has no Pattern Projector |
| `opacity` | 1.0 | 0.0 to 3.0 | Global field opacity multiplier |
| `effectIntensity` | 1.0 | 0.0 to 2.0 | Impact effects intensity (ripples, particles, shake) |
| `lodNear` | 48.0 | 0.0 to 1024.0 | Beyond this distance, layers listed in a pattern's lod are dropped |
| `lodFar` | 128.0 | 0.0 to 4096.0 | Beyond this distance only the first layer is drawn |
| `lowShieldGeometry` | true |  | Reduce shield render mesh detail on this client. Collision is unchanged. |
| `shaderGlow` | 1.5 | 0.0 to 3.0 | While a shader pack is on: strength of the field's glowing lines, rims, impact waves and ground ring (1 = as without shaders) |
| `hullSkinOutsideOnly` | true |  | Draw a ship's Hull Skin only from the outside: the crew does not see it on walls, floors and windows from inside the ship. Off = both sides |
| `distantRange` | 384.0 | 64.0 to 4096.0 | Farthest a large field is drawn, in blocks from its surface. Smaller fields are drawn less far (4 blocks per block of radius, at least 112) |
| `approachHighlight` | true |  | Show a lattice on the part of a field you are about to hit, when that field would stop you or your vehicle |

### budgets

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `maxRipplesPerField` | 12 | 0 to 64 |  |
| `particlesPerSecondPerField` | 120 | 0 to 5000 |  |

### accessibility

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `reducedFlashing` | false |  | No pulses, flicker or flashes |
| `colorblind` | false |  | Integrity colours use a blue→yellow palette |
| `cameraShake` | true |  |  |
| `reducedMotion` | false |  | Machines show their state with steady light instead of sweeps, spins and breathing |

### blocks

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `animationDistance` | 40 | 16 to 64 | Bulwark blocks farther than this (blocks) skip their reaction and motion layer |

### map

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `minimap` | true |  | Show large shields on Xaero's Minimap, when it is installed |
| `worldMap` | true |  | Show large shields on Xaero's World Map, when it is installed |
| `fieldColor` | true |  | Draw each shield in its own colour (false = the colour below) |
| `color` | 5949690 | 0 to 16777215 | Map colour when fieldColor is false, as 0xRRGGBB |
| `outlineOpacity` | 70 | 0 to 100 | Opacity of a shield's outline on the map, in percent |
| `fillOpacity` | 12 | 0 to 100 | Opacity of the area inside a shield on the map, in percent |

### sound

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `humVolume` | 1.0 | 0.0 to 2.0 | Volume of the running hum of nearby fields and machines (0 = off) |

### debug

| Setting | Default | Limits | What it does |
| --- | --- | --- | --- |
| `cullOffScreen` | true |  | Do not build the parts of a field that are off screen (faster, same picture). Turn off only if a shader pack that bends the world makes parts of a field vanish near the screen edge |
| `joinTriangles` | true |  | Build two neighbouring field triangles as one quad (faster). Turn off if a shader pack shades fields differently |
| `renderStats` | false |  | Log the field renderer's CPU time and triangle counts every 400 frames |
