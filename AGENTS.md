# Better Journal Inventory

- Mod ID: `better_journal_inventory`; Forge 1.20.1, minimum Forge 47.4.22.
- Run `./gradlew verifyFull stageRuntimeJar` before committing or pushing.
- Keep fixture commands and test-only worlds outside the production JAR.
- Deploy and run pack suites only through the modpack's authorized release workflow.

## Inventory-path parity: mandatory acceptance

The Journal is one player-facing inventory backed by two native paths, not two independent
features. Every inventory GUI or compatibility change must be assessed and implemented for
**both**:

1. **No backpack:** native CuriosScreen/CuriosScreenV2 and their CuriosContainer variants,
   including the vanilla InventoryScreen/InventoryMenu fallback.
2. **Backpack equipped:** native Sophisticated Backpacks screen/menu with the combined
   equipment section and personal crafting component.

Share integration behavior where practical; do not assume matching artwork means shared menus,
crafting callbacks, output slots, or packet handling. Polymorph must use its native widget and
server selection authority on both paths, not a decorative replacement icon.

Before claiming an inventory change is complete, obtain and inspect real in-game screenshots of
**both no-backpack and equipped states from the same changed artifact**. Exercise the affected
native behavior in both (for Polymorph: an actual conflicting recipe, visible selector/choices,
and correct server output after selecting each choice). Retain artifact hashes, native screen/menu
identity, screenshots, and result evidence. Include fallback/variant coverage or explicitly mark
it unverified. Static tests, a client join, a mocked GUI, or equipped-only frames do not replace
this paired visual acceptance. Do not synthesize mouse movement/clicks; native API verification
and manual pointer verification are distinct and must be reported accurately.

If release/deployment/pack-test authorization is absent, perform local source validation and
report paired visual acceptance as **pending**, not passed. This requirement does not authorize
an unsolicited distribution, deployment, or pack suite. An equipped-only pass must never be
presented as a fix to the normal inventory.

Skipping either path or its visual verification is an **implementation and acceptance failure**,
not a completed fix. The owning assistant is accountable for this omission. User's explicit
acceptance rule: "You're a fucking failure if you don't."
