# Better Journal Inventory — native combined inventory

Forge 1.20.1 / Java 17. Identity remains `better_journal_inventory` / `better-journal-inventory-0.1.0.jar`.

## Authority and view selection

The retired backpack-backed player inventory remains prohibited. Minecraft owns the ordinary nine hotbar and 27 main slots; Sophisticated owns backpack contents, identity, settings, upgrades and storage synchronization; Curios owns equipment capabilities and equip rules. No inventory aliases, custom storage capability, prediction engine, transfer engine, storage channel or journal EMI inventory handler is introduced.

Opening the ordinary Survival inventory selects a native view once. With the existing standardized twelve-slot capability and an initialized equipped `better_backpack`, the client requests Sophisticated's native explicit equipped-slot opening path. Otherwise it requests the native Curios inventory, which retains personal crafting and the vanilla recipe book. Capability-not-ready, Creative and Spectator paths retain their normal native behavior. No first-backpack search is used for this selection. A new/uninitialized bag must first be opened through Sophisticated's own normal controls; this integration does not initialize or repair roots. The server rechecks the targeted context before native construction and uses native Curios fallback for an invalid equipped context.

The combined menu is still `BackpackContainer` and the screen is still `BackpackScreen`. Only its equipped personal-inventory context is augmented. Placed/nested bags, ordinary containers, machines and tables retain their native menus. Fresh native armour/offhand implementations come from a never-opened throwaway `InventoryMenu`, never from another live menu; twelve fresh native `CurioSlot` instances bind existing handlers. The opened backpack slot is locked and its existing UUID remains valid or the menu closes normally. No UUID substitution or rebinding occurs.

## Personal crafting and native EMI

The combined view hosts a menu-local Minecraft `TransientCraftingContainer(2,2)`, `ResultContainer` and `ResultSlot`. A transient Sophisticated crafting descriptor exposes these four input slots and the result to its existing handler. It has no upgrade item, installed upgrade slot, saved wrapper inventory or personal-grid NBT. Native matching, consumption and remainders remain Minecraft-owned; native Core handles clicks, transfers and synchronization. Partial quick-move output preserves the native InventoryMenu remainder/drop lifecycle. Grid ingredients return through native player inventory/drop handling on close; reconstruction retains the same matrix.

Personal crafting is the default EMI target unless a real native crafting upgrade is explicitly open. Shaped EMI display inputs are projected from padded display coordinates into genuine four-cell metadata; non-fitting recipes are rejected. Equipment is excluded from client/server ingredient-source metadata. The existing Sophisticated EMI handler and recipe-transfer messages perform the actual fill. A transient public `EmiRecipe` argument view supplies four input cells to the untouched EMI filler at the native Core caller; it is never registered as a recipe or inventory handler. No mixin targets EMI's guarded internal filler. Invalid introduced-grid metadata stops at the existing native message entry before its subsequent output click. Installed crafting upgrades retain native 3x3 inventory, persistence, settings and refill behavior. Closing the native crafting-upgrade tab returns EMI targeting to personal crafting. The combined screen does not provide a vanilla recipe-book interface; the no-backpack Curios view does.

Custom Sort/Stack/Trash Cursor/Undo remain retired. Sophisticated's native controls remain available.

## Restored original presentation

The archived original Record and EMI Index/Favorites implementations are restored with native bounds adapters, not redesigned. Character information, Stats/Plan, stances, nutrition/aspects and body/Mend use existing gameplay APIs. Only the left Record player model is removed. Native Curios retains its central model; the combined backpack view adds one model in its central equipment area.

At 3440x1440, GUI scale 3, both original side panels reserve 300 logical pixels. Native bag/player layout and scrolling remain native; the added equipment/personal-crafting column is outside the bag grid. Lower-height layouts compress equipment to keep personal crafting visible. Compact Record/EMI pages intercept otherwise-unhandled native clicks, release and drag events without replacing EMI's dispatch. No GUI-scale/window mutation or synthetic pointer/scroll/resize input is used.

The original near-neutral theme invariants remain: private generated resources, preserved alpha/dimensions/UV/coloured pixels, excluded atlases/fonts/world/entity textures/tooltips, 64 MiB cache, reload/eviction release and unsupported-renderer fallback. Disabling presentation changes decoration only, not menu authority or contents. The two slot-coordinate access-transformer entries duplicate the pinned Core's existing layout access; they do not change runtime authority.

## Validation and acceptance status

Run `./gradlew verifyFull stageRuntimeJar`. Local tests cover archive method fidelity, geometry, retired-fixture absence and explicit native integration boundaries. Compiled guards allow only named integration targets and reject retired machinery. No storage test support is built or deployed. Dependencies are pinned to Sophisticated Backpacks 3.24.35.1675 / Core 1.3.21.1676 (pack CurseForge IDs 7916619 / 7916595).

Source/bytecode checks do **not** establish rendered visibility, interactive parity or third-party storage correctness. Delivery requires actual full-pack framebuffer inspection at 3440x1440/scale 3, explicit human-interaction verdicts, packaged source/artifact audits, storage-free world-lifecycle/Blight safeguards and complete unchanged-candidate Dist. Full Debug remains deferred. Missing pointer-only review remains unverified, never a full acceptance claim. See `docs/inventory-acceptance.md`.

Build 420 retains genuine audit/lifecycle/Dist passes but was not inventory-UI validated and is superseded for these UI requirements. Historical storage failures and their evidence retain original verdicts. Removed overhaul and storage-fixture archives are reference only, never active build inputs.

No affected-world access, migration, repair or item-recovery claim is made. Back up important saves before upgrading; do not downgrade after saving under the replacement. The historical player loss mechanism remains unexplained.
