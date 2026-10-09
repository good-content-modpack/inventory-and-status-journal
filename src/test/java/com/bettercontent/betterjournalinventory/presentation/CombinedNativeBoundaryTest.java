package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.CombinedInventoryLayout;
import org.junit.jupiter.api.Test;
import java.awt.Rectangle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CombinedNativeBoundaryTest {
    private static final Path MAIN = Path.of("src/main/java/com/bettercontent/betterjournalinventory");
    private static String source(String path) throws Exception { return Files.readString(MAIN.resolve(path)); }
    @Test void monitorGeometryReservesOriginalPanelsAndNativeUpgradeControls() {
        Rectangle center = new Rectangle(316, 8, 515, 464);
        for (int nativeWidth : List.of(176, 182, 230, 236)) {
            int left = CombinedInventoryLayout.nativeLeft(center, nativeWidth);
            int nativeHeight = 114 + 18 * ((CombinedInventoryLayout.nativeAvailableHeight(480) - 114) / 18);
            int top = CombinedInventoryLayout.nativeTop(480, nativeHeight);
            Rectangle equipment = CombinedInventoryLayout.equipment(CombinedInventoryLayout.equipmentLeft(left, nativeWidth), CombinedInventoryLayout.equipmentTop(top,nativeHeight));
            assertTrue(equipment.x >= center.x);
            assertEquals(left + nativeWidth / 2.0, equipment.x + equipment.width / 2.0);
            assertTrue(left + nativeWidth <= center.x + center.width);
            assertTrue(equipment.y >= 8);
            assertTrue(equipment.y + equipment.height <= 472);
            assertTrue(top + nativeHeight + 8 <= equipment.y);
        }
    }
    @Test void minimumNativeHeightKeepsEquipmentAndPersonalGridVisible() {
        assertEquals(132, CombinedInventoryLayout.nativeAvailableHeight(284));
        int top = CombinedInventoryLayout.nativeTop(284,132);
        Rectangle equipment = CombinedInventoryLayout.equipment(146,CombinedInventoryLayout.equipmentTop(top,132),284);
        assertEquals(128,equipment.height);
        assertTrue(equipment.y >= top+132+8);
        assertTrue(equipment.y+equipment.height <= 276);
        for(int i=0;i<17;i++) { var p=CombinedInventoryLayout.equipmentSlot(i); assertTrue(p.x>=0 && p.x+17<=320 && p.y>=0 && p.y+17<=128); }
        for(int i=0;i<5;i++) { var p=CombinedInventoryLayout.craftingSlot(i); assertTrue(p.x>=0 && p.x+17<=320 && p.y>=0 && p.y+17<=128); }
    }
    @Test void nativeScrollingHeightMustNotBePushedBelowViewport() {
        // Pinned Core uses 114 + 18 * floor((height - 114) / 18) when scrolling.
        for (int screenHeight : List.of(284, 360, 480, 720)) {
            int nativeHeight = 114 + 18 * ((CombinedInventoryLayout.nativeAvailableHeight(screenHeight) - 114) / 18);
            int top = CombinedInventoryLayout.nativeTop(screenHeight, nativeHeight);
            assertTrue(top >= 0);
            assertTrue(top + nativeHeight <= screenHeight, "native scrolling footer outside viewport at " + screenHeight);
            var equipment = CombinedInventoryLayout.equipment(454, CombinedInventoryLayout.equipmentTop(top,nativeHeight), screenHeight);
            assertTrue(equipment.y + equipment.height <= screenHeight);
        }
    }
    @Test void realFrameDecorationAndNativeOriginRegressions() throws Exception {
        assertEquals(434, CombinedInventoryLayout.nativeDecorationLeft(485, -43));
        int recordRight = CombinedInventoryLayout.nativeDecorationLeft(485, -43) - 8;
        assertEquals(426, recordRight);
        String panels = source("JournalClient.java");
        assertTrue(panels.contains("CombinedInventoryLayout.equipmentLeft(nativeScreen.getGuiLeft(), nativeScreen.getXSize())"));
        assertTrue(panels.contains("bounds.journal$nativeDecorationRight()"));
        assertFalse(panels.contains("right+=CombinedInventoryLayout.UPGRADE_RESERVE"));
        assertTrue(panels.contains("NativeScreenBounds.curiosDecorationLeft(nativeScreen)"));
        String bounds = source("NativeScreenBounds.java");
        assertTrue(bounds.contains("slot.isActive() && slot.x < 0"));
        assertFalse(bounds.contains("slot.x ="));
        assertFalse(bounds.contains("slot.y ="));
        String screen = source("mixin/NativeCombinedScreenMixin.java");
        assertTrue(screen.contains("index = 5, remap = true"));
        assertTrue(screen.contains("index = 6, remap = true"));
        assertTrue(screen.contains("combined() == null ? centered : leftPos"));
        assertTrue(screen.contains("combined() == null ? centered : topPos"));
        assertFalse(screen.contains("drawInventoryBg("));
        assertTrue(screen.contains("\"updateUpgradeSlotsPositions\""));
    }
    @Test void nativeCuriosBookUsesNativeVisibilityWithoutChangingGlobalEmiAction() throws Exception {
        String bridge = source("mixin/NativeCuriosRecipeBookMixin.java");
        assertTrue(bridge.contains("CuriosScreenV2"));
        String scope = source("NativeCuriosRecipeBook.java");
        assertTrue(scope.contains("player.isCreative() || player.isSpectator()"));
        assertTrue(scope.contains("slots.getSlots() == 1"));
        assertTrue(scope.contains("button.getX() == nativeScreen.getGuiLeft() + 104"));
        assertTrue(scope.contains("button.visible = true"));
        assertFalse(scope.contains("new ImageButton"));
        assertTrue(source("JournalClient.java").contains("priority=EventPriority.LOWEST"));
        assertTrue(bridge.contains("NativeCuriosRecipeBook.personalScope()"));
        assertTrue(bridge.contains("journal$setVisible(!book.isVisible())"));
        assertTrue(bridge.contains("else book.toggleVisibility()"));
        assertFalse(bridge.contains("EmiConfig"));
        assertFalse(bridge.contains("sendToServer"));
        assertFalse(bridge.contains("new RecipeBookComponent"));
        assertTrue(source("mixin/NativeRecipeBookVisibilityAccess.java").contains("@Invoker(\"setVisible\")"));
    }
    @Test void modalNativeBookStillDrawsOriginalExteriorPanels() throws Exception {
        String panels = source("JournalClient.java");
        String post = panels.substring(panels.indexOf("public static void render(ScreenEvent.Render.Post"), panels.indexOf("public static void renderPersistentPanels"));
        assertTrue(post.contains("renderPersistentPanels(event.getScreen(), event.getGuiGraphics())"));
        assertTrue(panels.contains("frame.panels.drawn()"));
        assertTrue(source("mixin/JournalPanelRenderMixin.java").contains("JournalClient.renderPersistentPanels"));
        assertFalse(post.contains("renderItem("));
    }
    @Test void equipmentBackgroundLeavesNativeUpgradeSlotGutterClear() {
        int left=485, top=8, nativeHeight=312;
        var equipment = CombinedInventoryLayout.equipment(CombinedInventoryLayout.equipmentLeft(left,176),CombinedInventoryLayout.equipmentTop(top,nativeHeight));
        var nativeUpgrade=new Rectangle(left-26,top,26,nativeHeight);
        assertFalse(equipment.intersects(nativeUpgrade));
        assertEquals(left+88,equipment.x+equipment.width/2);
    }
    @Test void nativePlayerPositioningExcludesAppendedEquipmentWithoutChangingMenuCount() throws Exception {
        for (int storage : List.of(27, 120, 216)) {
            int actualMenuInventorySize = storage + 36 + 17;
            int screenOnlySize = CombinedInventoryLayout.playerLayoutInventorySize(actualMenuInventorySize, 17);
            assertEquals(storage, screenOnlySize - 36);
            assertEquals(storage + 27, screenOnlySize - 36 + 27); // native hotbar slot zero
            assertEquals(actualMenuInventorySize, screenOnlySize + 17); // menu accounting unchanged
        }
        assertEquals(156, CombinedInventoryLayout.playerLayoutInventorySize(156, 0));
        String screen = source("mixin/NativeCombinedScreenMixin.java");
        assertTrue(screen.contains("@Redirect(method = \"updatePlayerSlotsPositions\""));
        assertTrue(screen.contains("require = 2"));
        assertFalse(source("mixin/NativeCombinedCoreMenuMixin.java").contains("playerLayoutInventorySize"));
    }
    @Test void openTargetsOnlyStandardEquippedSlotAndExistingIdentity() throws Exception {
        String opening = source("NativeInventoryOpening.java");
        assertTrue(opening.contains("new BackpackOpenMessage(0, \"better_backpack\", \"curios\")"));
        assertTrue(opening.contains("getContentsUuid().isPresent()"));
        assertTrue(opening.contains("getCarried().isEmpty()"));
        assertFalse(opening.contains("new BackpackOpenMessage()"));
        assertFalse(opening.contains("setNewScreen"));
        String scope = source("NativeCombinedScope.java");
        assertTrue(scope.contains("wasOpenFromInventory"));
        assertTrue(scope.contains("better_backpack"));
    }
    @Test void personalGridIsTransientAndUsesNativeCraftingLifecycle() throws Exception {
        String component = source("PersonalCraftingComponent.java");
        assertTrue(component.contains("new TransientCraftingContainer(menu, 2, 2)"));
        assertTrue(component.contains("new ResultContainer()"));
        assertTrue(component.contains("new ResultSlot(player, matrix, result"));
        assertTrue(component.contains("getRecipeFor(RecipeType.CRAFTING"));
        assertTrue(component.contains("output.onTake(player, stack)"));
        assertTrue(component.contains("placeItemBackInInventory"));
        assertTrue(component.contains("ItemStack.EMPTY"));
        for (String forbidden : List.of("CraftingUpgradeWrapper", "craftingInventory", "serializeNBT", "saveInventory", "getOrCreateTag", "setContentsUuid", "sendToServer"))
            assertFalse(component.contains(forbidden), forbidden);
    }
    @Test void nativeMenusAreAugmentedNotReplacedOrAliased() throws Exception {
        String core = source("mixin/NativeCombinedCoreMenuMixin.java");
        assertTrue(core.contains("refreshAllSlots"));
        assertTrue(core.contains("extraSlotsSize = 0"));
        assertTrue(core.contains("upgradeContainers.put(PersonalCraftingComponent.DESCRIPTOR_ID"));
        assertTrue(core.contains("@Inject(method = \"setOpenTabId\""));
        assertTrue(core.contains("journal$explicitCraftingTab = -1"));
        assertTrue(core.contains("getOpenContainer()"));
        assertFalse(core.contains("descriptor.isOpen()"));
        assertTrue(core.contains("journal$personal.close()"));
        assertTrue(core.contains("journal$openedUuid::equals"));
        String equipment = source("NativeEquipmentSchema.java");
        assertTrue(equipment.contains("new InventoryMenu("));
        assertTrue(equipment.contains("factory.slots.clear()"));
        assertTrue(equipment.contains("new CurioSlot("));
        assertFalse(equipment.contains("player.inventoryMenu"));
        for (String file : List.of("mixin/NativeCombinedCoreMenuMixin.java", "mixin/NativeCombinedBackpackMenuMixin.java", "mixin/PersonalCraftingSourceMetadataMixin.java")) {
            String text = source(file);
            for (String forbidden : List.of("@Overwrite", "void clicked(", "ItemStack quickMoveStack(", "moveItemStackTo(", "registerMessage(", "SimpleChannel", "getOrCreateTag"))
                assertFalse(text.contains(forbidden), file + ": " + forbidden);
        }
    }
    @Test void nativeEmiHandlerAndProtocolRetainedWithFourCellMetadata() throws Exception {
        String emi = source("mixin/PersonalCraftingEmiMixin.java");
        assertTrue(emi.contains("EmiGridMenuInfo.class"));
        assertTrue(emi.contains("!access.equipmentSlots().contains(slot)"));
        assertTrue(emi.contains("!PersonalCraftingMetadata.fits(recipe)"));
        assertTrue(emi.contains("recipeType == RecipeType.CRAFTING"));
        String server = source("mixin/PersonalCraftingSourceMetadataMixin.java");
        assertTrue(server.contains("stacks.size() != 4"));
        assertTrue(server.contains("!crafting.equals(expected)"));
        assertTrue(server.contains("canCraftInDimensions(2, 2)"));
        assertTrue(server.contains("if (type != RecipeType.CRAFTING ||"));
        assertTrue(server.contains(".orElse(true)")); // native EMI virtual recipe ids
        assertFalse(server.contains("setStackInSlot"));
        String plugin = source("JournalEmiPlugin.java");
        assertFalse(plugin.contains("addRecipeHandler"));
        assertFalse(plugin.contains("craft("));
    }
    @Test void fourCellAdapterDoesNotMixinIntoEmiInternalFillerOrRegisterHandler() throws Exception {
        String adapter = source("mixin/PersonalCraftingGridMetadataMixin.java");
        assertTrue(adapter.contains("@Mixin(value = EmiGridMenuInfo.class"));
        assertTrue(adapter.contains("@ModifyArg(method = \"craft\""));
        assertTrue(adapter.contains("new PersonalRecipeGrid(recipe, PersonalCraftingMetadata.inputs(recipe))"));
        assertFalse(adapter.contains("@Redirect"));
        assertFalse(adapter.contains("@Mixin(value = EmiRecipeFiller"));
        String metadata = source("PersonalRecipeGrid.java");
        assertTrue(metadata.contains("implements EmiRecipe"));
        assertFalse(metadata.contains("EmiRecipeHandler"));
        assertFalse(metadata.contains("EmiPlayerInventory"));
        assertFalse(metadata.contains("register("));
    }
    @Test void invalidPersonalMetadataStopsBeforeNativeFillAndResultClick() throws Exception {
        String guard = source("mixin/PersonalCraftingTransferMetadataMixin.java");
        assertTrue(guard.contains("EmiTransferRecipeMessage.class"));
        assertTrue(guard.contains("method = \"handleMessage\", at = @At(\"HEAD\")"));
        assertTrue(guard.contains("!= RecipeType.CRAFTING"));
        assertTrue(guard.contains("message.stacks().size() != 4"));
        assertTrue(guard.contains("!message.crafting().equals(inputs)"));
        assertTrue(guard.contains("message.output() != resultIndex"));
        assertTrue(guard.contains("ci.cancel()"));
        for (String forbidden : List.of(".clicked(", "registerMessage", "encode(", "decode(", "SimpleChannel", "LOGGER", "eventLog"))
            assertFalse(guard.contains(forbidden), forbidden);
    }
    @Test void backgroundPrecedesNativeSlotsAndExpandedHitAreaIsNotOutside() throws Exception {
        String screen = source("mixin/NativeCombinedScreenMixin.java");
        assertTrue(screen.contains("method = \"renderBg\""));
        assertTrue(screen.contains("method = \"hasClickedOutside\""));
        assertTrue(screen.contains("ci.setReturnValue(false)"));
        assertFalse(screen.contains("mouseClicked("));
        assertFalse(screen.contains("renderItem("));
        assertTrue(screen.contains("updateExtraSlotsPositions"));
    }
}
