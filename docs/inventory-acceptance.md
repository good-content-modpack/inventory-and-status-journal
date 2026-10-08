# Native inventory presentation acceptance

The backpack-backed overhaul is retired. Historical 36/208-row reports and the old source/test matrices are reference evidence only; they are preserved in `/home/dev/workspace_artifacts/reviews/inventory-overhaul-retired-20261008/` and must not be relabelled new acceptance.

## Required automated qualification (pending)

A separate native fixture schema/driver must exercise normal client actions/packets and compare independent server/client accounting on disposable fixtures. The first gate is Survival 2x2 shift-crafting without a backpack: repeated recipes, merge, full hotbar with free native main storage, exactly one complete output capacity, completely full destinations, and a remainder recipe; then close/reopen. Only after that succeeds may later native crafting-table/default EMI/recipe-book, chest/furnace/machine, equipped-backpack independence/persistence/filter/upgrade, native Curios/Aether effects and theme-on/off/reload checks proceed.

No custom transfer handler, invented repairs, forced synchronization, pointer synthesis, artificial support workaround or rerun-for-luck is permitted. Preserve failed fixtures/logs and diagnose before changing the immutable candidate. Required archive/hash/audit/cleanup gates remain.

Source checks alone do not certify native runtime behavior or visual correctness. Complete Dist on the new unchanged ZIP pair is required for the requested delivery. Full Debug is deferred; human pointer/visual acceptance is independent.

## Manual acceptance

Use a fresh disposable world and instance; never the affected world. Back up existing saves before upgrade.

1. No backpack: normal crafting and repeated result shift-clicks in the native 2x2 inventory. Exact ingredients/output, including main storage when hotbar is full. No loss, duplication, hidden output or unintended drops.
2. Native crafting table, default EMI and recipe book: fill/shift-craft/return ingredients normally. No custom journal menu should open.
3. Native chest, furnace and modded machine: all controls/slots/tooltips, pickup/drag/shift/number keys/collection unchanged.
4. Equipped backpack: player main grid still has27 ordinary slots. Backpack opens through native controls; its filters/upgrades/large stacks and normal save/reopen retain native identity and contents.
5. Native Curios: existing twelve functional slots, one each; equip/reject/unequip, water/backpack slots and representative consolidated Aether effects. No duplicate equipment block.
6. Aesthetics: journal frame and supported neutral GUI interiors, preserved coloured machine indicators, legible titles/disabled widgets, native tooltips and carried stacks above decoration. Unsupported renderers may keep native interiors.
7. Side panels: Stats/Plan, stances, nutrition/aspect tooltips and body/Mend. No duplicate Mend panel; native inputs outside the panel stay native. Compact record is hidden initially, safely toggles/dismisses, and does not alter GUI scale or window dimensions.
8. Disable client presentation, reopen and reload resources: rendering changes only; inventories, slots, actions and contents remain native.

On any loss/duplication stop, preserve world/log and report exact screen/action/recipe/backpack state. Do not repair/reseed or continue valuable-world testing.
