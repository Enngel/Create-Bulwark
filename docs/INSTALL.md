# Install, update and roll back

[Español](INSTALAR.md)

## What you need

| | Accepted | Tested with |
| --- | --- | --- |
| Minecraft | 1.21.1 | 1.21.1 |
| Java | 21 | 21.0.10 |
| NeoForge | 21.1.228 or newer, 21.1 line | 21.1.252 |
| Create | 6.0.10 or newer, 6.0 line | 6.0.10 |
| Sable | 2.0.6 or newer, below 3 | 2.0.6 |

Sable brings its Companion library inside its own JAR. The game stops with a message if one of these is missing or too old. All other supported mods are optional; the [README](../README.md#requirements) lists them.

## In a single-player profile

1. Make a new profile with Minecraft 1.21.1 and NeoForge 21.1.252.
2. Put the JARs of Create, Sable and Bulwark in its `mods` folder.
3. Start the game and create a new world.

## On a server

The Bulwark JAR must be the same file on the server and on every client. Compare it with the SHA-256 that comes with the release.

1. Stop the server. Copy its whole folder: worlds, `config`, `mods` and player data. The copy is your way back, so keep it untouched.
2. Test the new set on a second copy first, on another port, with one or two players.
3. Put the JARs in the server's `mods` folder and in every player's `mods` folder. Remove older Bulwark JARs; two versions together do not start.
4. Start the server once and stop it again. It writes `config/create_bulwark-server.toml`. Look at the settings below before you open the server.
5. Start it, join with an account that is not an operator, and build a Small Shield Generator. Then restart the server and check that the shield comes back.

Settings worth a decision on a shared server ([all settings](CONFIG.md)):

- `maxFieldsPerOwner`: how many shields one player may own.
- `accessOperatorBypass` and `accessCreativeBypass`: whether operators and creative players may change every shield.
- `mapAccess`: who sees large shields on Xaero's maps.
- `upkeepScale`: makes every shield cheaper or more expensive to run.

## Update

Do the steps for a server again with the new JAR, copy first. A new version adds missing settings to your config and keeps the values you changed.

- **From 0.11 to 0.12:** worlds, shields, cards and settings are kept. Computers that control a shield have to be allowed once by its owner, in the Field Architect's Table. `accessComputerApproval = false` switches that off.
- **From 0.10 or older:** these versions put modules on generators of the mod Shield Generators. There is no conversion of those blocks. Finish that world with its old mods, or start with a new one.
- **From a version with rotary cannons and missiles:** read [Moving from an arsenal playtest](ARSENAL_MIGRATION.md).

## Roll back

Go back with the complete copy: worlds, `config` and `mods` from the same moment.

Do not open a newer world with an older Bulwark. The older version does not know the new blocks and items, and Minecraft deletes what it does not know when it saves the area.

To remove Bulwark for good, pick up its blocks and items first, or accept that they disappear.

## When something goes wrong

1. Look for `create_bulwark` in `logs/latest.log`.
2. Look at the shield with Engineer's Goggles, or place a Field Analyzer on its Field Bus. Both name the most urgent problem.
3. Operators can use `/bulwark inspect` for the state of the nearest shield and `/bulwark selftest` for the optional mods.
4. For a report, note the versions, the steps, what you expected and what happened, and add the log. Remove addresses and player names you do not want to share.
