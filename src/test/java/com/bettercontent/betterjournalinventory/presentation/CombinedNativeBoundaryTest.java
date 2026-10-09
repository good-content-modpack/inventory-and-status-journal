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
            int top = CombinedInventoryLayout.nativeTop(480, 438);
            Rectangle equipment = CombinedInventoryLayout.equipment(left, top);
            assertTrue(equipment.x >= center.x);
            assertTrue(left + nativeWidth + CombinedInventoryLayout.UPGRADE_RESERVE <= center.x + center.width);
            assertTrue(equipment.y >= 8);
            assertTrue(equipment.y + equipment.height <= 472);
            assertTrue(top + 438 <= 472);
        }
    }
    @Test void minimumNativeHeightKeepsEquipmentAndPersonalGridVisible() {
        int top = CombinedInventoryLayout.nativeTop(240, 222);
        Rectangle equipment = CombinedInventoryLayout.equipment(146, top, 240);
        assertEquals(220, equipment.height);
        assertTrue(equipment.y >= 8);
        assertTrue(equipment.y + equipment.height <= 232);
        assertTrue(top + 194 + 17 <= equipment.y + equipment.height);
        assertTrue(top + 222 <= 232);
    }
    @Test void nativeScrollingHeightMustNotBePushedBelowViewport() {
        // Pinned Core uses 114 + 18 * floor((height - 114) / 18) when scrolling.
        for (int screenHeight : List.of(240, 480)) {
            int nativeHeight = 114 + 18 * ((screenHeight - 114) / 18);
            int top = CombinedInventoryLayout.nativeTop(screenHeight, nativeHeight);
            assertTrue(top >= 0);
            assertTrue(top + nativeHeight <= screenHeight, "native scrolling footer outside viewport at " + screenHeight);
            var equipment = CombinedInventoryLayout.equipment(454, top, screenHeight);
            assertTrue(equipment.y + equipment.height <= screenHeight);
        }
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
