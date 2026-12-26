# Bulwark's own field engine: behaviour specification

The 0.11 standalone line uses Bulwark's own field engine. It covers
independence from Shield Generators (SG), restart, projectile speed, energy and outward containment.
The former dual-engine setup is recorded as history in section 9. Use the [standalone checks](manual-tests-0.12.md)
for the current build. Plain SG blocks have no conversion path.

## Terms

- **Generator**: a Bulwark generator block entity (one of the six classes). It holds the `CoreAssembly`.
- **Field**: what an active generator projects. It has a **shell** (the surface), an inside and an outside.
- **Shape**: from `ShapeServer` (`ShapeSpec` for analytic shapes, a triangle mesh for hulls). Coordinates are
  generator-local: the generator block's minimum corner is the origin; on a ship this is the ship's plot space.
- **Pose**: for a field on a Sable ship, the ship's transform from plot space to world space, read each tick.

## 1. Field lifecycle

1. A field exists while its generator is on and has power, and its shape is built.
2. `BulwarkFieldEngine` maintains a set of active generators per level. It builds a snapshot of the shells and
   their poses each tick. Shot queries iterate this list and clip against each eligible shell.
3. A field is updated when its shape, size, pose or state changes. It is removed when the generator turns off, breaks,
   unloads or collapses.
4. A change invalidates the snapshot and rescans the live generators. A shot or blast already in progress
   keeps its original shell list.
5. On server stop, every field and every per-shot record is cleared.

## 2. Shots

1. **Candidates.** Every `Projectile` entity on the server, plus entities listed by compatibility code that are not
   `Projectile`s: `ShieldStops` exact class names (config `damage.shieldStopsClasses`), NTGL bullets, and others
   added in phase 6.
2. **Speed.** Projectile gates apply at every crossing speed. A recently bounced shot rolling on the same
   shell below 0.1 blocks per tick stays on its side without dealing repeated damage. The walk-through
   speed setting applies only to players and mobs.
3. **Test.** A shot is tested along the segment from where it was before its tick to where it is after. The tick does
   not skip thin shells: a CBC shell moving 10+ blocks per tick still meets a 0.004-block skin. Ships: the segment is
   brought into the field's plot space with the pose.
4. **Direction.** `ShotSweep` considers the first contact with each field in order along the segment. A
   permitted crossing grants grace on that shell alone. The first blocked crossing ends the sweep.
   - **Inward** (outside to inside) is a hit.
   - **Outward** goes through `PassageHooks.leaving` and the field's rules for the origin and direction.
   - A shot that starts inside and stays inside is not touched.
5. **The decision is Bulwark's, as today.** A hit goes to `CoreAssembly.onProjectileHit`. It answers `PASS` (the
   field blocks it), `LEAK` (it goes through, and `ShieldPassEvent` is posted) or `TURN_BACK`. What a blocked shot does
   comes from `ProjectilePolicy` and `CannonShells`:
   - blocked cannon shots stop or detonate on the side they came from, including hostile shots fired inside;
   - other shots bounce off the shell;
   - non-`Projectile` bullets are discarded;
   - Rebound on Bubble can pay Pulse to reflect shots, bounded by `max_reflections`.
   `ShotState` stays the one per-shot record.
6. **Bounce.** A bounced shot leaves the hit point on the approach side. Its reflected velocity points back
   toward that side. `ImpactHooks.recentlyBounced` limits repeated hits.
7. **Effects.** Each hit sends Bulwark's own events (`ShotCaughtPayload`, `FieldEventPayload`) and plays a sound.
   Sounds are vanilla or new Bulwark sounds; none come from SG.

## 3. Blasts

1. Use NeoForge's `ExplosionEvent.Detonate`, which gives the affected blocks and entities. Bulwark already listens to
   it in `content/module/ModuleDamage`.
2. **Centre outside a field.** `BlastFilter` removes targets when the ray to their centre enters the shell.
   The ground Dome meets the bottom of the generator block and remains open underneath. The field takes one
   hit through `ImpactHooks.onExplosion` at the nearest crossing. A fizzling field lets outside blasts through.
3. **Centre inside a field.** The blast is contained (`InternalBlast`): targets outside are
   kept out of the blast and the integrity pays, unless a gate or fallen sector is open there or the integrity
   cannot pay; then it vents.
4. **Cost.** Filtered targets are collected in sets and removed in bulk. Air positions matter because fire
   can be placed there. `BlastCost` records work when enabled.
5. CBC's own explosion classes keep their specific hooks (`HeShellDetonationMixin` and others).

## 4. Ships (Sable)

1. A field on a ship lives in plot space and moves with the ship. Shot and blast tests convert world points with the
   pose of the same tick.
2. The carrying ship is never pushed or hit by its own field.
3. Other physics objects crossing a field follow the passage rules (`SubLevelPassage`).
4. Use Sable Companion (MIT) where it offers what is needed. Sable internals are used only where Companion has no
   equivalent, and are listed in `upstream.md`.

## 5. Other things that ask "is this inside a field?"

Other consumers of the field engine and its status include
- **Beams:** `BeamShields`, CEC, Optical, Mowzie solar beam and sunstrike, NTGL lasers.
- **Passage:** `PassageHooks` entity bouncing, `FieldExtras` (teleport blocking, sanctuary, fluids, weather,
  lightning), Riftborne rift jumps, Create contraptions.
- **Display and compat:** distant fields and maps (`FieldPresence`, Xaero), Jade and CC.

## 6. The generator block entity

1. **Power.** FE comes in through NeoForge's energy capability into the field's own store (`CoreAssembly.acceptFe`).
   It stops once the store is full. Nothing is drained while the field is off.
2. **State.** Heat, on/off and the class come from the block state and the block entity. Today's player controls stay.
   The size is set at the Architect's Table, as now.
3. **Saving.** The controller writes the assembly under `create_bulwark` and its own `Active`, `BurnLeft` and
   `Fuel` fields. Preserve owner and trust attachments too. See [data formats](../../DATA_FORMATS.md).
4. **Menu.** The generator screen shows class, state, integrity, FE, intake, upkeep and fuel. Use the Table
   for sizing. Ground radius and ship clearance have different limits.
5. **Client.** Status and Hull Skin mesh payloads drive the renderer. A loaded generator and the corresponding
   distant announcement share animation state. Unloading the block releases the renderer's reference to it.

## 7. What changes for players

- Plain Shield Generators are gone with SG; Small is the first tier, with its own recipe.
- Supply furnace fuel or FE and power the generator with redstone. A collapsed field leaves no protective
  shell during lockout. With sufficient energy it protects again during cold start.

## 8. How it is checked

- Unit tests for each numbered rule above that can run without Minecraft (shape and segment maths, direction,
  bounce, blast filtering, saved-data loading).
- Use a disposable dedicated server with the exact packaged JAR for reload, persistence and combat checks.
  Run the standalone interaction GameTests separately as described in [validation](validation.md).
- The in-game list: `docs/maintainer/manual-tests-0.12.md`.

## 9. Historical dual-engine comparison (0.11.0-sa.2 only)

- **Which fields.** With `fieldEngine = bulwark` the own engine holds a field when its generator is linked
  (`runsImpacts`), on the ground, not the Hull shape, and switched on. Everything else stays with Shield Generators.
  Unpooled linked fields are held too, so a field does not swap engines when its pool runs dry.
- **Hand-over.** The generator still asks Shield Generators to keep its shield each refresh. A mixin on that request
  (`ShieldRegistryEngineMixin`) records the field for the own engine and keeps Shield Generators from registering it;
  Shield Generators' own removal releases it. The engine takes over nothing until that mixin has run once, so a
  failed mixin leaves every field with Shield Generators, never with both or neither. `Fields.in` lists both engines'
  fields and prefers the own engine's if a generator appears in both for a tick.
- **Shots** (`field/ShotSweep`): `EntityTickEvent.Pre` tests position → position + velocity, `Post` tests the move
  the entity really made (skipped when `Pre` already handled it). Up to four crossings per move, for nested fields.
  A shot leaving asks `PassageHooks.leaving`; any other crossing goes to `SgHooks.onProjectileImpact` as before. A
  blocked `Projectile` first gets the plain bounce of rule 2.6, then `afterProjectileImpact`; other weapon entities
  are reflected by a paid Mirror or removed, then `afterDiscardingImpact`.
- **Blasts** (`field/BlastFilter`): entity targets are tested at their bounding-box centre. A field in its soft
  collapse lets a blast from outside through. Removal uses hash sets with `removeAll`.
- **Cost.** 500 shots near 20 fields: 0.12 ms per tick for the shell tests (`ShotSweepBenchTest`, `perfCheck`).
