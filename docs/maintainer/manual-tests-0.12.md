# Acceptance checks for 0.12

Use a fresh disposable world with matching client and server JARs. Install one copy of Bulwark on each side alongside Create and Sable. Leave the mod Shield Generators out of it. Keep any older world together with its original mods and configuration. This build cannot convert that mod's blocks.

## First 15 minutes

Use a creative inventory to prepare the machines. Test card handling and ownership in survival with ordinary permissions.

1. **Power and restart, 3 minutes.** Place a Small Shield Generator and apply redstone with its fuel slot empty. It should stay dark. Feed coal through a hopper and watch the field charge. Right-click with an empty hand to see integrity, FE, intake and fuel. Turn the redstone off and back on. Check that the shell follows the machine. A collapse should instead leave a period with no shell before the powered restart.
2. **Controls, 4 minutes.** Connect a Field Architect's Table, Shape Lens and Pattern Projector by Field Bus. Fit a Bubble card, change radius and strength at the Table and apply. Add a Style Card and change the colour. Sneak-right-click the projector with an empty hand to recover the card. Inspect it again. The slot should read empty even when the field retains its look. Place a block against the projector and check that placement works.
3. **Defence, 4 minutes.** Fire a slow arrow and a fast arrow into a closed side from outside. Both should stop. Compare an open side and a closed side. Put glass witnesses on opposite sides and detonate TNT just outside a ground Dome at the generator's base height. Check the inside glass. With enough integrity and all sides closed, repeat from inside a Bubble and check the outside glass. Test Rebound on Bubble with a charged Field Dynamo and watch Pulse use.
4. **Multiblocks and reload, 4 minutes.** Open a larger machine through an outer part and check that the correct class appears. Feed it through an outer part, reload the world and compare fuel, radius, field appearance and ownership. In survival pick up a loaded lens with a wrench while sneaking. Recover the lens and each fitted card once. Break an outer machine cell and check for leftover parts.

## New in 0.12, 30 minutes

Automatic tests cover the rules of all of this. These steps need a person who looks and listens.

1. **Sound, 5 minutes.** Nobody has judged the new sounds by ear yet. Stand next to a running Dome, a Bubble and a Hull Skin: can you tell them apart, and do they stay pleasant for minutes? Hit each with TNT. Let one fall. Listen to an Emergency Rack, a Mooring Coupler and a perk or two. Note every sound that is too loud, too long or annoying.
2. **Reserves, 4 minutes.** Put two Emergency Cells in an Emergency Rack and hit the field until it would fall. A cell should save it once, and the rack should charge the spent cell again. Repeat with a charged Ward Plate and no cells: everything opens except the place around the plate.
3. **Docking, 3 minutes.** Put a Mooring Coupler on a base and one on a ship. Dock, wait for the hose, check the FE in the goggles, then fly off.
4. **Expedition, 3 minutes.** Link a Field Anchor to a running generator, place it about 50 blocks away and read its goggles. Switch the generator off and watch the anchor live on its store. Put in an Emergency Cell. Then take a Personal Field Unit in your off hand, fill it with a cell, and let a few zombies hit you on each protocol: is it worth the shield's place, and never better than armour?
5. **Protocols and perks, 4 minutes.** Switch between Fortify, Recovery and Conservation at the Table and watch upkeep and healing. Fit one Perk Card for each shape and see whether you notice what it does without reading about it.
6. **Selling protection, 2 minutes.** Put a Service Meter next to a generator and a button on it. Press it, wait, and see the field switch off when the time is over. With Create: Numismatics, use a depositor instead of the button.
7. **Field Reactor, 5 minutes.** Put on goggles and place a Field Reactor Console: it outlines the blocks that are missing. Build the smallest vessel, add a Reactor Fuel Injector with Ember Briquettes and a Reactor Field Coupling on the field's bus, and wait about a minute for the first energy. Read the dials, pull the handle, start it again. Then judge: is it clear what to do next, and does it feel worth the metal? Its balance is calculated, not played.
8. **Control room, 2 minutes.** Try a Display Link with the status report, and with CC: Tweaked the program `bulwark status_monitor`.

## Two players

- Dock at a base whose owner does not trust you: no FE should flow. Then get the owner's trust and dock again.
- Try to put a module, a Display Link or a computer on somebody else's field. The first two should be refused. The computer may read, and has to ask before it changes anything.

- Use two non-operator survival accounts with build rights. Try the Table, frequency dials, sensor mode, card slots and wrench pickup before the owner grants access. The guest should be refused on connected modules.
- From the Table's Overview open **Field access** and invite the online guest. Verify they can edit the field and cannot delegate access. With both editors open, change the look on one and the size on the other. Apply in both orders, then change only passage rules. Each untouched section must keep the other player's change.
- Revoke access while the other player still has the editor open. Their next edit should have no effect. Repeat after reconnecting. Test build protection separately with the actual claims integration.
- Disconnect or relink the Table and walk out of range. The old controls should close. Check a late join, respawn and dimension change at matching coordinates for stale controls, status or fields.

## Client and compatibility

- Keep a second observer near a powered Gigantic Dome. Travel far enough to unload its generator on the first client, then return. Watch for a restarted animation, duplicated boundary or abrupt disappearance. Compare map visibility for each observer when Xaero is present. Turn the generator off and check both maps.
- Assemble a Sable ship with a closed cabin, a window, an open doorway, an exposed deck and thin fittings. Check Hull Skin inside and outside while moving, turning and taking hits. A drawn cover over an empty doorway should not create a physical wall. Check fitted Dome or Bubble clearance separately from the glued skin.
- Compare normal and shader views, camera feeds, reduced motion and reduced flashing. Check English and Spanish screens, Ponder and the manual. Try the pack's cannons, rockets, beams and ship interactions in the disposable world. Record the exact builds, steps and observed result for each failure.

## Rollback

Stop the fixture and restore its original binaries, configuration and untouched world copy together. Never open a world that depends on removed blocks with an incomplete mod set.
