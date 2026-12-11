## TryItOut (next version, NeoForge 1.21.1)

### New
- Test world border for pipes, cables and machines: while the test world runs, nothing in it can reach storage, tanks or energy in the real world through item, fluid or energy connections, and the real world cannot reach into the test world. Connections inside the test world work as before.

### Fixes
- Remotes, wireless terminals and linking tools taken into the test world lose their link to a block in the real world or another dimension; links made inside the test world are kept. Lodestone compasses keep their target.
- More blocks that share storage, items or energy with the whole server are now banned in the test world by default: Mekanism QIO, the AE2 spatial IO port, Flux Networks, Tesseract, the Functional Storage ender drawer, the XNet antenna dish, Powah ender cells, ender gates and player transmitters, and the coloured Refined Storage network transmitters and receivers (plus the Mekanism portable QIO dashboard and the RS creative wireless grid). Existing config files get these added once; anything you remove afterwards stays removed.
