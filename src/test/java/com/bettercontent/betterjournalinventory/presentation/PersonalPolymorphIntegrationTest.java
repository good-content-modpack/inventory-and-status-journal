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
        assertTrue(client.contains("if (NativeCombinedInventory.isCombined(screen))"));
        assertTrue(client.contains("new PlayerRecipesWidget(screen, personal.getSlots().get(4))"));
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
        String config = Files.readString(Path.of("src/main/resources/better_journal_inventory.mixins.json"));
        assertTrue(config.substring(config.indexOf("\"mixins\""), config.indexOf("\"client\"")).contains("NativeCuriosPolymorphMixin"));
    }
    @Test void productionHookKeepsBothCuriosTargetsAndMappedMinecraftInvocation() throws Exception {
        try (var jar = new java.util.zip.ZipFile("build/reobfJar/output.jar")) {
            String hook = new String(jar.getInputStream(jar.getEntry(
                "com/bettercontent/betterjournalinventory/mixin/NativeCuriosPolymorphMixin.class")).readAllBytes(),
                java.nio.charset.StandardCharsets.ISO_8859_1);
            assertTrue(hook.contains("top/theillusivec4/curios/common/inventory/container/CuriosContainer;"));
            assertTrue(hook.contains("top/theillusivec4/curios/common/inventory/container/CuriosContainerV2;"));
            assertTrue(hook.contains("slotsChanged"));
            assertTrue(hook.contains("m_6199_"));
            assertTrue(hook.contains("m_44015_"), "Absent-provider fallback must be production mapped");
            String refmap = new String(jar.getInputStream(jar.getEntry(
                "better_journal_inventory.refmap.json")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(refmap.contains("NativeCuriosPolymorphMixin"));
            assertTrue(refmap.contains("RecipeManager;m_44015_"), "Native recipe-lookup injection must be production mapped");
        }
    }
    @Test void acceptanceInstructionsLinkToSharedPairedNativeContract() throws Exception {
        Path entry = Path.of("AGENTS.md").toAbsolutePath();
        String localRules = Files.readString(entry);
        var link = java.util.regex.Pattern.compile(
            "\\[native inventory parity contract\\]\\(([^)]+)\\)").matcher(localRules);
        assertTrue(link.find(), "Local instructions must link the canonical shared contract");
        Path policy = entry.getParent().resolve(link.group(1)).normalize();
        assertEquals(Path.of("../../better-content-modpack/docs/inventory-parity.md")
            .toAbsolutePath().normalize(), policy, "Do not introduce a second policy owner");
        String rules = Files.readString(policy).replaceAll("\\s+", " ");
        assertTrue(rules.contains("**No backpack:**"));
        assertTrue(rules.contains("**Equipped backpack:**"));
        assertTrue(rules.contains("same changed artifact"));
        assertTrue(rules.contains("equipped-only frame cannot replace paired visual acceptance"));
        assertTrue(rules.contains("**paired visual acceptance pending**"));
        assertTrue(rules.contains("implementation and acceptance failure"));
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
