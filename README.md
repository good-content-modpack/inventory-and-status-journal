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

Run `./gradlew verifyFull stageRuntimeJar`. The gate includes pure palette/exclusion and production-retirement boundary tests plus compiled-production guards rejecting retired inventory/packet machinery and gameplay/storage/network mixin targets. No storage test support is built or staged. The staged reobfuscated runtime remains under `build/libs/`. Native body/stats panels use optional cooperation predicates in Death's Door and RPG; disabling presentation restores those mods' normal overlays without screen-name hacks.

Inventory acceptance is a production-source and packaged-JAR authority-boundary audit, not independent qualification of Minecraft or third-party storage semantics. All custom storage test implementation/commands/manifests/build tasks are removed; the departing native fixture is preserved only at `/home/dev/workspace_artifacts/reviews/native-storage-fixtures-retired-20261009/`. Independent observational runtime diagnostics live in their own test-only support under better-runtime-diagnostics, never in this mod or distributions.

Delivery requires the audit, local source gates, baseline complete Dist and storage-free focused world-lifecycle/Blight save safeguards on one unchanged fresh candidate. Historical storage-test passes/failures retain their original status and are not reinterpreted. Full Debug and human pointer/visual acceptance are deferred. Neither the audit nor baseline smoke explains the historical loss or certifies every third-party scenario.

## Reference and world safety

The pre-removal source/history, old accounting fixtures, pack harness snapshot and old JAR are preserved at `/home/dev/workspace_artifacts/reviews/inventory-overhaul-retired-20261008/`. That archive is never a build input or dependency. The user reported no-backpack shift-crafting ingredient/output disappearance; the old client coverage missed that path and the actual mechanism was not established. Build413 is superseded/unsafe for important worlds; historical ZIP bytes and evidence remain unchanged.

No automatic migration or repair is performed. Native backpack UUIDs, contents/settings/upgrades and Curios saves are not rewritten. Old overhaul worlds may have empty physical main slots because items are in backpacks; back up first and move items through normal gameplay. Already lost items are not recreated. Do not downgrade after saving with the replacement, and do not use the affected user world for qualification.
