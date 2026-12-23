## TryItOut 0.3.1-beta (NeoForge 1.21.1)

Update both the server and every player: TryItOut is required on both sides.

### Changes
- No blocks or items are banned in the test world by default any more. Ender chests, quantum links, QIO, Flux Networks and similar blocks can be placed and used there, but they only reach each other inside the test world. The old default bans are removed from existing server config files once; bans you added yourself stay.
- The test world now keeps its own copy of the data that mods store for the whole server (shared storage, frequencies, networks, bank accounts). What you do there does not change the real one.
- Extra protection for mods that share storage in their own way, including Mekanism, Applied Energistics 2, Ender Storage, Flux Networks, Create, Create: Numismatics, Powah, Refurbished Furniture, Ender Drives and You're in Grave Danger.
- Code running for the test world can no longer change blocks, entities, inventories or experience in the real world.
- Character and world files are written in the background, and the pocket scene does less repeated work for its light numbers and range display.

### Fixes
- Health above 20 and golden hearts are no longer lost when you enter or leave the test world.
- Curios bonuses work again after you lose the connection inside the test world and rejoin.
- Quitting the game inside the test world could leave it stuck on "Saving world".
- Players who stayed on the death screen could not leave the test world properly.
- A server crash caused by something in the test world could leave containers in the real world saved as empty.
- Clearing the test area no longer stops halfway when a modded block fails while being removed.
- Esc or E in a block's menu inside the pocket scene goes back to the scene instead of closing everything.
- Opening JEI or the test world list from the pocket scene no longer loses the scene.
- Test world settings, the weapon panel and the controls panel fit in small windows.

### Known limits
- Mods that keep shared storage in their own way and are not covered yet only get the general protection. Please report anything that crosses over, with the mod's name.
- Operator commands such as /give are not restricted.
- This is a beta: back up your world before updating.
