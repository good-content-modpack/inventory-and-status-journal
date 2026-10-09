# Native combined inventory acceptance

The retired backpack-backed overhaul and its storage fixtures remain absent. Historical 36/208/27-row reports retain their original verdicts; neither archives nor old fixture implementations are active dependencies. This integration deliberately supersedes the former presentation-only/no-appended-slots boundary, **only** for equipment and menu-local personal crafting on the player's native equipped-backpack menu.

## Permitted integration and hard boundary

- One-time normal-inventory selection: native Curios menu, or explicit native Sophisticated equipped opening for `curios / better_backpack / 0`. Existing twelve one-slot schema and existing root UUID are required. No carried/nested search, root initialization, identity substitution or view rebinding.
- Native `BackpackContainer`/screen/handlers, player 27+9 inventory and all native storage click/transfer/synchronization remain authoritative. Fresh native armour/offhand/Curios slots use Core's extra-slot accounting. Constructor/reconstruction order and initial synchronization remain native.
- Dedicated genuine `TransientCraftingContainer(2,2)`, native result machinery and a transient crafting-discovery descriptor. No installed upgrade item, fake upgrade slot, saved personal matrix, wrapper inventory or `craftingInventory` NBT.
- Existing native EMI handler/messages perform fill and transfer. Scoped target, four-cell recipe metadata and ingredient-source exclusion only; no custom EMI handler or extraction/insertion engine. Real explicitly open crafting upgrade selects native 3x3; otherwise personal 2x2 is selected.
- Personal grid survives native slot reconstruction and returns ingredients through native inventory/drop handling on close. Invalid context closes rather than acquiring another bag.
- Only added slots are positioned for the central equipment/crafting area. The coordinate access transformer exactly duplicates Core's existing `Slot.x/y` layout access. No GUI scale/window mutation or synthetic pointer/mouse/scroll/resize input.

Retired menus/backends, bag-backed player aliases, storage capabilities/prediction/channels, click/transfer replacement, custom storage controls, fixtures/ledgers/seeded-backpack protocols/packet observers and renamed copies remain prohibited. Test-only runtime diagnostics must not ship.

## Source and compatibility gate

Run `./gradlew verifyFull stageRuntimeJar` and pack Dev. Review pinned source/bytecode: native crafting descriptor discovery, four-slot EMI metadata, extra/upgrade groups, refresh lifecycle, native source filtering, native close/partial-output lifecycle and independent 3x3 state. Check reobfuscated inherited `slotsChanged` is `m_6199_`. Compile/refmap success does not establish runtime mixin acceptance.

If transient discovery or four-cell transfer/reconstruction would require persisted fake upgrades or a replacement storage engine, stop before packaging and report the exact incompatibility. No hidden/separate-screen substitute is acceptable.

## Actual UI acceptance — separate from source checks

Fresh disposable full-pack instances/worlds only. Capture **real Minecraft framebuffer** at 3440x1440 with shipped GUI scale 3; inspect, retain and identify each image. No sketches, browser mocks or placeholder screenshots qualify. Keep actual framebuffer dimensions/scale in evidence.

| View/action | Required evidence |
| --- | --- |
| No backpack | Native Curios inventory; twelve immediately visible functional slots; native 2x2 and recipe book; one central model; original Record/Index/Favorites |
| Small/large equipped bag | Native contents/scrolling; fixed player 27+9 and personal grid; central equipment/Curios; both side panels immediately visible; native upgrade controls unobscured |
| Crafting targets | EMI browse/fill on genuine 2x2; reject non-fitting recipes; explicitly open installed native 3x3; close tab and return to 2x2; independent ingredients |
| Record and EMI | Original Stats/Plan/stances/body/Mend/nutrition/aspects and Index/Favorites/navigation; tooltip ordering and transient EMI configuration restoration |
| Fallbacks | Compact view, resource reload, presentation disabled and ordinary chest/table/machine/placed/nested bag; native unsupported rendering |

Use real human gestures or normal native API actions where appropriate. Human review covers crafting/result controls, Curios equip/reject/unequip, backpack controls and EMI target selection. Unreviewed pointer-only behavior is **unverified** and must not be labelled fully accepted. No synthetic pointer/mouse/scroll/resize input. On loss/duplication, stop and retain world/logs; no repair/reseed.

## Candidate and delivery gates

After local gates and clean validated commits/pins, package once with the existing release workflow. Audit actual production/nested JARs, then storage-free world-lifecycle/Blight and complete baseline Dist against the same unchanged ZIP pair. Preserve run IDs, hashes, strict-log outcomes, first diagnoses, failed fixtures and process cleanup. Production/content correction means a new candidate, never relabelled or lucky rerun. Full Debug is deferred.

Build 420's audit/lifecycle/Dist passes remain valid; its inventory UI was not accepted and it is superseded for these requirements. Do not claim those smoke passes resolve historical player loss. No affected-save access, migration, existing-root initialization or recovery claim. Back up existing saves; no downgrade after saving under the replacement.
