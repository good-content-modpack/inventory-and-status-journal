# Journal-specific native integration scenarios

## Scope and authority

This document owns local screen/layout scenarios and compatibility inspection details only.
The sole shared completion, native-path parity and visual/interaction contract is
[modpack inventory-parity.md](../../../better-content-modpack/docs/inventory-parity.md).
Use [local instructions](../AGENTS.md) for source/staging commands and
[shared testing](../../../better-content-modpack/docs/testing.md) for runtime authorization.
Historical combined-screen fixtures are not dependencies.

## Local source boundaries

- Ordinary Survival inventory requests native Curios when the twelve-slot schema is ready,
  regardless of equipped backpack/root state. Vanilla stays usable pending response or readiness.
  Carried-cursor, Creative and Spectator guards remain. No backpack request/search/repair.
- Journal owns presentation only on vanilla InventoryScreen and native CuriosScreen/CuriosScreenV2.
  Record/Index/Favorites, native model, body/Mend, Stats/Plan, stances and nutrition/aspects remain.
- Personal 2×2 crafting and native EMI remain vanilla/Curios-owned. Curios Polymorph lookup/widget
  remains scoped to native personal inventory. Both exact Curios screen variants suppress the
  vanilla book/button regardless of equipment readiness or presentation settings; vanilla fallback
  and foreign screens retain pack policy. Native closure may save the shared crafting-book preference.
- BackpackContainer/BackpackScreen and Core are not augmented. No extra equipment/model/grid,
  lower height reservation, slot movement/locking, transient descriptor, transfer metadata adapter,
  saved-tab interception or backpack opening guard. Native upgrade crafting/EMI remains independent.
- Separate backpacks keep upstream controls and optional dark theming but no Journal panels.
  Vanilla/Curios essential surfaces remain dark even with presentation `enabled=false`.
- Inspect source, mixin registrations, refmap and reobfuscated production classes for absence of
  combined integration and direct Sophisticated API linkage. No slot-coordinate access transformer.

## Local scenario matrix

| Surface | Journal-specific observations |
|---|---|
| No bag/carried-only/fallback | Native Curios equipment/model where ready; vanilla fallback identified; persistent Record/Index/Favorites |
| Equipped initialized/uninitialized bag | E still opens vanilla/Curios Journal; equipment stays native; no automatic bag initialization or open |
| Separate small/large backpack | Upstream native screen/menu, 27+9 inventory, contents/scrolling and upgrade tabs; no appended section or Journal side panels |
| Personal crafting | Actual native Polymorph choices/server output on both Curios variants/vanilla fallback; native 2×2 EMI fit/rejection and close/remainders; Curios book/button stay closed/absent even with a saved open-book preference |
| Native controls | Fighting Styles and Quark Sort visible on both Curios variants/vanilla fallback; human middle-click on native main inventory sorts once; equipment/offhand, carried cursor, overlaid controls, canceled events and disabled/unbound bindings do not sort; style selection/return retain usable native inventory |
| Backpack crafting | Real installed native 3×3 upgrade, independent ingredients/refill/settings; native EMI and upstream Polymorph behavior, no injected personal target |
| Panels | Original Stats/Plan/stances/body/Mend/nutrition/aspects, Index/Favorites, tooltips and temporary EMI configuration restoration on personal inventory only |
| Narrow/theme/reload | Concurrent panels and native controls at supported narrow/wide sizes, below-fit warning, dark personal essentials with `enabled=false`, optional backpack theme, cache/reload release without icon changes; book remains suppressed through reopen, resize/reinitialization and reload |
| Onboarding/foreign | Spectator→Survival→E and reopen; carried-cursor guard; Creative/chest/table/machine/placed/nested bag keep native behavior |

Capture actual framebuffer dimensions/GUI scale; wide reference is 3440×1440/scale 3. Use the
same changed artifact for no-backpack and equipped cases, including opening separate native
backpacks. Human/API verdict separation follows the shared contract. No old frame substitutes
for current acceptance. No save migration, item recovery or storage requalification is claimed.

## Task handoff

During authorized diagnosis retain useful images/logs and report first failure and process cleanup.
At final handoff delete worlds/saves/captures/candidates/evidence and idle builds/caches under
[generated-data.md](../../../better-content-modpack/docs/policies/generated-data.md), including
failed cases. There is no build-specific preservation or save-backup exemption.
