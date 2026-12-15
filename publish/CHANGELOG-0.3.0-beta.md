## TryItOut 0.3.0-beta (NeoForge 1.21.1)

Update both the server and every player: TryItOut is required on both sides.

### New
- Test world border for pipes, cables and machines: while the test world runs, nothing in it can reach storage, tanks or energy in the real world through item, fluid or energy connections, and the real world cannot reach into the test world. Connections inside the test world work as before.

### Changes
- More blocks that share storage, items or energy with the whole server are now banned in the test world by default: Mekanism QIO, the AE2 spatial IO port, Flux Networks, Tesseract, the Functional Storage ender drawer, the XNet antenna dish, Powah ender cells, ender gates and player transmitters, and the coloured Refined Storage network transmitters and receivers (plus the Mekanism portable QIO dashboard and the RS creative wireless grid). Existing server config files get these added once; anything you remove afterwards stays removed.
- Entangled blocks, Just Dire Things block swappers and Advanced Peripherals inventory managers can no longer link across the test world border: binding is refused, a swapper ignores a partner on the other side, and an inventory manager cannot reach its player there.
- The border check is lighter on servers with many pipes and cables.

### Fixes
- Remotes, wireless terminals and linking tools taken into the test world lose their link to a block in the real world or another dimension; links made inside the test world are kept. Lodestone compasses keep their target.
- Training dummies can no longer be removed by other mods or by peaceful difficulty, are solid again (you can bump into them and stand on them), and their hitbox matches the model on every client.
- The crash guard now sends everyone back after the current server tick instead of in the middle of it.
