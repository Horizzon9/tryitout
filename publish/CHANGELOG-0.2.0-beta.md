## TryItOut 0.2.0-beta (NeoForge 1.21.1)

**⚠ Now required on both the server and the client.** Players without TryItOut can't join a server that has it, and the client leaves servers that don't. Saved test worlds from 0.1.0 may not load.

### New
- New pixel-style UI with icons and fewer keys; a `?` button shows the controls.
- Better Combat support: weapon reach and combo damage multipliers in weapon mode.
- Modded bows, crossbows and spears are detected even if they don't extend the vanilla ones (marked "estimated").
- Weapons' own bonus damage against the target is included.
- Test world: Reset button, auto save on exit, `/tryitout join <player>`, online-player list in invites.
- Saves now include everything built outside the border and the world settings (time, weather, rules).
- Server options: `restrictCommands` (off = all commands work normally), `invulnerable` (on by default).

### Fixes
- Redstone in the Pocket Scene now updates neighbours (dust, lamps, etc.).
- Blocks are placed facing the clicked face, not the camera.
- Reset/exit now clears everything changed in the area, including outside the border.
- Guests get the owner's later setting changes (size, unlimited area).
- Training dummies can't be killed by "instant kill" weapons; solid, correct hitbox.
- Curios slots start empty in the test character.
- Fixed a LAN case where inventories could be swapped between players after an unsafe exit.
- Modded beds no longer draw a ghost vanilla bed.
- FTB Quests progress and rewards don't count inside the test world.

### Performance
- Big Pocket Scenes (51x51, 101x101) rebuild only the changed parts; rotating the camera with glass/water no longer rebuilds the scene.
- Lighter server-side checks for collision, explosions, fluids and dummies; no more stutter from session saves.
