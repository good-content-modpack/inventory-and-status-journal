# Better Journal Inventory

Forge 1.20.1, minimum Forge 47.4.22 / Java 17; mod ID `better_journal_inventory`.
Source/staging gate: `./gradlew verifyFull stageRuntimeJar`.
Keep fixture commands/test-only worlds outside the production JAR.

Before any inventory GUI/compatibility change, read the sole shared
[native inventory parity contract](../../better-content-modpack/docs/inventory-parity.md).
Local details belong in [inventory acceptance](docs/inventory-acceptance.md), not a second
shared acceptance policy. Both native paths and same-artifact real visual/behavioral checks are mandatory.

Read [shared workspace policy](../../better-content-modpack/docs/policies/workspace.md)
and its linked testing/disposal policies. Docs-only changes use the shared document check
and `git diff --check`, not unrelated runtime builds.
