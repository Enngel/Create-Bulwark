# Automation and integration

How a field talks to redstone, computers, displays and tooltips. Player-facing text is in the Field Manual; the computer
interface is in `examples/computercraft/help.txt`, which ships as the ComputerCraft help page.

## One hook out of the field

`core/io/FieldSignals` is the only place where the field tells what happens to it: `HIT` (one per damage type and tick,
with the number of hits), `BREAK`, `COLLAPSE`, `RESCUED`, `PROTOCOL`. `CoreAssembly` posts; the Impact Sensor and the
computer events listen. New reporters add a listener. New happenings add a `Kind`; both listeners switch over it.

Values that only need reading are not signals: `core/io/FieldPorts` works each output channel out at most once per tick,
however many links ask.

## Channels

`IoChannel` is what a Field Link or a Signal Interface carries. Its ordinal is saved in every world, so channels are only
ever appended (`IoChannelTest` holds the list). `LinkMode` pairs each channel with an icon in the same order.

- Input: a block publishes on `FieldLinks` through `InputPort`, only when something changed. The field reads the board:
  standby, strengthen and protocol at once, everything `reshapes()` names while it scans its modules. `FieldPorts.rescan`
  brings a scan forward, at most every ten ticks per field.
- Output: `FieldPorts.get`.

A block that is broken, unloaded or cut off withdraws its command.

## Is this module connected?

Every module keeps one `ModuleLink`. The scan of its field claims it each second and a claim counts for 60 ticks (after
loading, 100 ticks without one are allowed). `ModuleLinks` looks through the loaded modules every 10 ticks; the ones whose
claim ran out are marked `Cut`, saved, and sent to the clients once. The next claim removes the mark and sends once more.
It does not matter why the claims stopped: a cut bus, a broken or unloaded generator, no slot left.

| Ask | For |
| --- | --- |
| `bulwark$core` | permissions and claims: the last generator, connected or not |
| `bulwark$field` | anything that shows a field, also on the client: null once cut |
| `bulwark$connected` | the server, before it reads or commands a field through a module |
| `ModuleLink.live` | the server, before it moves energy or cells: no allowance after loading |

## Who may command

| Way in | Check |
| --- | --- |
| Click on a link, interface, sensor or rack | `FieldGuard`, in `RightClickBlock` at the highest priority: Create handles value boxes, frequency slots and clipboards in its own events before the block is asked. Clipboards paste with a left click, so `LeftClickBlock` too |
| Create's setting packet | the value box itself (`SmartModuleBlockEntity.mayBeUsedBy`): `ValueSettingsPacket` does not ask who sent it |
| Placing a module, bus or generator beside somebody's field, or a Display Link on it | `FieldGuard`, config `accessGuardPlacement` |
| A link or interface that stands | `LinkAccess`: the field obeys only while the player who set the block up may change it. Asked again every second. Blocks from worlds before 0.12 keep working in their field: they are marked only in memory and become the owner's. A schematic carries no author and needs one use; placing an item overwrites whatever its block data says |
| A computer | `ComputerAccess`: approved by number, config `accessComputerApproval`. A broken computer keeps its number, so `ComputerPlacers` (saved with the world) notes who places a numbered one and the approval waits until that player may change the field, or the owner approves again. Every method that changes something calls `needsControl` (`PeripheralAccessTest` reads the source for it). The list is on the generator (`PassageStore.COMPUTERS`); the Table's access screen shows it as entries `@number` behind the trusted players |
| Our own packets | `FieldAccessService` in each handler; requests that only read go through `RequestLimit` |

Who attacked a field and its passage rules count as private: a computer without permission gets neither, and the Field
Analyzer leaves the attacker out for strangers. Everything goggles show is public.

## Signal Interface before 0.12

It was one of the plain modules (`create_bulwark:module`). The factory of that block entity type returns the new
`SignalInterfaceBlockEntity` for a Signal Interface block (`IoRegistry.orSignalInterface`), which reads the old data and
saves under its own name. Keep the block in the valid blocks of `module` for as long as such worlds matter.

## ComputerCraft

Optional: only `compat/cc` touches its classes and `IoRegistry` calls it only when the mod is there. Methods run on the
main thread and cost a computer at least a tick each, hence `getStatus()`. Commands that last while a computer is attached
live in `IoCommands`; `detach` clears them, also when the computer or the block unloads. The example programs are copied
into the jar by `processResources`; `bulwark.lua` starts them, because the shell does not search folders.

The Field Reactor's console has a peripheral of its own, `bulwark_reactor` (`ReactorPeripheral`). Reading is free; `setLimit`,
`scram`, `start` and `reset` ask `ReactorConsoleBlockEntity.refusing`: every loaded field the reactor feeds must allow the computer.

To try programs in a real client: `tools/client_lab` with `--with cc-tweaked` and `--data <folder>`, where the folder holds
`computercraft/lua/rom/autorun/*.lua`. `ask` logs a command's answer and `stranger` plays a player without rights.

### Known limitation: the first computer after a start

Seen with CC: Tweaked 1.119.0. The first computer of a session starts slowly: classes and the ROM are loaded then, 4 to 8
seconds on a busy machine, less than a second for every later one. Two faults of CC: Tweaked show only then. Neither
needs a Bulwark block, and Bulwark does not work around them.

1. **On, but blank for ever.** `ComputerExecutor.queueStart` refuses a second start only while the computer is on or a
   command waits. During `turnOn()` neither is true. `Computer.tick` lets a second request through 50 ticks after the first,
   so a start that takes longer gets a second `TURN_ON`. `workImpl` clears `wasPaused` before it notices that the computer is
   on, and `wasPaused` was the only thing that would have started the BIOS. Every right click on the block is such a request.
   Steps: start the game, place a computer that is on (`/setblock ~ ~ ~ computercraft:computer_advanced{ComputerId:99,On:1b}`),
   right click it about 3 seconds later, while its power button is still grey. The button turns red, the screen stays black.
2. **`Too long without yielding`.** The BIOS, the shell and the autorun programs share one limit of 7 seconds
   (`TimeoutState.TIMEOUT`). The computer stays on and waits for a key.

A restart (Ctrl+R, or the power button twice) helps in both cases. Checked with CC: Tweaked's own classes outside the
game: an API whose start takes 4 seconds, with one start (runs), with a second one after 20 or 60 ticks (blank for ever,
runs after a restart), and a fast start with a second request (runs). In a scene of the client lab, give the first
computer 15 seconds before anything clicks it.
