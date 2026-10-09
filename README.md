# Better Journal Inventory — native presentation

Forge 1.20.1 / Java17. The historical mod/resource identity and runtime filename remain `better_journal_inventory` / `better-journal-inventory-0.1.0.jar`.

## Native behavior

The backpack-backed player-inventory overhaul is retired. Minecraft owns all nine hotbar and 27 main-inventory slots, regardless of backpack equipment. Every container keeps its native menu, slots, crafting, click/transfer behavior, Forge views and item packets. Sophisticated Backpacks and Curios own their contents, settings, upgrades, controls and persistence. No player-inventory aliases, appended slots, custom inventory menu, transfer/EMI override, legacy draining, inventory protocol or save format remains.

Custom Sort/Stack/Trash Cursor/Undo actions are retired. Use native inventory/backpack controls. Existing twelve-slot Curios policy and Aether consolidation remain pack-owned and unchanged; use Curios' native menu and entry control.

## Shared client presentation

Native container screens receive common journal exterior decoration and read-only character panels: attributes, Stats/Plan, stance navigation, nutrition/aspects and body/Mend presentation through the existing gameplay APIs. Wide layouts reserve a left margin; compact layouts are collapsed by default and offer RECORD when a safe tab fits, or Ctrl+J. Escape dismisses the record overlay before closing the native screen. The layer does not move the container, its slots or native widgets. EMI receives presentation exclusion bounds only, never a custom recipe handler.

Supported `textures/gui/*.png` draws use private generated textures in a finally-restored container-render scope. Near-neutral pixels alone receive a single global journal palette lookup. Alpha, dimensions and native UV geometry are unchanged; coloured pixels are exact. Item/block atlases, fonts, world/entity textures and tooltips are excluded. Resources with metadata, invalid/missing/oversized images and custom drawing paths fall back to native interiors. Original texture identities/files are never overwritten. Generated resources use a64MiB image budget and are released on resource reload/eviction.

`better_journal_inventory-client.toml` exposes `enabled`; disabling presentation has no server, inventory or save effects. Unrelated title/pause/Create World styling remains.

## Validation and status

Run `./gradlew verifyFull stageRuntimeJar`. The gate includes pure palette/exclusion and native-fixture boundary tests, compiled-production guards rejecting retired inventory/packet machinery and gameplay/storage/network mixin targets, and separate support isolation. The staged reobfuscated runtime remains under `build/libs/`. Native body/stats panels use optional cooperation predicates in Death's Door and RPG; disabling presentation restores those mods' normal overlays without screen-name hacks.

`better-native-inventory-test-support.jar` is a separate disposable-fixture artifact, never production content. Its27 native-client scenarios begin with no-backpack2×2 shift-crafting and require independent server accounting, native client synchronization and close/reopen. Separate native persistence verifies120/Omega/MAX/filter/fullNBT while Forge main storage remains the ordinary36 player cells. No old source/manifest/backend is an active build input.

**Work in progress: source-level verification is not runtime or visual acceptance.** The native fixture driver is implemented; focused runtime qualification and a fresh complete-Dist candidate are still required before a delivery claim. Do not use old 36/208-row passes as validation of this implementation. Full Debug is deferred by user choice.

## Reference and world safety

The pre-removal source/history, old accounting fixtures, pack harness snapshot and old JAR are preserved at `/home/dev/workspace_artifacts/reviews/inventory-overhaul-retired-20261008/`. That archive is never a build input or dependency. The user reported no-backpack shift-crafting ingredient/output disappearance; the old client coverage missed that path and the actual mechanism was not established. Build413 is superseded/unsafe for important worlds; historical ZIP bytes and evidence remain unchanged.

No automatic migration or repair is performed. Native backpack UUIDs, contents/settings/upgrades and Curios saves are not rewritten. Old overhaul worlds may have empty physical main slots because items are in backpacks; back up first and move items through normal gameplay. Already lost items are not recreated. Do not downgrade after saving with the replacement, and do not use the affected user world for qualification.
