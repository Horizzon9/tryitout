## TryItOut 0.2.1-beta (NeoForge 1.21.1)

Update both the server and every player: TryItOut is required on both sides.

### New
- Damage numbers rise above the training dummy on every hit.
- Portals and teleporters (nether/end portals, end gateways, modded portals, Allthemodium teleport pad) no longer work in the test world.

### Fixes
- Fixed a server crash when clearing the test area (loading a save, leaving, resetting) that also kicked you out of the world.
- Backpacks (Sophisticated Backpacks and other items that keep their contents on the server by an id) taken into the test world become new, empty ones: what you put in them no longer appears in your real backpack. Backpacks in saves from older versions are emptied once.
- Curios: items worn in the test world no longer keep their bonuses/effects (or show as ghost items) after you leave, and your real curios' effects are switched off while you test.
- Cosmetic Armor Reworked: the test character starts with empty cosmetic slots; your real ones come back when you leave.
- Training dummy hit reports go only to the player who made the hit.
