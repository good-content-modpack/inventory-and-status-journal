# Better Journal Inventory

Forge 1.20.1 client layouts and server-authoritative inventory actions for the Better Content Journal. Its inventory presentation integrates Configurable UI, Curios, Sophisticated Backpacks, RPG Stats, Diet, Systemic Salience, Death's Door, and Fighting Styles.

Build with `./gradlew verifyFull stageRuntimeJar`. The reobfuscated runtime JAR is `build/libs/better-journal-inventory-0.1.0.jar`.

The journal layout targets 1920×1080 physical resolution or higher. Below that size, the inventory, record, and EMI use tabs; compact layouts are best effort. Equipped and directly opened backpacks share the journal screen, and the center pane grows with backpack capacity so every storage slot stays visible at the target resolution.
