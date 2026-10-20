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
  regardless of equipped backpack/root state. Ready openings cancel the intermediate vanilla screen
  and await the real native menu; three-second monotonic timeout or a second inventory press chooses
  vanilla fallback. Escape/screen changes abandon the wait; late replies close natively without
  exposing Curios or restoring replaced foreign menus. One outstanding untagged request is retained
  until reply/connection reset; same-connection player/world changes abandon rather than forget
  the pending reply. Fallback must not send another request. Capability-not-ready,
  carried-cursor, Creative and Spectator guards remain. No backpack request/search/repair.
- Journal owns presentation only on vanilla InventoryScreen and native CuriosScreen/CuriosScreenV2.
  Record/Index/Favorites, native model, body/Mend, Stats/Plan, stances and nutrition/aspects remain.
  Forge's inventory mob-effect render event is canceled only on these Journal-owned screens,
  suppressing full/compact native effect panels and tooltips independently of optional presentation
  settings or equipped bags. Essential Journal rows above the native frame replace them, using native
  effect visibility/order/duration and Forge icon/text hooks. Insufficient height uses compact icons
  with overflow hover details; below-icon-fit is explicitly unsupported with effect details on the
  notice. Actual effects, HUD icons and foreign/backpack screens remain untouched.
- Active maims show localized region/type/count and a separate combined-current-penalty summary,
  left of HEALTH/Mend when wide and stacked above it when narrow. Entries/summary/actions share
  measured wrapping and Record scrolling; treated history and additive per-type percentages are absent.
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
| Native controls | Record STANCES is the sole style entry with Journal on both Curios variants/vanilla fallback; Compat central entry remains without Journal. Quark Sort remains visible; human middle-click on native main inventory sorts once; equipment/offhand, carried cursor, overlaid controls, canceled events and disabled/unbound bindings do not sort; style selection/return retain usable native inventory |
| Backpack crafting | Real installed native 3×3 upgrade, independent ingredients/refill/settings; native EMI and upstream Polymorph behavior, no injected personal target |
| Effects | Both personal paths and vanilla/Curios variants: beneficial/harmful rows above center, amplifier and finite/infinite durations, hidden-effect exclusion, long labels, changing effects, many-effect scrolling, compact overflow and below-fit notice hover; no duplicate native panel. No native control overlap or input leakage; durations/HUD unchanged; separate backpack/foreign behavior retained, including optional presentation disabled and reload |
| Panels | Current native XP level/progress after gain, enchantment spend and zero; separately labeled Attribute points and Life peak; original Stats/Plan/stances/body/Mend/nutrition/aspects and Index/Favorites. Active region/type/count maims, combined-penalty summary, syncing/zero states, nondefault tuning, long translations, content shrink and shared Record scrolling; Mend/Cancel/progress and human hitboxes remain accessible in wide/narrow. Tooltips and temporary EMI configuration restoration remain personal-inventory only |
| Narrow/theme/reload | Concurrent panels and native controls at supported narrow/wide sizes, below-fit warning, dark personal essentials with `enabled=false`, optional backpack theme, cache/reload release without icon changes; book remains suppressed through reopen, resize/reinitialization and reload |
| Onboarding/foreign | Spectator→Survival→E and reopen; carried-cursor guard; Creative/chest/table/machine/placed/nested bag keep native behavior |
| Opening handoff | Both no-bag and equipped: no intermediate vanilla/Journal frame or layout jump; immediate/delayed native response; no duplicate request; second inventory press, Escape, timeout, foreign screen and disconnect/world change; native close of abandoned late replies; usable one-shot vanilla fallback without retries or ghost menus |

Capture actual framebuffer dimensions/GUI scale; wide reference is 3440×1440/scale 3. Use the
same changed artifact for no-backpack and equipped cases, including opening separate native
backpacks. Native API/action, LLM visual-review and human-interaction verdict separation follows the shared
contract. Automated acceptance requires inspecting the actual paired current frames and verifying
native behavior; a human-pointer gate is not required. Human actions described in the matrix
remain optional separate observations, reported `NOT_PERFORMED` unless actually exercised. No old
frame substitutes for current acceptance. No save migration, item recovery or storage requalification is claimed.

## Isolated native review support

`./gradlew stageJournalReviewSupport` builds the separate, reobfuscated
`build/review-support/journal-review-support.jar`; it is not included in the production artifact.
Use it only in explicitly authorized fresh stock-Forge client/server fixtures alongside the same
staged production JARs and pinned upstream dependencies. Set `-Djournal.review.root=ABSOLUTE_PATH`
for each process. Request files `server.request` and `client.request` are consumed once; wait for
the respective `.ack` before the next request. Client `capture NAME` writes a real framebuffer PNG
and current native screen/menu, geometry and native XP JSON after forty ticks. These are native API
observations, not human control acceptance. Together with LLM review of the actual paired frames
and the required native action checks, they can establish automated acceptance under the shared
contract. The support never injects pointer/scroll/resize input.

Server `admission` writes bounded native production observations on the connected network player:
all installed BackpackItem tiers, armor/dispenser admissions, Curios API/handler contexts and simulated
insert remainders, nonplayer wearing-mob eligibility, nonbackpack rejection in the functional
better_backpack slot and unrelated chestplate/Curios controls. A bounded test-only competing
CurioEquipEvent ALLOW listener is registered for the observation and unregistered in finally;
this checks the installed production final-admission guard rather than trusting a prior event result. It does
not equip items or synthesize interaction; failures are retained in `backpack-admission.json`.
Server setup requests: `xp-zero`, `xp-gain` (150 native XP), `xp-spend` (native enchantment cost of
three levels), `bag`, `large-bag`, `no-bag`, `legacy`, `modern`, `stop`. Bag setup uses the native
Curios `better_backpack` fixture slot and is not evidence of human equip/admission behavior. Client requests:
`inventory`, `curios`, `backpack`, `close`, `reload`, `capture NAME`, `stop`. Open requests call
native screen/packet APIs, never substitute a custom menu. The fixture supplies only a better_backpack slot,
so ordinary inventory also exercises vanilla fallback before explicit Curios open requests.
Launch separate narrow/wide geometry profiles through startup resolution/options; do not automate
resizing or scroll to expose cropped Record contents. Human tooltips/actions/scroll remain a
separate nonblocking verdict, explicitly `NOT_PERFORMED` when not exercised. Native action and LLM
frame review must still cover the affected behavior/presentation; capture existence alone is not
acceptance. Hash all production/support/upstream bytes before and after review.

## Task handoff

During authorized diagnosis retain useful images/logs and report first failure and process cleanup.
At final handoff retain worlds/saves/captures/candidates/evidence and builds/caches by default,
including failed cases, under
[generated-data.md](../../../better-content-modpack/docs/policies/generated-data.md).
Finish closes activity and deletes nothing. Purge is separately gated and protects the last known
good build and latest candidate with their support and evidence.
