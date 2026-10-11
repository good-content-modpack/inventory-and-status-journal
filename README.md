# Better Journal Inventory — native combined inventory

## Scope and authority

This repository owns native Journal integration and authoring inputs. Read [local instructions](AGENTS.md)
and the [shared documentation/policy index](../../better-content-modpack/docs/README.md).
The sole shared acceptance contract is [native parity](../../better-content-modpack/docs/inventory-parity.md).


Forge 1.20.1 / Java 17. Identity remains `better_journal_inventory` / `better-journal-inventory-0.1.0.jar`.

## Authority and view selection

The retired backpack-backed player inventory remains prohibited. Minecraft owns the ordinary nine hotbar and 27 main slots; Sophisticated owns backpack contents, identity, settings, upgrades and storage synchronization; Curios owns equipment capabilities and equip rules. No inventory aliases, custom storage capability, prediction engine, transfer engine, storage channel or journal EMI inventory handler is introduced.

Opening the ordinary Survival inventory selects a native view once. With the existing standardized twelve-slot capability and an initialized equipped `better_backpack`, the client requests Sophisticated's native explicit equipped-slot opening path. Otherwise it requests the native Curios inventory, which retains personal crafting and the vanilla recipe book. Capability-not-ready, Creative and Spectator paths retain their normal native behavior. No first-backpack search is used for this selection. A new/uninitialized bag must first be opened through Sophisticated's own normal controls; this integration does not initialize or repair roots. The server rechecks the targeted context before native construction and uses native Curios fallback for an invalid equipped context.

The combined menu is still `BackpackContainer` and the screen is still `BackpackScreen`. Only its equipped personal-inventory context is augmented. Placed/nested bags, ordinary containers, machines and tables retain their native menus. Fresh native armour/offhand implementations come from a never-opened throwaway `InventoryMenu`, never from another live menu; twelve fresh native `CurioSlot` instances bind existing handlers. The opened backpack slot is locked and its existing UUID remains valid or the menu closes normally. No UUID substitution or rebinding occurs.

## Personal crafting and native EMI

The combined view hosts a menu-local Minecraft `TransientCraftingContainer(2,2)`, `ResultContainer` and `ResultSlot`. A transient Sophisticated crafting descriptor exposes these four input slots and the result to its existing handler. It has no upgrade item, installed upgrade slot, saved wrapper inventory or personal-grid NBT. Native matching, consumption and remainders remain Minecraft-owned; native Core handles clicks, transfers and synchronization. Partial quick-move output preserves the native InventoryMenu remainder/drop lifecycle. Grid ingredients return through native player inventory/drop handling on close; reconstruction retains the same matrix.

Personal crafting is the default EMI target unless a real native crafting upgrade is explicitly open. Shaped EMI display inputs are projected from padded display coordinates into genuine four-cell metadata; non-fitting recipes are rejected. Equipment is excluded from client/server ingredient-source metadata. The existing Sophisticated EMI handler and recipe-transfer messages perform the actual fill. A transient public `EmiRecipe` argument view supplies four input cells to the untouched EMI filler at the native Core caller; it is never registered as a recipe or inventory handler. No mixin targets EMI's guarded internal filler. Invalid introduced-grid metadata stops at the existing native message entry before its subsequent output click. Installed crafting upgrades retain native 3x3 inventory, persistence, settings and refill behavior. Closing the native crafting-upgrade tab returns EMI targeting to personal crafting. The combined screen does not provide a vanilla recipe-book interface; the no-backpack Curios view does. Its two native button callbacks invoke Minecraft's existing visibility operation (including vanilla settings synchronization), rather than EMI's intercepted global toggle. A late, scoped init listener restores only the existing native Curios book button hidden by FastBench; global EMI/FastBench settings and foreign screens are unchanged.

Custom Sort/Stack/Trash Cursor/Undo remain retired. Sophisticated's native controls remain available.

## Restored original presentation

The archived original Record and EMI Index/Favorites implementations are restored with native bounds adapters, not redesigned. Character information, Stats/Plan, stances, nutrition/aspects and body/Mend use existing gameplay APIs. Only the left Record player model is removed. Native Curios retains its central model; the combined backpack view adds one model in its central equipment area.

Record and Index/EMI + Favorites are persistent together on supported vanilla inventory, native Curios and equipped-combined views, including vanilla fallback when Curios is not ready. There are no hidden pages or Ctrl+J/toggle navigation. One immutable per-frame layout derives from identified native geometry, not arbitrary child widgets. Side panels are at most 300 logical pixels; narrow mode uses a single-column, independently scrollable Record (minimum 112 pixels) and an EMI panel (minimum 96 pixels). A below-fit viewport produces a bounded system-message warning with required GUI dimensions; it is not accepted as a successful layout. Essential panels draw in the native container foreground, with a once-per-frame fallback for modal book branches. Native tooltips/carried stacks and native storage behavior remain authoritative.

The equipped equipment/Curios/model/personal-2x2 section is 320x128 logical pixels, horizontally centred eight pixels below the entire native backpack frame. The native 27+9 player slots remain in the native frame, distinct from bag contents. Core receives a reduced available GUI height on construction/resize and performs its own row/scroll calculations. Only appended slot positions move; menu counts, ordering, bindings and transfer groups are unchanged. Bounds include actual native upgrade-tab extents rather than an empty fixed reserve. No GUI-scale/window mutation or synthetic pointer/scroll/resize input is used.

Native saved-tab restoration remains separate from explicit crafting selection. The first screen initialization selects personal crafting; subsequent explicit selection survives recipe-screen return/reconstruction. Native saved settings, flags, contents and packets are untouched.

Below-fit views retain the native menu and display a wrapped, foreground notice naming that menu, its required GUI dimensions and the actual GUI dimensions. The notice is drawn above the container, not only in chat where the menu can obscure it; it never changes GUI scale or resolution.

Dark native surfaces and essential panels are mandatory on supported player-inventory views, including `enabled=false`. The existing setting controls optional decoration/theming outside those essential views only. Known 256x256 native GUI background masks intentionally recolour non-neutral parchment backgrounds using the established dark palette; this is a scoped exception to coloured-pixel preservation. Pixels outside those masks, alpha, dimensions, UVs, functional icons/indicators, stitched atlases, fonts, world/entity textures and tooltip assets remain unchanged. Unknown replacement sizes retain native textures and emit a theme-limitation warning. Generated resources remain private, with a shared 64-MiB budget, separate mandatory/optional cache keys and reload/eviction release. The two slot-coordinate access-transformer entries duplicate Core's existing layout access; they do not change runtime authority.

## Verification and current requirements

Run the [local source/staging gate](AGENTS.md). Tests cover original panel-method fidelity,
geometry, retired-fixture absence and explicit native integration boundaries. Compiled guards
allow only named integration targets and reject retired machinery. No storage test support is
built/deployed. Dependencies are pinned to Sophisticated Backpacks 3.24.35.1675 / Core
1.3.21.1676 (pack CurseForge IDs 7916619 / 7916595).

Source/bytecode checks do not establish rendered visibility, paired interactive behavior or
third-party storage correctness. Follow [shared native parity](../../better-content-modpack/docs/inventory-parity.md)
and [local scenarios](docs/inventory-acceptance.md). Inspect supported narrow/vanilla fallback,
reload and native Polymorph selection on both paths; historical equipped frames are not proof
for a current fallback. This living document is not a runtime acceptance ledger. No fresh runtime
verification, historical item-loss recovery or affected-save migration is claimed here.

Worlds, screenshots, candidates and reports are disposable at task handoff under the shared
policy. This development environment is not a save backup service, and old builds are not retained
for attempted revisitation. Do not use deleted fixture paths or earlier verdicts as current proof.
