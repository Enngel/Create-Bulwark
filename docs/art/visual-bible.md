# Create: Bulwark visual bible

Rules for every block, icon and effect of the mod. They come from what the owner approved and rejected, not from
taste: the module cages of November 2026 were rejected as "repeated brass cages, flat textures, generic procedural
look"; the Radiator Fins, Flywheel Capacitor, Integrity Matrix and Frequency Modulator set the standard that followed.

Most pictures are drawn from the shipped models: after changing an asset, run `python tools/art_bible_sheets.py`. The
`ingame_*` pictures are screenshots of the test client; `python tools/art_bible_sheets.py --photos <runs>` cuts them out.
Section 14 shows every block.

## 1. The idea in one sentence

Bulwark machines are heavy industrial equipment that happens to hold a field: iron carries, brass is touched, copper
conducts, ceramic insulates, and light appears only where energy really is.

## 2. Palette

![Palette](img/palette.png)

- One material, one ramp, 3 to 5 steps on a face. Highlights go warmer, shadows go cooler.
- Neighbouring materials must differ in lightness, not only in hue. Check the sheet in greyscale if in doubt.
- Cyan is Pulse and the field. Blue is FE, in screens too (`UiTheme.FE`, `#3D6FE0`). Purple is looks, patterns and creative. Orange is heat. Red with amber
  stripes is danger. Do not borrow these colours as decoration.
- Resonant brass and what is made of it (Resonant Fuel Rod, Emergency Cell) carries a violet shimmer. A reactor that burns
  resonant rods therefore glows violet; the other two fuels glow orange and yellow.
- Create's own ramps (andesite, brass, copper) stay for parts that turn on a shaft.

## 3. Materials

| Material | Use | How it is painted |
|---|---|---|
| Dark iron | structure, housings, plinths | lit top and left edge, dark bottom edge, a rivet pair only on faces of 10 px or more |
| Brass | handles, frames of instruments, ferrules, combs | bright top edge, brown bottom edge, one short highlight |
| Copper | windings, bus bars, pipes | 1 px turns in two steps, one highlight column; bars get iron bolts |
| Ceramic | insulators | smooth, 2 to 3 steps, darker 1 px rings, never rivets |
| Glass | tubes, windows | unlit: near black with one highlight; lit: pale core, coloured rim |
| Recess | anything deeper than the casing | two steps darker than its rim |

One texel is one model pixel. No noise fields, no dithering, no pillow shading, no texture stretched over a half pixel.

## 4. Lamps and signals

![Status lamps](img/lamps.png)

The status lamp is a 6 x 2 px lens centred on the top edge of the housing, on every side a player can reach. Its height
follows the housing; its size, colours and patterns never change, because the pattern carries the meaning for
colour-blind players:

| State | Colour | Lit shape |
|---|---|---|
| off | none | dark glass |
| standby | blue | small dot in the middle |
| active | green | full bar |
| strained | amber | shorter bar |
| critical | red-orange | checker |
| lockout | dark red | two end caps |

- A machine shows its level by quantity (cells filled, coils glowing, needle), its state by the lamp. Not both by colour.
- Unlit indicators are dark glass with a hint of their hue, never grey.
- The lamp answers "is this machine doing its job?" On most machines that is the state of the field. Four have a job of
  their own and still use the shared lamp (rules in `core/ModuleDisplay`, drawing in `client/block/MachineLights`):

| Machine | Standby | Active | Strained | Critical | What else lights up |
|---|---|---|---|---|---|
| Field Dynamo | stopped or held off by redstone | makes Pulse | too slow, or damaged | overstressed | the gauge glass on both sides of the drum, while it makes Pulse |
| Field Energy Port | nothing flows | FE flows | its set rate is used up | - | one to three terminals, by share of the set rate |
| Overcharge Coil | waits for a full field | integrity above the maximum | the same, but damaged | - | the tube, filled to that amount |
| Lightning Collector | ready for a bolt | a bolt has just struck | no room for a whole bolt | - | an arc that climbs the horns for 3 seconds |

- A store smaller than one bolt (30,000 Pulse by default) keeps the Lightning Collector amber for ever. That is right: what
  does not fit hurts the field.
- Four machines ask another question and have one small lens of their own, coloured by the renderer:

| Machine | Dark | Cyan | Green | Amber | Red |
|---|---|---|---|---|---|
| Field Anchor | - | fed by its generator | - | line cut; pale yellow: runs on its own cells | empty, or its field is too large |
| Service Meter | no time paid | - | paid time is running | time is paid but not running | time is nearly over |
| Mooring Coupler | no partner | coupled | - | the ship still moves, or the giver keeps its reserve | not the same owner, or no field |
| Field Reactor console | off | standby | running (orange: running hot) | no fuel, or warming up | emergency stop, or locked |

- The Field Link is lit or dark, nothing between: its aerial and its lamp light up while its channel carries a signal,
  whether it sends or receives.

![Lamps in the game](img/ingame_lamps.jpg)

*Real client. The number and the white corners are Create's value box, shown while the player looks at it.*

- A lit part that code can switch off is baked without light (`light_emission` 0) or not drawn at all when it is off.
  Create's render library keeps the brighter of the baked and the given light, so a baked lamp never goes dark.
- Only lamps, gauges and energy itself glow. A casing never does. At night a machine that is off is black.

## 5. Silhouette by function

![Silhouettes](img/silhouettes.png)

Name the archetype before modelling. If two silhouettes could be swapped, one is wrong.

| Block | Archetype | What says so from ten blocks |
|---|---|---|
| Radiator Fins | louvred tower | thick shutters, heavy corner brackets |
| Flywheel Capacitor | drum in a rig | glass cylinder, brass flywheel |
| Emergency Rack | fuse rail | four cartridges standing free over hazard stripes |
| Mooring Coupler | shore plug | thick eight-sided plug on a flange, two red locking arms |
| Ward Plate | shield plate | heraldic shield on the wall, one glass charge in it |
| Regenerator Coil | kiln coil | ceramic drum in copper bands |
| Overcharge Coil | caged tube | brass rings round a dark tube that fills with light |
| Integrity Matrix | shutter cabinet | blue slats that light up one by one |
| Frequency Modulator | tuning desk | two dials on a sloping top, dot screen in front |
| Field Dynamo | wound drum | copper barrel between two andesite plates |
| Lightning Collector | insulator stack | ceramic discs and horn gaps |
| Impact Sensor | sprung striker plate | low table on posts |
| Shape Lens | telescope | eight-sided barrel lying down |
| Architect's Table | drawing desk | tilted board on a column |
| Field Analyzer | screen tube | dark screen in front, the tube tapering behind it |
| Field Energy Port | transformer | three ceramic bushings on a tank |
| Field Link | radio set | tall fork aerial behind a control panel |
| Signal Interface | relay | two red coils under an iron yoke, a brass armature sprung open |
| Pattern Projector | slide carousel | crown of slides round a lens |
| Threat Relay | radar | wide curved dish on a low base |
| Sector Distributor | valve manifold | handwheel over four flanged pipes |
| Service Meter | taxi meter | round cream dial, flag lever, copper contact pad on top |
| Creative Field Cell | giant battery | violet jar with a glowing infinity sign between gold caps |
| Field Anchor | tripod lantern | three splayed feet, a beacon on a mast |
| Field Reactor | pressure vessel | banded block with copper corner pipes, control rods standing on its head |

The Field Reactor is one machine of many blocks. The casings join into one vessel with riveted seams; each machine that is
bolted to it has a shape of its own, so the player can point at the part that is missing:

| Part | Archetype | What says so |
|---|---|---|
| Reactor Casing | hatch cover | plain riveted plate while loose, wall of the vessel once it is complete |
| Reactor Console | engine room board | two round dials one above the other, a red knife switch, two number boxes |
| Fuel Channel | lantern | four fuel pins behind iron corner posts |
| Rod Drive | capstan | eight-sided drum, four rods under a brass yoke |
| Fuel Injector | gun breech | an upright magazine over a brass ram that slides on two rails |
| Reactor Circulator | snail pump | copper scroll with a white wheel |
| Field Coupling | pipe flange | two dished halves with a cyan light in the gap |

![Field Reactor in the game](img/ingame_reactor.jpg)

*Real client. These were taken before the drum and the pipes on the head were given light; they are brighter now.*

The volumes come in clearly different sizes: one main mass (half of the picture or more), two or three assemblies,
details in the texture. At least one opening or overhang must survive at ten blocks.

![Rejected cages](img/rejected_cages.png)

*Rejected and replaced in 0.12: seven functions, one brass cage. Only the paint told them apart.*

## 6. Size of detail

- Nothing thinner than 1 px; parts that matter are 2 px or more.
- 15 to 45 boxes and up to 200 quads for a block, up to 120 quads for all its moving parts. An Emergency Rack with
  four cells is 195, the largest reactor part (Rod Drive with yoke, rods and vents) 181.
- Over the budget today: Overcharge Coil 252, Field Impact Sensor 245, Lightning Collector 225, Field Dynamo 202. The
  generators from Medium up (300 to 488) stand for 2 to 27 blocks. Do not take these as a new limit.
- Every part touches the part that carries it. A gap needs a reason the player can see.
- Opaque blocks keep their edges on the block border, or show open air on purpose.
- Prefer straight boxes. A module lets no light into its own block, and a turned face reads the light there when
  Smooth Lighting is off, or when the block glows: it is then drawn almost black. `client/ModuleLighting` gives glowing
  modules smooth lighting, so turned boxes are allowed where the shape needs them, but not on a part that must be read.
- The same holds between blocks: a part that sinks behind neighbours that block light is black on its sides. Give it to a
  block that is open to the sky and switch `ambientocclusion` off in its Blockbench project, as the Rod Drive does with
  its drum and the pipes on the vessel's head.

## 7. Movement

- Motion tells the player something: charge, heat, bearing, setting. A machine at rest stands still.
- Heavy parts have inertia (the flywheel takes 40 ticks to reach speed), pointers slew (9 degrees a tick for dials, 6
  for the radar), shutters open in steps with the heat band. Nothing jumps and nothing eases like a menu.
- Pivots sit on the axis of the real shaft or hinge. Moving parts never cut through the casing at any angle.
- Reduced Motion and the animation distance (40 blocks) freeze parts in their rest pose.

| Moment | What moves or lights |
|---|---|
| idle | nothing |
| start | lamp to standby, then parts gain speed |
| working | speed or level follows the real number |
| overload | heat colour on copper, lamp to strained |
| emergency | one single, large, fast event (a cell discharges) |
| failure | lamp to critical or lockout, parts coast down |

The Field Reactor shows the rule best. Each part follows one number the server sends:

| Part | Follows |
|---|---|
| control rods and yoke | output: 7 px up at full power, down at a stop |
| light in the windows | red with the heat of the core, in the colour of the fuel at work |
| upper and lower needle | core temperature, load |
| knife switch | up: running; down: stopped by hand |
| ram of the injector | one stroke for each charge that goes in |
| wheel of the circulator | the shaft that drives it |
| light of the coupling | energy that flows into the field, as a share of full output |
| vents on the drum | open, with steam, only while an emergency stop is hot |

## 8. Field and particles

- The field is nearly invisible until something touches it: a thin rim, a ring on the ground, and the impact carries
  the show (flash of 2 to 4 ticks, ring for about 10, fade in 10 to 15).
- Particles come from a place that exists on the model and stop when the event stops. No constant smoke or sparks.
- One cell size for each style. Triangles only if they are regular and meant.

## 9. Sound

A sound belongs to a part the player can see: coil hum, relay click, glass and brass for a cell. Level and pitch follow
the same number that drives the movement.

## 10. Screens

- Dark steel panel, brass headings (`#E4B763`), grey labels, near-white values: the constants in `UiTheme`.
- The same colours as the blocks: Pulse cyan, FE blue, heat from copper to pale yellow, good green, warning amber,
  critical red-orange. A warning always has words or a pattern as well as a colour.

## 11. Item icons

![Items](img/item_icons.png)

- 16 x 16, near-black outline (`#121417`), light from the top left, 3 to 4 steps for each material.
- A block item is the block. A flat icon is only for things that are not blocks.
- Full, unfinished and used versions of a thing share the outline and differ in the inside. The Personal Field Unit is a
  brass pocket lamp: its glass is cyan while it holds a charge and dark when it is empty.
- Things of one family that do the same job in better and better ways change shape, not only colour: the reactor's fuels
  are a brick, a rod and a caged bundle.
- Cards share the card; the picture on it must tell them apart at 1x.
- The outline of a card says the shield: arched for the Dome, round for the Bubble, pointed for the Hull Skin. Cyan
  cards set that shape, purple cards are perks that fit it. `tools/gen_card_icons.py` draws them; a new card needs a
  picture there and a line in `core/CardIcons.java`.

![Perk cards](img/perk_cards.png)

![Shape cards](img/shape_cards.png)

## 12. Do and do not

| Do | Do not |
|---|---|
| Start from one bold volume that shows the job | Start from a cube with a frame |
| Break the cube once or twice, decisively | Add many small boxes of one size |
| Paint each face for what it is | Fill faces with a noise and a bevel |
| Share fasteners, palette and lamps | Share the body |
| Leave air between parts | Put four posts, a lip and a plinth on it |
| Put light where energy is | Outline a casing with glow |
| Brass where a hand goes | Brass everywhere |

## 13. Before an asset is finished

1. Grey views from seven sides, silhouettes front and iso, then textured by day and by night.
2. `python tools/block_sheets.py views out.png --only <block>` and the ten-block picture: can a stranger name the job?
3. Blockbench validation 0 errors, no overlapping coplanar faces, `python tools/bulwark_check.py assets` 0 issues.
4. `python tools/block_sheets.py compare` against the last version: better in all views, not only the pretty one.
5. A look in the real client. Offline pictures do not show smooth lighting, shaders or mip levels.

## 14. All blocks

Each strip: front, corner, working at night, silhouette, and the size it has from ten blocks away. The number counts every
part drawn at rest, lamps and moving parts included.

![Energy](img/family_energy.png)

![Coils](img/family_coils.png)

![Control](img/family_control.png)

![Shape and setup](img/family_shape.png)

![Docks, walls and service](img/family_ships.png)

![Generators and Field Anchor](img/family_generators.png)

![Field Reactor](img/family_reactor.png)

![In the game](img/ingame_places.jpg)
