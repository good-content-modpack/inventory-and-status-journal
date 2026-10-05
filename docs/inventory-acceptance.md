# Inventory acceptance matrix

Use a fresh test world and the same player on a local server and a dedicated server. Keep the candidate JAR and screen resolution recorded with each run. Pointer actions in this matrix require a human; the pack harness does not synthesize mouse movement or clicks.

For every screen below, capture screenshots in the dark journal theme at 1920×1080 and one compact resolution. Verify slot alignment, labels, hover tooltips, carried stack rendering, EMI overlap, scroll bounds, and that no 27-slot vanilla player grid remains visible. Record any unsupported menu class shown by the transfer warning.

| Surface | Storage and visual checks | Interaction checks |
| --- | --- | --- |
| Journal, no backpack | Hotbar, armor, offhand, craft and Curios visible; no empty bag panel | Open and close with inventory key and Escape; all buttons including Stats, Plan, Mend, Stances, Trash, Undo |
| Journal, equipped backpack | Bag grid and scroll at each backpack tier | Left/right pickup, split, merge, swap, shift transfer both ways, number keys, left/right drag, SORT, STACK, Trash, Undo |
| Direct backpack screen | Storage, upgrades, hotbar, craft and equipment visible | Left/right, shift, number keys, drag, upgrade controls, close/reopen |
| Chest and barrel | Bag panel beside native storage; hidden player grid | Shift transfer both ways, bag click and drag, number keys, container close/reopen |
| Crafting table and furnace | Bag panel beside native inputs/results; hidden player grid | Result shift transfer, bag to input, hotbar number keys, recipe changes |
| Anvil, smithing and enchanting | Bag panel and controls unobscured | Inputs, output and bag transfers; invalid items rejected |
| Modded machine and storage menus | Panel layout, hotbar validation, explicit transfer warning if unsupported | Inputs, outputs, filters, ghost slots, upgrades, shift transfer |
| Creative inventory and search tabs | Only nine portable player slots plus bag panel | Palette shift insertion fills hotbar then bag; click, drag, number key and clear paths |
| EMI recipe viewer from R and U | Recipe card, tabs, navigation and tooltips match current theme | Open from journal, back/forward, page/category buttons, return to same journal/menu |

## Vanilla parity checklist (journal rewrite acceptance)

Every journal-treated surface must be indistinguishable from a vanilla inventory in outcome and
feel. Run each operation side by side on a reference vanilla inventory and on the listed journal
surface and compare results:

1. Pick up, place in an arbitrary cell, split (right click), merge and swap stacks.
2. Left drag (even split) and right drag (one per cell), including drags spanning bag, hotbar and
   native container cells in one gesture.
3. Shift-click in both directions (container ↔ bag, hotbar ↔ bag), verifying the deterministic
   order: container source fills hotbar then bag; bag source fills container then hotbar; hotbar
   source fills bag then container.
4. Number-key swap with hovered bag or curio cells; drop-key throw from any cell.
5. Recipe book: click-to-fill and craft-all with ingredients that exist only in the backpack.
6. Full-inventory pickup overflow returns to the world only when hotbar and bag are both full.
7. EMI R and U open recipes and usages for: bag cells, curio cells, armor/offhand cells and craft
   cells on every surface in the matrix; EMI recipe fill (R) writes into bag slots.
8. Screenshot assertion: on every journal-treated surface (dark journal theme, 1920×1080 and one
   compact resolution) no vanilla player-grid cell is visible anywhere.
9. Toggle the surface conformance overlay (F9) on each surface and record the reported
   `SurfaceModel` kind, slot ranges and denylist reason with the run.

Run the following sequences with an empty bag, a full bag, a partially filled hotbar, and a full hotbar. Check item counts on both client and server after each action, including after reopening the screen:

1. Equip, unequip, requip, close, reopen; repeat rapidly and across a server round trip. Confirm no freeze, stale bag contents, duplicate or lost item, or crash.
2. Open while Curios and bag contents are still syncing. Make a bag action immediately; verify the predicted view reconciles to the server result without an opening screen.
3. Pick up matching and nonmatching items with empty, partial and full hotbar and bag. Check that overflow returns to the world when both are full.
4. Click or drag while the bag is removed or replaced, and while the menu is closed. Confirm stale packets are rejected and the newly equipped bag is untouched.
5. Disconnect and reconnect, switch worlds, and resize the window while holding a stack. Confirm cursor and bag state survive or reconcile correctly.
6. Verify all visible buttons and controls with screenshots before and after each push. Record the first incorrect frame and the server item counts for any failure.
