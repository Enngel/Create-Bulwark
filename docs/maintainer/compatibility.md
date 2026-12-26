# Compatibility

What Bulwark needs, what it works with, and how that was checked. "Client" is a real game client, "server" a dedicated server with automatic tests.

## Needed

| | Built and tested with | Accepted |
| --- | --- | --- |
| Minecraft | 1.21.1 | 1.21.1 |
| NeoForge | 21.1.252 | 21.1.228 to 21.1.x |
| Create | 6.0.10 | 6.0.10 to 6.0.x |
| Sable | 2.0.6 | 2.0.6 to 2.x |
| Java | 21 | 21 |

Server and clients need the same Bulwark JAR.

## Optional mods

Bulwark runs without any of them.

| Mod | Version | What it adds | Checked |
| --- | --- | --- | --- |
| Create: Numismatics | 1.1.0 | Depositors on a Service Meter sell shield time | Client: coins paid, a full meter takes none |
| CC: Tweaked | 1.119.0 | Computers read and control fields | Client: five example programs, permissions |
| Create Radar | 5.1.1 | Threat Relay warns and reacts | Client: loads with the relay in place. Its warnings were not played for 0.12 |
| Create: Big Cannons | 5.11.7 | Shells hit the shield by their own damage; unmanned cannons fire out | Server: an autocannon on the ground and on a ship |
| Jade | 15.10.6 | Field state on the block you look at | Client |
| JEI | 19.76.1.484 | Recipes | Client |
| Vista | 6.0.4 | Shields show in its camera pictures and mirrors | Client: loads. Its cameras were not played for 0.12 |
| Xaero's Minimap, World Map | 26.6.0, 1.47.0 | Your fields and your allies' on the map | Client: loads. The map layers were not played for 0.12 |

All of them together, with Ritchie's Projectile Library 2.1.2, Moonlight 3.8.3 and mezz_config 0.7.1: the client starts, the machines and screens work, and Bulwark reports no problem.

## Other mods played beside it

| Mod | Version | What Bulwark does with it |
| --- | --- | --- |
| Create Aeronautics | 1.3.3 | Nothing of its own: its ships are Sable ships |
| Create Gunsmithing with ntgl | 1.4.9, 3.2.0 | Bullets are stopped at the shield |
| Create Riftborne | 1.0.0-beta.6 | A rift jump drops the ship's field for a moment and heats its coils |
| Create Optical | 0.4.2 | Light beams end at the shield |
| Mowzie's Mobs with GeckoLib | 1.8.2, 4.9.3 | Solar beams and sunstrikes end at the shield |
| Veil | 4.5.2 | Nothing of its own |

These and all the optional mods together, 22 JARs: the client starts, the field stands, the boss appears beside it, and Bulwark reports no problem. Nine of its eleven optional hooks are active. The other two belong to a missile rack and to a laser from mods that were not installed. The weapons, beams and rift jumps of these mods were not played for 0.12.

`/bulwark selftest` lists the optional hooks that are active on your installation.
