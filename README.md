# Better Journal Inventory — separate native inventory and backpacks

## Scope and authority

This repository owns Journal presentation and authoring inputs. Read [local instructions](AGENTS.md)
and the [shared documentation/policy index](../../better-content-modpack/docs/README.md).

## Bounded playtest diagnostics

Loader SLF4J `bc.playtest.better_journal_inventory.*` emits INFO startup/providers/own source
(UNKNOWN when absent) and DEBUG local native-open admission, outstanding-reply rejection,
abandon/timeout/drain/response/context-reset transitions. `local_attempt` is a monotonic local
counter, not an upstream Curios packet nonce; unsolicited opens are explicitly distinguished.
No menu prediction, packet aliases, inventory scans, item tags or parallel storage/history are
introduced. Unchanged waiting ticks/render frames are silent. One shared 120/minute burst20
budget, 256 aggregate keys, 2048-character record limit and 30-second summaries bound logging;
disconnect/server stop clears logging keys without refilling allowance. Request tombstones stay
owned by the existing state machine. Standalone remains INFO; the pack selects scoped DEBUG.
Source checks do not establish paired native inventory visual/behavior acceptance.
The sole shared acceptance contract is [native parity](../../better-content-modpack/docs/inventory-parity.md).

Forge 1.20.1 / Java 17. Identity remains `better_journal_inventory` / `better-journal-inventory-0.1.0.jar`.

## Native screen separation

Opening ordinary Survival inventory requests native Curios once when the existing standardized
twelve-slot capability is ready. Backpack presence, initialization and contents do not affect this
selection. When ready, the intermediate vanilla InventoryScreen opening is cancelled: the current
view remains visible until the server opens the actual native Curios menu, so equipment and Journal
panels appear together without a vanilla-to-Curios layout swap. No container is predicted locally.
A monotonic three-second deadline opens usable vanilla fallback once without sending another request.
A second inventory press chooses vanilla immediately; Escape or switching screens abandons the wait.
A late abandoned native reply is cancelled and closed through the native menu lifecycle, preserving
only a vanilla/non-container view, never a foreign menu the server replaced. Because the upstream
request has no nonce, automatic opens remain on vanilla fallback until an abandoned reply drains
or the connection changes. Player/world changes on the same connection abandon the wait but retain
its late-reply tombstone. No automatic retries or custom opening protocol.
Capability-not-ready, carried-cursor, Creative and Spectator paths retain their normal native behavior.
These are source contracts; paired rendered and human-interaction acceptance remains independent.

Sophisticated Backpacks opens separately through its own native controls. Journal does not redirect
ordinary inventory to it, add equipment/model/personal-crafting slots, reserve lower screen space,
intercept backpack opening packets, lock equipment slots or replace native tab/EMI behavior.
Backpack screens have no Journal-decorated Record/Index/Favorites side panels; ordinary EMI's
native Favorites subpanel remains independent. Sophisticated's native storage,
27+9 player slots, scrolling, upgrade tabs, settings and installed crafting upgrades remain untouched.
Placed/nested/carried bags, ordinary containers, machines and tables also retain native menus.

Minecraft owns ordinary inventory and personal 2×2 crafting. Curios owns equipment capabilities and
equip rules. Sophisticated owns backpack contents, identity, settings, upgrades and synchronization.
There is no Journal storage backend, inventory alias, prediction/transfer engine, storage channel,
custom EMI inventory handler, fake upgrade, personal crafting NBT or root initialization/repair.
Custom Sort/Stack/Trash Cursor/Undo remain retired; upstream native controls remain available.

## Native crafting, EMI and Polymorph

Vanilla/Curios personal crafting uses its existing native matrix, result slot, consumption,
remainders and close lifecycle. Native EMI handles personal 2×2 fills; Journal registers only
presentation bounds/exclusions and does not supply recipe handlers or transfer metadata adapters.
Separate backpack crafting uses installed native upgrades and their original independent 3×3
matrix, persistence, settings and refill behavior. No extra personal grid or crafting descriptor
is injected into backpack menus.

Polymorph uses its own selector/widget and server selection authority on vanilla/Curios. Scoped
Curios recipe lookup bridges both container variants to the native player recipe selection API;
foreign screens, including backpacks, retain upstream providers. Both native Curios variants
always keep the vanilla recipe book closed and its existing button hidden/inactive, independently
of equipment readiness, backpack presence and presentation settings. The book closes through
Minecraft's native visibility operation immediately after initialization, before book-dependent
placement; later reopening triggers the screen's native reinitialization. This can save the shared
crafting-book preference as closed. Vanilla fallback and foreign screens remain free to open their
book under existing pack policy. No substitute EMI toggle or global EMI/FastBench setting change
is introduced. Better Compat Fixes admits both Curios variants to native Quark buttons/middle-click
routing. Journal's Record STANCES action is the sole Fighting Styles entry on Journal-owned personal
inventory; Compat retains its central button when Journal is absent, without optional class linkage.

The pack's ordinary right sidebar reserves three native Favorites rows alongside Index, including
backpacks, chests and machines. EMI forbids a type appearing in both pages and subpanels, so
Favorites is not duplicated in the authored ordinary page list. If native Index/Favorites capacity
cannot coexist, a presentation-only adapter temporarily exposes Favorites as a native page; it
restores the subpanel on screen/geometry changes and before Journal layout. It never draws a
custom item grid, ignores EMI exclusions or moves native slots. Existing saved EMI preferences
may need the Favorites subpanel configured manually.

## Retained Journal presentation

Original Record and EMI Index/Favorites implementations remain on supported vanilla and native
Curios inventory views, with or without an equipped backpack. Character information, Stats/Plan,
stances, nutrition/aspects and body/Mend use existing gameplay APIs. The native inventory mob-effect
panels (full rows, compact icons and their hover tooltips) are suppressed on Journal-owned vanilla
and both Curios screens, with or without an equipped backpack and regardless of optional presentation
settings. Essential Journal presentation replaces them with native-ordered, inventory-visible effects
above the occupied native frame: icon/name/amplifier/duration rows, with hover-scoped scrolling.
It uses native duration formatting and Forge visibility/icon/text hooks. At less than two rows of
available height it falls back to compact icons with full hover details and an overflow indicator;
if even icons cannot fit it shows an unsupported-geometry notice with the effect list on hover.
Native slots stay fixed, including around recipe-book/Curios decoration and protruding controls.
Effects bounds participate in the per-frame snapshot and EMI exclusions. Active buffs/debuffs and
HUD icons are unchanged. Separate backpack and foreign screens retain native effect rendering.
Record displays the native
LocalPlayer's current XP level and progress toward the next level above Attributes in both layouts.
Attribute points and Life peak have separate labels; neither is presented as current spendable XP.
The XP display is read-only: no new XP state, packets, gameplay or HUD behavior. Shared Record-local
offsets keep drawing, actions, nutrition tooltips and scroll bounds aligned below the XP section.
The wide nutrition row budget reserves the XP header so the reference layout keeps Mend visible.
Only the left Record player
model is removed; the native central inventory/Curios model remains. Narrow and wide body sections
share Death's Door's active Mend/Cancel action, progress percentage/bar and subject-bound status.
Starting care is disabled while body data is unavailable or there are no injuries; completion,
cancellation and interruption feedback is brief and clears when closing/changing subjects.
Active maims appear in deterministic region/type order with localized names and counts, without
treated history. Wide Record places the list to the left of HEALTH/Mend; narrow Record stacks it
above HEALTH. A separate current-injury summary uses server-supplied torso, combined-arm and summed
clamped leg reductions, death probability and per-maim treatment time. Arm percentages appear once
for attack damage/reach (and Epic Fight geometry when loaded), not as attack speed or additive
per-injury penalties. These are injury contributions, not final attributes after other effects.
Wrapped entries, summary and controls share measured content height and one Record scroll domain;
unavailable bodies remain syncing, and zero injuries do not produce a nonzero penalty summary.

Record and Index/Favorites are persistent together. There are no hidden pages or Ctrl+J/toggle
navigation. One immutable per-frame layout derives from native geometry, including recipe-book
and Curios decoration bounds. Side panels are at most 300 logical pixels. Narrow mode uses a
single-column independently scrollable Record (minimum 112 pixels) and an EMI panel (minimum
96 pixels). Below-fit views keep the native menu and display a wrapped foreground notice naming
the actual menu and required/actual GUI dimensions; they are not accepted as successful layouts.
Essential panels draw in native container foreground, with a once-per-frame fallback for modal
recipe-book branches. Native tooltips, carried stacks and storage remain authoritative. No GUI
scale/window mutation or synthetic pointer/scroll/resize input is used.

Dark native surfaces and essential panels remain mandatory on supported vanilla/Curios inventory,
including `enabled=false`. Existing optional dark theming outside those views, including separate
native backpacks, retains the presentation setting's behavior. Title/menu styling is unchanged.
Known 256×256 native background masks recolour non-neutral backgrounds with the established dark
palette. Pixels outside masks, alpha, dimensions, UVs, functional icons/indicators, stitched atlases,
fonts, world/entity textures and tooltip assets remain unchanged. Unknown sizes retain native
textures and emit a limitation warning. Generated resources remain private, with a shared 64-MiB
budget, mandatory/optional cache keys and reload/eviction release. The combined integration's
slot-coordinate access transformer and direct Sophisticated API dependencies are removed.

## Verification and current requirements

Run the [local source/staging gate](AGENTS.md). Both staging and full verification validate the
final reobfuscated producer JAR's declared refmap, config/manifest registration, and every remapped
Minecraft method/field reference in default and `searge` tables. Native Curios selectors marked
`remap=false` remain native; their nested remapped Minecraft references are still checked. The
aggregate annotation processor's two sidecars are tracked Gradle outputs and regenerated by a
non-incremental Java compile when missing, then packaged directly from generated output.
No shipped/historical refmap is a build input. Tests cover original panel-method fidelity,
persistent panel geometry, pinned Curios book-suppression/Polymorph boundaries and absence of combined
backpack classes, direct Sophisticated linkage and retired storage machinery in the actual
production artifact. No storage fixtures or commands are built/deployed. Pack compatibility
references remain Sophisticated Backpacks 3.24.35.1675 / Core 1.3.21.1676 (CurseForge IDs
7916619 / 7916595); Journal no longer requires those mods to load.

Source/bytecode checks do not establish rendered visibility, paired interactive behavior or
third-party storage correctness. Follow [shared native parity](../../better-content-modpack/docs/inventory-parity.md)
and [local scenarios](docs/inventory-acceptance.md). Verify ordinary inventory with and without
an equipped bag and the separate native backpack using the same changed artifact. Historical
frames do not prove current behavior. No fresh runtime verification, historical item-loss recovery
or affected-save migration is claimed here. No data migration is introduced: existing native
inventory/equipment/backpack data remain native-owned.

Retain worlds, screenshots, candidates and reports across handoffs by default under the
[shared retention policy](../../better-content-modpack/docs/policies/generated-data.md).
Finishing activity deletes nothing; purge is separately gated.
Do not use deleted fixture paths or earlier verdicts as current proof.
