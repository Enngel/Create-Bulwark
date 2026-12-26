# Moving from an arsenal playtest to Bulwark 0.9.22

The defensive build keeps the `create_bulwark` mod ID and the existing shield blocks, items, attachments and payload formats. It removes the custom rotary mount and drives, modular cannon and missile parts, ammunition, projectiles, Medium Ammo Box and its item component. Create: Big Cannons and supported add-ons keep their own IDs and shield integration.

## Migrate a copy of the world

1. Stop the server or close the client. Back up the entire world, including dimensions, sublevels, player data and server config. Keep the matching arsenal JAR, mod list and configuration with the backup.
2. In a separate profile with the original arsenal build, load a disposable copy. Disassemble mounted guns and affected Create contraptions or Sable sublevels before removing the arsenal blocks. Recover unrelated contents from mounts and storage. Check player inventories, mounted inventories, ammo boxes, backpacks and automation buffers for removed items and components.
3. If you need the weapons or their saved state, keep the original copy for the future extraction project. To migrate the disposable copy, remove the arsenal assets with the original build, save, then switch the client and server JARs together. Keep the complete backup untouched.
4. On first load, inspect missing-registry and data-decoding diagnostics. Verify representative loaded and unloaded chunks, ship assemblies, inventory contents, and saved shield settings. If any expected data is missing, restore the full backup with the matching original JARs and configs.

On NeoForge 21.1.252, the local registry snapshot logs unresolved IDs and drops their mappings on the next save. Missing entity and block-entity IDs can be skipped. Chunk palette and item-stack decoding can also fail on unknown registry IDs or data components. An alias to air or to an unrelated item cannot preserve the original block states, inventories or component data, so this build supplies no such mapping. Registry warnings can remain on the initial load even if the retired items have been removed from the copy. [Pinned NeoForge registry implementation](https://github.com/neoforged/NeoForge/blob/61045a61fca76876999281676a9e794688390a9e/src/main/java/net/neoforged/neoforge/registries/RegistryManager.java)

Retain an original server TOML alongside the backup. The defensive config specification omits `weapons.rotaryCannon` and NeoForge can correct obsolete keys in the active copy. Defensive options keep their existing keys. Use matching JARs at both ends of a multiplayer connection.
