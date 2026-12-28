package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class PersonalPolymorphIntegrationTest {
    private String source(String file) throws Exception {
        return Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal", file + ".java"));
    }
    @Test void nativeWidgetDoesNotClaimSeparateBackpackScreen() throws Exception {
        String client = source("PolymorphJournalClient");
        assertTrue(client.contains("PolymorphApi.client().registerWidget"));
        assertFalse(client.contains("NativeCombinedInventory"));
        assertFalse(client.contains("personalCrafting"));
        assertFalse(client.contains("BackpackScreen"));
        assertFalse(client.contains("findCraftingResultSlot"), "An upgrade may own an earlier result slot");
        assertFalse(client.contains("mouseClicked"));
        assertFalse(client.contains("sendToServer"));
        assertFalse(client.contains("new ResourceLocation"), "Use Polymorph's native artwork");
    }
    @Test void noBackpackCuriosVariantsAndVanillaFallbackUseTheirNativeResult() throws Exception {
        String client = source("PolymorphJournalClient");
        assertTrue(client.contains("screen.getMenu() instanceof net.minecraft.world.inventory.InventoryMenu"));
        assertTrue(client.contains("screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen"));
        assertTrue(client.contains("screen instanceof top.theillusivec4.curios.client.gui.CuriosScreen"));
        assertTrue(client.contains("screen instanceof top.theillusivec4.curios.client.gui.CuriosScreenV2"));
        assertTrue(client.contains("new PlayerRecipesWidget(screen, screen.getMenu().getSlot(0))"));
        assertTrue(client.contains("return null;"), "Foreign screens retain native provider behavior");
    }
    @Test void bothCuriosNativeLookupsFeedPolymorphWithoutReplacingCraftingOrPackets() throws Exception {
        String hook = source("mixin/NativeCuriosPolymorphMixin");
        assertTrue(hook.contains("{CuriosContainer.class, CuriosContainerV2.class}"));
        assertTrue(hook.contains("{\"slotsChanged\", \"m_6199_\"}"));
        assertTrue(hook.contains("RecipeManager;getRecipeFor"));
        assertTrue(hook.contains("require = 1"));
        assertTrue(hook.contains("if (!ModList.get().isLoaded(\"polymorph\")) return manager.getRecipeFor(type, crafting, level)"));
        assertTrue(hook.contains("PersonalPolymorphRecipes.getRecipe((AbstractContainerMenu) (Object) this, crafting, menu.player)"));
        assertFalse(hook.contains("setItem("));
        assertFalse(hook.contains("assemble("));
        assertFalse(hook.contains("sendToServer"));
        assertFalse(hook.contains("com.illusivesoulworks"), "Optional linkage stays inside the guarded bridge");
        String config = Files.readString(Path.of("src/main/resources/status_journal.mixins.json"));
        assertTrue(config.substring(config.indexOf("\"mixins\""), config.indexOf("\"client\"")).contains("NativeCuriosPolymorphMixin"));
    }
    @Test void productionHookKeepsBothCuriosTargetsAndMappedMinecraftInvocation() throws Exception {
        try (var jar = new java.util.zip.ZipFile("build/reobfJar/output.jar")) {
            String hook = new String(jar.getInputStream(jar.getEntry(
                "com/goodcontent/statusjournal/mixin/NativeCuriosPolymorphMixin.class")).readAllBytes(),
                java.nio.charset.StandardCharsets.ISO_8859_1);
            assertTrue(hook.contains("top/theillusivec4/curios/common/inventory/container/CuriosContainer;"));
            assertTrue(hook.contains("top/theillusivec4/curios/common/inventory/container/CuriosContainerV2;"));
            assertTrue(hook.contains("slotsChanged"));
            assertTrue(hook.contains("m_6199_"));
            assertTrue(hook.contains("m_44015_"), "Absent-provider fallback must be production mapped");
            String refmap = new String(jar.getInputStream(jar.getEntry(
                "status_journal.refmap.json")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(refmap.contains("NativeCuriosPolymorphMixin"));
            assertTrue(refmap.contains("RecipeManager;m_44015_"), "Native recipe-lookup injection must be production mapped");
        }
    }
    @Test @Tag("pack-runtime-contract") void sharedRuntimeContractRetainsMaintainedSmokeLifecycle() throws Exception {
        // The pack deliberately retired InteractionRuntimeTest and its paired inventory campaign.
        // Smoke verifies lifecycle only; it does not qualify those eight native inventory paths.
        String input = System.getProperty("journal.pack.lifecycleSource");
        assertNotNull(input, "Run verifyPackLifecycleContract with an explicit pack lifecycle source");
        Path contract = Path.of(input);
        String runtime = Files.readString(contract);
        String[] stages = {"driver.startServer()", "driver.awaitServerReady()", "driver.connectClient()",
                "driver.awaitClientJoined()", "driver.heartbeat()"};
        int previous = -1;
        for (String stage : stages) {
            int position = runtime.indexOf(stage);
            assertTrue(position > previous, "Missing or reordered Smoke lifecycle stage: " + stage);
            previous = position;
        }
        assertTrue(runtime.contains("driver.ensureConnected()"));
        assertTrue(runtime.contains("driver.disconnectClient()"));
        assertTrue(runtime.contains("driver.saveAndStopServer()"));
        assertTrue(runtime.contains("driver.validate()"));
    }
    @Test void optionalClassesAreGuardedAndClientRegistrationIsPhysicalClientOnly() throws Exception {
        String setup = source("PolymorphClientSetup");
        assertTrue(setup.contains("value = Dist.CLIENT"));
        assertTrue(setup.contains("bus = Mod.EventBusSubscriber.Bus.MOD"));
        assertTrue(setup.contains("event.enqueueWork"));
        assertTrue(setup.contains("if (ModList.get().isLoaded(\"polymorph\")) PolymorphJournalClient.register()"));
        String hook = source("mixin/NativeCuriosPolymorphMixin");
        assertTrue(hook.contains("ModList.get().isLoaded(\"polymorph\")"));
        assertFalse(hook.contains("com.illusivesoulworks"), "Isolate optional provider linkage");
    }
    @Test void curiosNativeLookupUsesServerSelectionWithoutReplacingResultLifecycle() throws Exception {
        String hook = source("mixin/NativeCuriosPolymorphMixin");
        assertTrue(hook.contains("PersonalPolymorphRecipes.getRecipe((AbstractContainerMenu) (Object) this, crafting, menu.player)"));
        assertFalse(hook.contains("setItem("));
        assertFalse(hook.contains("assemble("));
        String bridge = source("PersonalPolymorphRecipes");
        assertTrue(bridge.contains("RecipeSelection.getPlayerRecipe(menu, RecipeType.CRAFTING, matrix, player.level(), player)"));
        assertFalse(bridge.contains("assemble("));
        assertFalse(bridge.contains("setItem("));
    }
}
