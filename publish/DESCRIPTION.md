<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/8418b296259177fc7e1375226e84aed7bd3fd5a2.png" alt="TryItOut" width="100%">

![NeoForge 1.21.1](https://img.shields.io/badge/NEOFORGE-1.21.1-e8742a?style=for-the-badge) ![Status: Beta](https://img.shields.io/badge/STATUS-BETA-d4a017?style=for-the-badge) ![License: MPL-2.0](https://img.shields.io/badge/LICENSE-MPL--2.0-4fa3ff?style=for-the-badge)

**TryItOut lets you try any block or item without leaving your world.** Hover it in your inventory, JEI or EMI, **hold `W`**, and a small interactive room opens on top of your game. Place it, light it, power it, swing a sword at a dummy. No Creative world, no loading screen, no mess.

Want the real thing? Step into a **Test World**: a separate dimension with its own character and real game mechanics, while your real character and world stay untouched.

*Requires [Architectury API](https://modrinth.com/mod/architectury-api) · Minecraft 1.21.1 (NeoForge 21.1+). **Install it on both the server and every client** (same version). Fabric is planned.*

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/d1302b0f990e02157604c97aed1a3ff48de4bae3.png" alt="Pocket Scene" width="100%">

- **Hold W, that's it.** A bar fills while you hold the key, then the room opens. Works from the inventory, JEI and EMI.
- **Build freely.** Place, break, rotate (`T`) and use blocks. Doors, beds and double plants place correctly, connected textures join up, blocks face the side you click.
- **Pick any block.** The `+` slot at the end of the palette lists every placeable block with search. Right-click a slot to remove it.
- **Big or small.** Floors from 5×5 up to **101×101**, optional walls on any side and a ceiling for paintings, vines and hanging blocks. Only the part you change is rebuilt, so even the largest rooms stay smooth.
- **Light and day/night.** Switch between day, dusk and night and see the 0-15 light level of every block (red = mobs can spawn).
- **Redstone power.** The power tool gives any block virtual power. Lamps, torches, repeaters, particles and animations run at 20 TPS.
- **Weapon mode.** Swords, bows, crossbows, tridents and throwables get a training dummy, reach ring, damage numbers, DPS, critical hits and arrow trajectory. Modded damage and reach attributes count, **Better Combat** weapons use their own reach and combo damage, and modded bows and spears are recognised too.
- **Free camera.** Orbit, pan, zoom, and middle-click a block to turn around it.
- **Safe by design.** The room registers no blocks, items or entities and sends nothing to the server while it is open. A broken modded block shows a warning badge instead of crashing your game.

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/0f72ff072d263cdb6db1208b72a26b20329dd6da.png" alt="Test World" width="100%">

Press **Test world** in the scene and your build is copied into a real dimension.

- **A second character.** Separate inventory, ender chest, health, hunger, XP, effects, game mode, Curios slots and cosmetic armor. Nothing from the test world ever reaches your real character: items that keep their contents on the server (backpacks) become new, empty ones inside, and worn curios are switched off and on properly when you go in and out.
- **Your real body waits.** It stays behind in the real world; you are warned if it takes damage, and if it dies the test ends.
- **Room settings.** Size 5-101 or **unlimited** (if the server allows), walls with a compass, ceiling, floor/wall/ceiling blocks, lock the room, game mode, time, weather, mob spawning, fire, random ticks, keep inventory, commands. One click resets the whole area.
- **Training dummies.** Add, name, set their health (1-10 000) or make them killable. Damage numbers float above them; your damage, DPS and hit count show on your action bar only.
- **Save, share, count.** Save and load test worlds (everything you built, even outside the border, plus the world settings), auto save on leaving, a **material list** of what the build costs, and invite friends or join theirs with `/tryitout join`.
- **Contained.** Invisible border with no barrier blocks, liquids can't leak, explosions can't break the room, and portals and teleporters (nether/end portals, end gateways, modded portals, Allthemodium teleport pad) don't work. In unlimited areas a marker points back to the centre.
- **No free progress.** Quests (FTB Quests), advancements and statistics don't count in the test world.
- **Server protection.** A crashing block or entity is removed instead of crashing the server, a fuse sends everyone home if the test world lags, and banned blocks/items and other options live in `config/tryitout-server.json`.

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/fe98500aabf4abd1c07cbc03079774de0847dad6.png" alt="Controls" width="100%">

| Key | Where | What |
|---|---|---|
| Hold `W` | Inventory / JEI / EMI | Open the Pocket Scene |
| `T` | Pocket Scene | Rotate the block under the cursor |
| `1`-`9` | Pocket Scene | Palette slot (your hotbar keys) |
| `R` | Pocket Scene | Reset camera |
| `?` button | Pocket Scene | Show all controls |
| `Y` | Test World | Leave |

Light, day/night, power, room and size are buttons on the scene's toolbar. All keys can be changed in Controls. Test settings, test worlds and quick save have no default key.

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/66c1e0e6dac735d81eddc91a60ed4c4db6a1bb18.png" alt="Compatibility" width="100%">

| | Required | Notes |
|---|---|---|
| Minecraft | yes | 1.21.1 |
| NeoForge | yes | 21.1+ |
| Architectury API | yes | 13+ |
| TryItOut on the server | yes | Same version on server and clients |
| JEI / EMI | no | Hover support |
| Better Combat | no | Weapon reach and combo damage |
| Curios | no | Separate slots for the test character |
| Cosmetic Armor Reworked | no | Separate cosmetic slots |
| Sophisticated Backpacks | no | Real backpacks can't be filled from the test world |
| FTB Quests | no | No quest progress or rewards in the test world |
| Create Aeronautics | no | Ships in the Test World |
| Immersive Engineering | no | Multiblock layouts |
| Mekanism | no | Multiblocks in the Pocket Scene |

Works with shaders (the room shows a small warning) and with Sodium.

<img src="https://cdn.modrinth.com/data/J1gNPZfd/images/83b8f5fa6d987ea61fcf19c9653a9e0aba28a394.png" alt="FAQ" width="100%">

**Is it safe for my inventory?** The Test World uses a separate profile, and your real one is saved to disk before you enter and restored when you leave, even after a crash. This is a **beta**: back up your world before you try it.

**Can I join a server without installing it?** No. TryItOut has to be on both sides: a player without it can't join a server that has it, and a client with it leaves servers that don't.

**Why doesn't my machine work in the Pocket Scene?** Anything that needs the server's logic (smelting, comparators, forming multiblocks) doesn't run there. Use the Test World for that.

**Is there a Fabric or Forge version?** Not yet. TryItOut is NeoForge 1.21.1 for now, a Fabric version is planned.

**Known limits.** Land-claim mods (like FTB Chunks) aren't blocked inside the test world. Backpacks inside saves made with versions before 0.2.1 are emptied once when loaded.

**Found a bug?** Please report it with your `latest.log`. Mod ID: `tryitout`.

*Licensed under the Mozilla Public License 2.0.*
