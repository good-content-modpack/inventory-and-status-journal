# Journal UI color index

**Good Content GUI pass:** Production ARGB roles are now owned by `hud-notification-library/src/main/java/com/goodcontent/hudnotifications/BetterUiTheme.java`; `JournalPalette` exposes the same Journal API. The current FancyMenu title is a dark GOOD CONTENT backdrop with live buttons and Field Notes, and both general menu fills use `#0D1513`. Journal-Inventory supplies the matching button/slot/storage sheets and arrow; both texture transforms preserve authored chrome swatches. Discovery Guides draws its Field Notes, loading lessons and card reader using the shared roles; GUI art derivatives are separate from item sprites. Keep the native connect, receiving-level and level-loading screens out of FancyMenu’s `customizablemenus.txt`. Blacklisting the universal layout alone still lets FancyMenu replace the status text, bypassing the draw call that presents the joining lesson. Test a direct connection, not just the lesson reader: the caption and artwork must be visible alongside the live controls. The measurements below describe the **pre-restyle baseline**, not the current assets.

**Where the cream was:** the pack's `Journal-Inventory` resource pack contains baked parchment pixels, independent of `JournalPalette`. The source mod's `PAPER` is actually `#0D1513` (dark green). Changing `PAPER` won't recolor those PNGs. Whether a particular pixel reaches the screen depends on the screen, draw path, mask and active client resources.

Static audit: `inventory-and-status-journal` at `8934777`, adjacent `good-content-modpack` checkout at `63b35ab4`. Scope: this mod's runtime Java, resources, test-only color references and the pack's named journal skin; not a census of every third-party mod's art. Completeness check: enumerated 46 production Java files, 7 main resources, 19 test Java files and the separate review source set. Cross-checked packed/decimal colors, tint calls, styled text, draw arguments, texture transforms, external widget construction and resource files. No additional journal-owned runtime swatch source found. The staged `mods/inventory-and-status-journal-0.1.0.jar` records source commit `8934777`; every file entry in the local reobfuscated JAR (including all 63 classes) matches the staged entry byte-for-byte. The sole extra staged file is `META-INF/better-content-source.properties`. No running client was inspected.

**Title framing:** `good_content_journal_cover` is the pack-owned FancyMenu backdrop. At 1920×1080 it uses `journal-title.png` and the original cover transform. Below 1.4:1, `TitleJournalLayout` uses `journal-title-narrow.png`, a 1152×900 crop starting at x=212 of the original, to keep the wordmark visible on 5:4 and 4:3 screens. Above 1.85:1 it switches to `journal-title-wide.png`: the full 3440×1440 composition sits inside a 32:9 plate with extra scenery at the sides. `TitleCoverFrame` maps the live controls onto the same right page when the window resizes. The Field Note remains a separate live panel.

## Main menu and other menus (pack-level sources)

- **Title artwork:** `good-content-modpack/config/fancymenu/customization/title_screen_layout.txt:15–19` selects `config/fancymenu/assets/journal-title.png`. The 1440×900 image itself contains 503,245 pixels of `#F6EAD1` and 270,084 of `#EEE1C1`. `MenuJournalChrome.java:22–26` darkens the existing artwork with a translucent overlay, not an opaque palette background.
- **General menu background:** `good-content-modpack/config/fancymenu/customization/universal_layout.txt:3–19` sets a solid `#EDE0C1` on the enabled universal layout, with `pause_screen` blacklisted. `select_world_screen_layout.txt:15–18` in the same directory sets the same cream independently for world selection. Neither reads `JournalPalette`.
- **Vanilla-style menu buttons:** the pack's `minecraft/textures/gui/widgets.png` button strip (x=0–199, y=46–105) contains tan `#9D8156` and cream `#F7E9CA`. The container texture mask is not applied to `TitleScreen`. FancyMenu's `in_editor_color` fields are not menu background definitions.

## Baked colors (not controlled by a Java constant)

The mod's own `src/main/resources/assets/status_journal/textures/slot/backpack_slot.png` is its only shipped PNG: all 58 nontransparent pixels have RGB `#555555`.

The **separate pack** is selected in `good-content-modpack/options.txt:45` (`file/Journal-Inventory`); check the actual client's resource selection/order when tracing a screenshot. All paths below are relative to `good-content-modpack/resourcepacks/Journal-Inventory/assets/`. Samples are decoded RGB values among nontransparent source pixels, **before** runtime masking/tinting.

| PNG | Evidence in the image | When its colors can survive |
|---|---|---|
| `minecraft/textures/gui/container/inventory.png` | 10,850 pixels `#F7EBCF`; 11,946 `#B79E70` | Only a rectangle is remapped on owned inventory screens; crafting arrow and art outside it are excluded. |
| `minecraft/textures/gui/widgets.png` | 6,704 pixels `#9D8156` | Only the button strip is masked on owned screens. Title/pause aren't container screens. |
| `emi/textures/gui/buttons.png` | 1,451 pixels `#E8DDC6`; also `#B7AB95` | No owned-screen mask for this sheet. |
| `sophisticatedcore/textures/gui/gui_controls.png` | 32,430 pixels `#C9BFAA`; also `#DCD2BD` | Owned-screen mask covers specific regions only; other containers use the optional neutral-only transform. |
| `sophisticatedcore/textures/gui/slots_background.png` | `#B5AC97`, `#887E69`, `#DCD2BD` | Whole sheet is maskable on owned screens, **not** necessarily on the storage screen itself. |
| `sophisticatedcore/textures/gui/storage_background_9.png`, `storage_background_9_wider.png`, `storage_background_12.png`, `storage_background_12_wider.png` (same directory) | Most common RGB in each is `#C9BFAA` | Same distinction as slots. `#C9BFAA` has channel spread 31, above the optional neutral cutoff (20.4), so passes through that transform unchanged. |
| `minecraft/textures/gui/options_background.png` | Green: mostly `#526947` | Not in the owned mask; dirt/list mixins multiply the incoming texture color, not replace it. |

### The crafting-arrow backing, specifically

`presentation/InventoryBackgroundMasks.java:20` excludes **the entire 22×20 rectangle** at texture coordinates `(134,24)` in `minecraft:textures/gui/container/inventory.png`, not just the arrow shape. In the pack PNG this crop has **313 opaque cream pixels `#F7EBCF`, 108 tan `#B79E70`, and 19 brown `#917953`**. There are no transparent pixels in it. Even when the mandatory transform is working, it returns the backing unchanged. `PersistentJournalPanelsTest.java:112` explicitly expects a parchment pixel at `(140,30)` in that hole to survive.

This is a pixel-for-pixel match to the backing in both saved Build 92 captures under `~/publication-exports/good-content/`: `build-92-survival-journal-scale-2.png` at `(1052,422)` (2×), and `build-92-survival-journal.png` at `(1098,363)` (3×). Comparison used decoded ARGB across the *whole crop* at integer scale, not just a sampled cream swatch. This identifies the artwork in those captures; it is not a claim that every later client uses that pack or that every cream control comes from this sheet.

## Runtime definitions and transformations

Java locations below are relative to `src/main/java/com/goodcontent/statusjournal/`. Hex RGB below omits the opaque `FF` alpha unless indicated.

| Location | Colors it actually defines or selects |
|---|---|
| `JournalPalette.java:5–14` | `BACKGROUND #0D1513`, `SURFACE #1D2A24`, `TEXT #E9F4EB`, `EMERALD #38D996`, `LIME #A9DF6B`, `TANGERINE #FF9748`, `AMBER #EFC36A`, `ULTRAVIOLET #AB8AFF`, `SAPPHIRE #739DFF`, `ORCHID #EA7CCB`. |
| `JournalPalette.java:17–26,30–41` | `BORDER=SAPPHIRE`, `HEADING=ORCHID`, `SELECTION=ULTRAVIOLET`, `PROGRESS=EMERALD`, `WARNING=TANGERINE`. `MUTED_TEXT` mixes surface toward text (70%); `SELECTED_SURFACE` toward selection (25%); `HOVER_SURFACE` toward orchid (18%). `BUTTON_OVERLAY` is surface with alpha `CC`; `ARTWORK_OVERLAY` is background with alpha `59`. Both let underlying art contribute color. |
| `JournalClient.java:55–56` | Historical aliases, **not** a second palette: `INK=TEXT`, `MUTED=MUTED_TEXT`, `PAPER=BACKGROUND`, `RULE=BORDER`, `FIELD=SURFACE`, `GREEN=BUTTON_OVERLAY`. |
| `JournalClient.java:470–488` | Attribute chips take RPG progression's `ClientStatDef.getColor()`, lighten RGB toward white if weighted brightness <185, then force opaque. Upstream default definitions: `per-life-rpg-stats/src/main/resources/data/per_life_rpg_stats/stats/{power,motion,endurance,renewal,control}.json`, field `color`. |
| `JournalClient.java:57,491–513` | Nutrition stripes/bars force opaque `group.color()`. Auto-Fading Survival HUD's `DietPresentation.java:33–36` forwards **Diet's active suite group RGB**, not `AspectIdentity.color`; default group colors are in `diet-nutrition-and-metabolism/src/main/resources/data/diet/diet/groups/*.json`. The separate aspect icons use `nutrition_and_metabolism:textures/gui/aspect_badges.png`. Neither takes its hue from the journal palette. |
| `presentation/InventoryBackgroundMasks.java:8–32` | Mandatory path: only known 256×256 sheets and declared rectangles. Includes vanilla widgets/inventory/recipe book, Curios inventory and inventory_revamp, Sophisticated Core controls/slots/storage sheets. Nontransparent masked pixels map by luminance to border (> .95), background (< .12), surface (remaining < .65), otherwise background. Outside the mask: original pixel. |
| `presentation/NeutralGuiTheme.java:7–27` | Other eligible containers: near-neutral nontransparent pixels only. Interpolates background → border → surface → background → text at luminances 0/.25/.50/.78/1; preserves alpha. Channel spread >8% passes unchanged, including many parchment shades. |
| `presentation/ContainerThemeContext.java:13–31` | Labels: near-neutral → muted text or text, with incoming alpha. Colored labels, tooltips and slot overlays keep native colors; nonmandatory path also skips widgets and labels outside container bounds. |
| `mixin/JournalDirtBackgroundMixin.java:11–13`, `mixin/JournalListBackgroundMixin.java:11–18` | Literal RGB multipliers outside palette: `(1,1,1)` on dirt, `(.65,.65,.65)` and `(.75,.75,.75)` on list passes. Keep incoming alpha and texture hue. |

**Which path runs:** `JournalClient.java:116–117` owns vanilla inventory and Curios screens, not all container screens. `mixin/JournalContainerRenderMixin.java:15–17` enters `ContainerThemeContext`; `JournalPresentationConfig.java:12` defaults the optional path on. `mixin/JournalGuiTextureMixin.java:17–35` hooks specific blit/string overloads and brackets tooltips. `presentation/GuiTextureThemeCache.java:35–69` reads the winning resource from the client manager and substitutes a generated texture, not an edited PNG. Ineligible paths, metadata, unsupported sizes/sheets, failed reads, and draws outside an active context can retain the original. This is not a global post-processing pass.

## Draw-site lookup (consumers, not new definitions)

| Visible element | First source location to inspect |
|---|---|
| Record/index frame, action buttons, search/favorites, panel chrome | `JournalClient.java:72–75,167–170,239,291–296,305–368,399–400` |
| Health/mend, nutrition, XP, attributes | `JournalClient.java:409–440,468–512` (distinguish heading/track from semantic chip/fill) |
| Effects list and icons | `JournalEffects.java:55–96`: panel/text use aliases; effect extensions may draw text/icons themselves; fallback icon uses native mob effect sprite. |
| EMI search text and native content | `EmiJournalBounds.java:52–54,104,160,194`: native EMI drawing; saves prior edit-box text color, applies `INK`, restores prior color. `mixin/EditBoxStyleAccessor.java:12–13` reads it. Item art is not a journal fill. |
| Native controls attached by the journal (no local RGB) | `BetterPartyJournalClient.java:19–39` attaches Better Party's `PartyInventoryButton` on compatible Curios screens. `PolymorphJournalClient.java:10–17` supplies Polymorph's `PlayerRecipesWidget` at the crafting result slot. Their own art is distinct from the baking of the arrow backing. `NativeCuriosRecipeBook.java:17–27` hides the native book button; it doesn't repaint it. |
| Title artwork / pause buttons and heading | `MenuJournalChrome.java:19–50`: translucent overlay; only ordinary visible pause buttons get replacement chrome. `mixin/JournalButtonTextMixin.java` handles duplicate native labels, not palette selection. |
| Create World tab strip / tabs | `mixin/CreateWorldTabBarMixin.java:27–28`, `mixin/CreateWorldTabButtonMixin.java:23–30`: background, border, selected/hover surface, selection and text. |
| Tooltip backgrounds, native item/slot art and labels | Native/other-mod renderers. See tooltip guards in `mixin/JournalGuiTextureMixin.java:32–35` and the exclusions above; journal tooltip call sites include `JournalClient.java:197–217,237–242,517–543` and `JournalEffects.java:105–125`. |

**Test-only:** under `src/test/java/com/goodcontent/statusjournal/presentation/`, `JournalPaletteTest.java` pins palette RGB, aliases, contrast and mask/alpha expectations; `NeutralGuiThemeTest.java` pins stops and pixel fixtures; `PersistentJournalPanelsTest.java:107–116` uses a synthetic parchment pixel. These are not shipped color sources. `OriginalJournalPanelsTest.java` fingerprints `readableBadgeColor`; it does not supply a runtime RGB. No second palette in `src/journalReview`.

**To trace a report:** identify screen and element first. For a cream EMI button or storage panel, inspect the matching PNG and the active transform before changing `JournalPalette`; for a small attribute chip or nutrition bar, inspect the provider color instead. A screenshot with the screen name and resource-pack order can distinguish these from a record panel fill.
