# Journal inventory acceptance

Inventory acceptance has four independent results: **server semantics**, **client synchronization**,
**persistence**, and **manual visual/pointer acceptance**. Passing an internal menu test does not
certify pixels, hover targeting, or a mouse gesture. Automated mouse movement/clicks are prohibited.

## Automated contracts

`./gradlew verifyFull stageRuntimeJar` builds production and the separate fixture-only
`build/libs/better-journal-test-support.jar`, runs JVM accounting/routing/registration tests, and
checks test-support exclusion. The support mod is installed only in disposable pack fixtures;
it must never enter pack `mods/`, production JARs, or release ZIPs.

The pack facade supports `./test.main.kts dist --target journal-inventory` (sentinels) and
`./test.main.kts debug --target journal-inventory` (full matrix and dedicated persistence).
Fresh candidates use the authorized `release.main.kts` workflow. Preserve each failed fixture
and its candidate/support hashes before retrying.

- Stack accounting includes complete stack NBT, counts, physical bag storage once (not inventory
  aliases), grid, cursor, equipment, native containers, and scenario drops. Result previews are
  not owned items. Crafting checks explicit recipe deltas, including containers/remainders.
- Matrix cases cover no bag and basic/copper/iron/gold/diamond/netherite bags, empty/matching/full
  destinations, capacity limits, repeated crafting, planks/canvas/honey recipes resolved from
  the loaded recipe manager, and visible-first destinations.
- Shared operations cover split/merge/place, NBT-distinct stacks, number swap, throw, both drag
  modes, collect, overflow, replacement, and representative native chest/crafting/furnace menus.
- The client driver opens with the normal inventory key and dispatches clicks/recipe requests
  through the normal client game-mode/network path. Correlated snapshots after synchronization
  compare server and client slot identity, stack NBT/counts and cursor; EMI fill executes the
  registered public handler rather than merely checking a registration log line.
- Dedicated reconnect/restart and integrated-server save/reopen checkpoints persist real
  shift-crafted output merged into existing storage, labeled bag/hotbar stacks, and UUID/NBT.
  These are separately reported from ordinary world-marker persistence; their pass must be
  established by the corresponding runtime evidence, not inferred from a successful save.

The bag block uses **the complete native capacity, growing to the viewport then paginating**.
There is no storage scrolling, arbitrary capacity cap, GUI-scale change or OS-window resize.
All server slot IDs remain stable; off-page positions cannot be hovered/clicked/dragged.
Page Up/Down navigates storage unless a text editor owns input; Ctrl+Page Up/Down retains
section navigation. Resize anchors the first visible cell where possible. Only a short-lived
explicit action intent plus positive authoritative storage changes reveals an off-page destination;
background updates never navigate pages. Foreign menus use their native player-main face plus surplus slots. Exotic/unsupported menus remain native
with an explicit warning. No custom portable prediction/action protocol remains.

## Storage and compatibility requirements

`PortableStorageAccess` resolves one captured server binding (schema/UUID/revision/native capacity).
Stale mutations fail closed. The binding-ready handshake is bounded; normal close handling owns
cursor/grid cleanup before journal reopening or foreign-menu close. Item/NBT packets remain vanilla;
full integer bag counts require matching menu/binding/state/slot and item identity. No client-authored
counts or custom action prediction are accepted. Reads/simulation never initialize bag UUIDs;
server equip/load readiness does. Native indexed dirty notification and storage-upgrade callbacks
remain slot-specific. Native contents beyond the former cell72 boundary stay in place, not migrated.

The Forge player main view exposes hotbar plus full bag; the joined view adds native gear and the
horizontal view remains native gear. Retained wrappers are sealed on binding changes. Raw public
`Inventory.items` cannot provide a full bag without breaking vanilla indices: direct-list readers
remain an explicit integration limitation, while legacy/main raw writes are drained through validated
insertion and normal overflow drops when capabilities are ready. Native creative remains unchanged.
Runtime API, native filter/stack-upgrade, pagination and lifecycle coverage must be reported from the
hashed support manifest/evidence, not inferred from JVM/source-contract tests.

## Human acceptance (exact final candidate required)

Record candidate ZIP and journal JAR hashes, recipe ID, backpack tier/capacity, storage/hotbar
occupancy, resolution and scenario. Use a disposable world, never a player-owned save.
Run at **1920×1080 and 1280×720**, with **no bag, basic bag and largest supported bag**.

| Surface | Pointer/visual checks |
| --- | --- |
| Journal crafting | Shift-click an actual hovered result; output appears in a reachable cell; one and repeated crafts; empty, matching, partial and full capacity; inputs/remainders correct; close/reopen retains items |
| Journal storage | Pickup/place, split/merge, number keys, left/right drag, double-click collect; cursor remains above chrome; all storage pages reachable; hidden cells never hit/drag targets; oversized counts readable |
| EMI and recipe book | Actual fill button, R/U on bag/craft/armor/Curios cells, recipe navigation/return, fill/craft-all using bag-only ingredients beyond cell 27 |
| Chest/crafting/furnace and Sophisticated storage | Cross-surface dragging and shift transfer, native controls unobscured, no unexpected player-grid duplication, filters/upgrades remain native |
| Equipment/Curios | Equip/unequip callbacks and effects; backpack replacement mid-menu; old bag contents preserved |
| Native creative | Palette insertion and native creative behavior; no survival-menu assumptions |
| Lifecycle | Resize while carrying, reconnect, save/reopen, death dropping bag with contents in a disposable world |
| Controls | Stats, Plan, Mend, Stances, Sort, Stack, Trash, Undo; readable labels, no overlays hiding results or carried items |

Keep native before/after screenshots **and state evidence**; a screenshot alone does not prove
an interaction. Capture first incorrect frame and authoritative item counts on failure. Record
unsupported menu warnings. If the human gate is unavailable, report **visual acceptance pending**,
not complete inventory signoff. The original build-398 report still requires exact human-pointer
reproduction unless that case is explicitly observed; an internal regression is not a substitute.
