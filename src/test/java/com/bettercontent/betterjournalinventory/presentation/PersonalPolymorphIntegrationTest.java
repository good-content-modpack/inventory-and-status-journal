package com.bettercontent.betterjournalinventory.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class PersonalPolymorphIntegrationTest {
    private String source(String file) throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory", file + ".java"));
    }
    @Test void nativeWidgetTargetsOnlyPersonalOutputAndKeepsNativeInputAndSelection() throws Exception {
        String client = source("PolymorphJournalClient");
        assertTrue(client.contains("PolymorphApi.client().registerWidget"));
        assertTrue(client.contains("if (!NativeCombinedInventory.isCombined(screen)) return null"));
        assertTrue(client.contains("new PlayerRecipesWidget(screen, personal.getSlots().get(4))"));
        assertFalse(client.contains("findCraftingResultSlot"), "An upgrade may own an earlier result slot");
        assertFalse(client.contains("mouseClicked"));
        assertFalse(client.contains("sendToServer"));
        assertFalse(client.contains("new ResourceLocation"), "Use Polymorph's native artwork");
    }
    @Test void optionalClassesAreGuardedAndClientRegistrationIsPhysicalClientOnly() throws Exception {
        String setup = source("PolymorphClientSetup");
        assertTrue(setup.contains("value = Dist.CLIENT"));
        assertTrue(setup.contains("bus = Mod.EventBusSubscriber.Bus.MOD"));
        assertTrue(setup.contains("event.enqueueWork"));
        assertTrue(setup.contains("if (ModList.get().isLoaded(\"polymorph\")) PolymorphJournalClient.register()"));
        String component = source("PersonalCraftingComponent");
        assertTrue(component.contains("ModList.get().isLoaded(\"polymorph\")"));
        assertTrue(component.contains("getRecipeFor(RecipeType.CRAFTING, matrix, player.level())"));
        assertFalse(component.contains("com.illusivesoulworks"), "Isolate optional provider linkage");
    }
    @Test void nativePacketRecomputesServerResultThroughNativeMatchingAuthority() throws Exception {
        String component = source("PersonalCraftingComponent");
        assertTrue(component.contains("changed != matrix && changed != player.getInventory()"));
        assertTrue(component.contains("closed || player.level().isClientSide"));
        assertTrue(component.contains("PersonalPolymorphRecipes.getRecipe(menu, matrix, player)"));
        assertTrue(component.contains("result.setRecipeUsed"));
        assertTrue(component.contains("menu.broadcastChanges()"));
        String bridge = source("PersonalPolymorphRecipes");
        assertTrue(bridge.contains("RecipeSelection.getPlayerRecipe(menu, RecipeType.CRAFTING, matrix, player.level(), player)"));
        assertFalse(bridge.contains("assemble("));
        assertFalse(bridge.contains("setItem("));
    }
}
