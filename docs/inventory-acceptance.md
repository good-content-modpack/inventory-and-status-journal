# Journal-specific native integration scenarios

## Scope and authority

This document owns local menu/layout scenarios and compatibility inspection details only.
The sole shared completion, native-path parity and visual/interaction contract is
[modpack inventory-parity.md](../../../better-content-modpack/docs/inventory-parity.md).
Use [local instructions](../AGENTS.md) for source/staging commands, and
[shared testing](../../../better-content-modpack/docs/testing.md) for runtime authorization.
Historical storage qualification manifests and archived implementations are not dependencies.

## Local source boundaries

- Native view selection targets `curios / better_backpack / 0` only with the existing twelve-slot
  schema and initialized root UUID; invalid context uses native Curios fallback. No carried/nested
  search, root repair, identity substitution or rebinding.
- `BackpackContainer`/screen/handlers retain 27+9 inventory and native storage authority.
  Fresh armour/offhand/Curios slots use Core extra-slot accounting and native synchronization.
- Genuine menu-local `TransientCraftingContainer(2,2)` and result machinery use a transient discovery
  descriptor, not a fake upgrade, saved matrix or `craftingInventory` NBT.
- Native EMI handler/messages use four-cell target metadata and equipment-source exclusions.
  Explicit installed crafting selection remains native independent 3×3; closing returns to 2×2.
- Personal ingredients survive native reconstruction and return through native close handling.
  Only added slots move in the 320×128 section centred below the native backpack frame; Core owns
  row/scroll calculations and receives reduced available GUI height.

Inspect native descriptor discovery, metadata, extra/upgrade groups, reconstruction/close/partial
output lifecycle and independent upgrade state. Reobfuscated inherited `slotsChanged` must map to
`m_6199_`; compilation/refmap success alone does not establish runtime mixin acceptance. If any
integration requires persisted fake upgrades or another storage engine, report the exact
incompatibility before packaging rather than substituting a hidden screen.

## Local scenario matrix

| Surface | Journal-specific observations |
|---|---|
| No bag/carried only/fallback | Twelve native Curios slots and one model where ready; ordinary vanilla fallback independently identified; persistent Record/Index/Favorites |
| Small/large equipped bag | Native contents/scrolling, distinct 27+9 area, lower equipment/model/personal grid centred, native upgrade tabs unobscured |
| Crafting | Actual native Polymorph choices/server output; personal EMI four-cell fit/rejection; explicit installed 3×3 and independent ingredients |
| Panels | Original Stats/Plan/stances/body/Mend/nutrition/aspects, Index/Favorites, tooltips and temporary EMI configuration restoration |
| Narrow/theme/reload | Concurrent panels at supported narrow sizes, explicit below-fit warning, mandatory dark essentials with `enabled=false`, cache/reload release without icon changes |
| Onboarding/foreign | Spectator→Survival→E and reopen; vanilla fallback; Creative/chest/table/machine/placed/nested bag keep native behavior |

Capture actual framebuffer dimensions/GUI scale; wide reference is 3440×1440/scale 3. Current
same-artifact native paths and human/API verdict separation follow the shared contract. No old
frame is a standing acceptance substitute. Do not claim affected-save migration or item recovery.

## Task handoff

During diagnosis keep useful images/logs and report first failure and process cleanup. At final
handoff delete worlds/saves/captures/candidates/evidence and idle builds/caches under
[generated-data.md](../../../better-content-modpack/docs/policies/generated-data.md), including
failed cases. There is no build-specific preservation or save-backup exemption.
