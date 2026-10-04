# Better Journal Inventory

Forge 1.20.1 client layouts and server-authoritative inventory actions for the Better Content Journal. Its inventory presentation integrates Configurable UI, Curios, Sophisticated Backpacks, RPG Stats, Diet, Systemic Salience, Death's Door, and Fighting Styles.

Build with `./gradlew verifyFull stageRuntimeJar`. The reobfuscated runtime JAR is `build/libs/better-journal-inventory-0.1.0.jar`.

The journal opens immediately. The equipped Curios backpack supplies the journal's storage grid and the side panel on container screens. Without an equipped backpack, only the hotbar is portable. Pickups fill or merge in the hotbar before entering the backpack. Server snapshots reconcile predicted bag clicks and drags; native menu slots remain server-authoritative. Directly opened backpacks retain their native storage menu inside the journal layout.

Container quick transfer is enabled when the menu exposes a complete nine-slot hotbar and either all or none of the 27 player storage slots. Unrecognized layouts show a transfer warning on the bag panel. The journal layout targets 1920×1080 physical resolution or higher; smaller displays use compact tabs and scrolling storage rows.

The interaction and visual acceptance matrix is in [docs/inventory-acceptance.md](docs/inventory-acceptance.md).
