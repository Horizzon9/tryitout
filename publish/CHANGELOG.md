## TryItOut 0.1.0-beta (NeoForge 1.21.1)

First public beta. Requires Architectury API. Back up your worlds before using the Test World.

### What's in it

**Pocket Scene** (client-side, also works on servers without the mod)
- Hold `W` over any block or item in the inventory, JEI or EMI to open a small interactive room.
- Place, break, rotate (`T`) and use blocks. Doors, beds and double plants place correctly, connected textures join up.
- Block picker (`+` slot or `B`) with search; right-click a palette slot to remove it. Slot 1 (the item you opened it with) stays.
- Floor sizes 5x5 to 101x101, floor types, walls on any side, ceiling.
- Day / dusk / night, 0-15 light level overlay, virtual redstone power (`V`, `Ctrl` + wheel).
- Weapon mode: training dummy, reach ring, damage numbers, DPS, critical hits, arrow trajectory and landing distance.
- Free camera: orbit, pan, zoom. Middle-click a block to orbit around it. `R` resets.

**Test World** (mod on the server too; always true in singleplayer)
- Separate dimension with a second character: own inventory, ender chest, health, hunger, XP, effects and game mode. Nothing from it reaches your real character.
- Your real body stays in the real world; you are warned if it is hurt, and if it dies the test ends.
- Room settings, training dummies (name, health 1-10 000, killable), save/load, material list, friend invites, unlimited area (if the server allows), invisible border.
- Server protection: crashing blocks/entities are removed, a fuse sends everyone home if the test world lags.

### Integrations (all optional, none is a hard dependency)

**Create and Ponder**
- Items that have a Ponder scene keep Ponder on `W` (TryItOut does not take it over).
- Two buttons appear in the bottom-left corner of the Ponder screen:
  - **Test world** (`B`): opens the scene you are looking at, as it is right now, as a real test world. Only shown when the mod is on the server and you are not already in a test world.
  - **Pocket scene** (`G`): opens the same scene in the Pocket Scene.
- What is copied: every visible section of the scene at its current offset, with the Ponder base plate as the floor. Block entity data and entities are not copied. The default floor is the Ponder checkerboard (snow block + white concrete).
- Works through the Ponder library, so Create addons that use Ponder are covered. Only checked with Create itself.

**Create Aeronautics (Sable physics)**
- Ships keep their normal Sable physics inside the Test World; nothing in the physics is changed.
- A ship whose centre leaves every active test area (border + 24 blocks) is stopped and put back at the centre of its area. Ships are removed when you leave or the area is cleared.
- Blocks on a ship inside the area count as inside the build box, so you can build on ships.
- Saved test worlds do not contain ships (you get a message).
- Tested: ships flew in the Test World and were returned when they left the area. Building on ships was fixed afterwards and has not been re-checked in game.

**Immersive Engineering**
- JEI (and Just Enough Immersive Multiblocks) show an IE multiblock as its finished block, which alone is only one odd-looking part.
- Hold `W` over it and the room opens with the **whole unformed structure** laid out (floor size chosen to fit; slot 1 of the palette is one block of the structure).
- Forming the multiblock needs the server, so it is not possible in the Pocket Scene. To form it with the Engineer's Hammer use the Test World (not yet checked in game).
- Tested: the bridge turned on and the scenes opened (53 and 38 blocks in the log).

**Mekanism**
- There is no special bridge. Mekanism multiblocks are made of normal blocks, so you can build them in the Pocket Scene.
- Forming them and running their mechanics needs the server: use the Test World. Not yet checked in game; Mekanism was only confirmed to load alongside TryItOut.
- Note: the default banned list of the Test World (`config/tryitout-server.json`) includes Mekanism's quantum entangloporter and a few storage-mod blocks (Ender Storage, AE2, Refined Storage wireless). The block ids in that default list have not been verified.

**JEI and EMI**
- Hover support: hold `W` over any item in either.

**Sodium and Iris**
- Tested with Sodium 0.6.13 and Iris 1.8.12 including shaders (the room shows a small warning with shaders on).

### Known issues
- Server-side logic does not run in the Pocket Scene: smelting, comparators and similar tick-based redstone, forming multiblocks, Create kinetics. Use the Test World.
- In an unlimited Test World area only the bordered part is saved.
- Land-claim mods (like FTB Chunks) are not blocked inside the test world.
- A 101x101 Pocket Scene can stutter briefly on every edit.
- Fabric version is planned; this release is NeoForge only.
