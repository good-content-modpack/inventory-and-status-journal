# Better Journal Inventory

Forge 1.20.1 client layouts and server-authoritative inventory actions for the Better Content Journal. Its inventory presentation integrates Configurable UI, Curios, Sophisticated Backpacks, RPG Stats, Diet, Systemic Salience, Death's Door, and Fighting Styles.

Build with `./gradlew verifyFull stageRuntimeJar`. The reobfuscated runtime JAR is `build/libs/better-journal-inventory-0.1.0.jar`. The separately built `better-journal-test-support.jar` contains destructive fixture probes and a client driver; it is never deployed or distributed with the production mod.

The journal opens immediately. The equipped Curios backpack supplies the journal's storage grid and the side panel on container screens. Without an equipped backpack, only the hotbar is portable. Pickups fill or merge in the hotbar before entering the backpack. Real menu slots use vanilla click, synchronization and recipe-book paths; there is no custom bag-click prediction protocol. Directly opened backpacks retain their native storage menus.

Container quick transfer is enabled when the menu exposes a complete nine-slot hotbar and either all or none of the 27 player storage slots. Unrecognized layouts show a transfer warning on the bag panel. The journal has a fixed, non-scrolling bag block capped at 72 cells. Compact tabs adapt the packing without changing the player's GUI scale. Invalid or absent backing cells refuse placement; shift-crafting requires room for the complete output and fills the bag, then the hotbar. EMI's shaped recipes use the same padded 3×3 target convention as its native inventory handler.

The interaction and visual acceptance matrix is in [docs/inventory-acceptance.md](docs/inventory-acceptance.md).
