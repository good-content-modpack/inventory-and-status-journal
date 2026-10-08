package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Ownership/source guards only. Four real client/server rows provide behavioral evidence. */
class ForeignCraftingEmiTest {
    private static String main(String name) throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/"+name+".java"));
    }
    @Test void ownedHandlerExtendsRealSourcesWithoutReplacingNativeTargetsOrDefaultCraft() throws Exception {
        String s=main("ForeignCraftingEmiHandler");
        assertTrue(s.contains("extends CraftingRecipeHandler"));
        assertTrue(s.contains("super.supportsRecipe(recipe)"));
        assertTrue(s.contains("List<Slot> nativeSources=super.getInputSources(menu)"));
        assertTrue(s.contains("if(!eligible(menu))return nativeSources"));
        assertTrue(s.contains("new ArrayList<>(nativeSources)"));
        assertTrue(s.contains("sources.add(menu.slots.get(start+offset))"));
        assertFalse(s.contains("boolean craft("));
        assertFalse(s.contains("getCraftingSlots("));
        assertFalse(s.contains("getOutputSlot("));
        assertFalse(s.contains("canCraft("));
        assertFalse(s.contains("noteStorageIntent"));
        assertFalse(s.contains("storagePage("));
        assertFalse(s.contains("storageSlotVisible("));
        assertFalse(s.contains("new Slot("));
    }
    @Test void fullSourcesRequireLiveOwnerAndCompleteServerDescriptorBackedPhysicalRange() throws Exception {
        String s=main("ForeignCraftingEmiHandler");
        for(String required:new String[]{"!mc.isSameThread()","!ForeignCraftingEmiPromotion.apiReady()",
            "GameType.SURVIVAL","mc.player.isCreative()","mc.player.isSpectator()",
            "menu.getClass()!=CraftingMenu.class","menu.getType()!=MenuType.CRAFTING",
            "mc.player.containerMenu!=menu","StorageTransfers.owner(menu)!=mc.player",
            "StorageClientNetwork.bindingPending(menu.containerId)","start!=46","first!=27",
            "count!=binding.capacity()-first","(long)start+count!=menu.slots.size()",
            "PortableStorageAccess.resolve(mc.player,binding)","slot instanceof JournalBagSlot",
            "slot.container instanceof JournalBagContainer bag","slot.index!=id","!ids.add(slot.index)",
            "slot.getSlotIndex()!=first+offset","!binding.equals(bag.binding())","!bag.stillValid(mc.player)",
            "!slot.isActive()","StorageTransfers.bagIndex(menu,mc.player,id)!=first+offset"})assertTrue(s.contains(required),required);
    }
    @Test void promotionIsPinnedReloadBoundAndMovesOnlyTheFreshPubliclyRegisteredOwnHandler() throws Exception {
        String s=main("ForeignCraftingEmiPromotion");
        assertTrue(s.contains("PINNED_VERSION=\"1.1.24+1.20.1+forge\""));
        assertTrue(s.contains("if(!mc.isSameThread())return false"));
        assertTrue(s.contains("if(!EmiReloadManager.isLoaded())"));
        assertTrue(s.contains("handlers.getClass()!=ArrayList.class"));
        assertTrue(s.contains("entry==own"));
        assertTrue(s.contains("entry.getClass()==CraftingRecipeHandler.class"));
        assertTrue(s.contains("ownCount!=1 || nativeCount!=1"));
        assertTrue(s.contains("registered!=own || EmiRecipeFiller.getAllHandlers(context)!=handlers"));
        assertTrue(s.contains("handlers.remove(ownIndex)"));
        assertTrue(s.contains("handlers.add(0,own)"));
        assertFalse(s.contains("handlers.clear("));
        assertFalse(s.contains("EmiRecipeFiller.handlers"));
        assertFalse(s.contains("extraHandlers"));
        assertTrue(s.contains("catch(RuntimeException ignored)"));
        assertFalse(s.contains("LOGGER"));
        String plugin=main("JournalEmiPlugin");
        assertTrue(plugin.contains("registry.addRecipeHandler(net.minecraft.world.inventory.MenuType.CRAFTING,foreign)"));
        assertTrue(plugin.contains("ForeignCraftingEmiPromotion.registered(foreign)"));
        for(String text:new String[]{s,main("ForeignCraftingEmiHandler"),plugin}) {
            assertFalse(text.contains("@Mixin"));assertFalse(text.contains("getDeclared"));assertFalse(text.contains("setAccessible"));
            assertFalse(text.contains("new FillRecipeC2SPacket"));assertFalse(text.contains("speakTheGoodWord"));
        }
    }
    @Test void promotionOccursAtLifecycleNotRecipeQueriesAndDiagnosticsRetainNoContents() throws Exception {
        String s=main("StorageClientNetwork");
        assertTrue(s.contains("ForeignCraftingEmiPromotion.promote(container)"));
        assertTrue(s.contains("public static boolean bindingPending(int menuId)"));
        assertTrue(s.contains("public static long emiIntentSequence()"));
        assertTrue(s.contains("emiIntentSequence++;emiIntentMenu=menuId"));
        assertFalse(main("ForeignCraftingEmiHandler").contains(".promote("));
        assertFalse(main("ForeignCraftingEmiHandler").contains("noteEmiPacketIntent("));
    }
    @Test void wholeClientFixtureCannotResizeTheOsWindowOrAdjustGuiScale() throws Exception {
        String s=Files.readString(Path.of("src/testSupport/java/com/bettercontent/journaltestsupport/JournalContractClient.java"));
        for(String forbidden:new String[]{"glfwSetWindowSize","setGuiScale","guiScale().set","guiScale().","case \"resize\"","\"recipe_fill\", \"resize\"","geometry_wide","geometry_compact"})
            assertFalse(s.contains(forbidden),forbidden);
        int start=s.indexOf("private static final Set<String> ACTIONS");
        assertFalse(s.substring(start,s.indexOf(";",start)).contains("\"resize\""));
    }
    @Test void fourForeignClientActionsExerciseRealOverlayNativeFillAndNaturalAuthoritativeReveal() throws Exception {
        String s=Files.readString(Path.of("src/testSupport/java/com/bettercontent/journaltestsupport/JournalContractClient.java"));
        for(String action:new String[]{"foreign_emi_fill","foreign_emi_refill","foreign_emi_background","foreign_emi_failed_fill"})assertTrue(s.contains("\""+action+"\""));
        int start=s.indexOf("private static final class ForeignEmi");
        int end=s.indexOf("private static AbstractContainerScreen<?> currentStorageScreen",start);
        String fixture=s.substring(start,end);
        assertTrue(fixture.contains("EmiApi.displayRecipe(recipe)"));
        assertTrue(fixture.contains("actual.old!=screen"));
        assertTrue(fixture.contains("EmiRecipeFiller.getFirstValidHandler(recipe,context)"));
        assertTrue(fixture.contains("owned.getInputSources(menu).contains(menu.slots.get(sourceSlot))"));
        assertTrue(fixture.contains("if(!mode.equals(\"background\"))fillResult=EmiRecipeFiller.performFill"));
        assertTrue(fixture.contains("sequenceAfter!=sequenceBefore+1"));
        assertTrue(fixture.contains("StorageClientNetwork.emiIntentMenu()!=menu.containerId"));
        assertTrue(fixture.contains("if(pendingIntent)throw"));
        assertTrue(fixture.contains("cell.get(\"count\").getAsInt()<=before"));
        assertTrue(fixture.contains("storagePage(screen)!=initialPage"));
        assertTrue(fixture.contains("Boolean.FALSE.equals(fillResult)"));
        for(String forbidden:new String[]{"glfwSetWindowSize","setGuiScale",".resize(",".setScreen(",".setItem(",".noteStorageIntent(",".clearStorageIntent(",".promote(","new FillRecipeC2SPacket"})assertFalse(fixture.contains(forbidden),forbidden);
        for(String field:new String[]{"pending_before","pending_query","pending_after","pending_final","backing_identity","on_server","fill_result","source_covered","initial_page","final_page","destination_presented"})assertTrue(fixture.contains("\""+field+"\""),field);
        assertTrue(s.contains("if(p.foreignEmi!=null)p.foreignEmi.verifyPost(mc)"));
        assertTrue(s.contains("response.add(\"foreign_emi\",p.foreignEmi.observation(mc))"));
    }
}
