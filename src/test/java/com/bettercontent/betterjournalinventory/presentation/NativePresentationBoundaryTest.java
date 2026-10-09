package com.bettercontent.betterjournalinventory.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NativePresentationBoundaryTest {
    private static final Path MAIN=Path.of("src/main/java/com/bettercontent/betterjournalinventory");
    @Test void noRetiredStorageClassesRemain() throws Exception {
        for(String name:List.of("JournalMenu","JournalInventoryScreen","StorageNetwork","StorageTransfers","BagFaceBinding","PortablePlayerItemHandler","SurplusInstaller","JournalCurioSlot","ForeignCraftingEmiHandler"))assertFalse(Files.exists(MAIN.resolve(name+".java")),name);
    }
    @Test void allCustomStorageFixtureImplementationAndBuildRoutesAreRemoved() throws Exception {
        assertFalse(Files.exists(Path.of("src/testSupport")));
        String build=Files.readString(Path.of("build.gradle.kts"));
        for(String token:List.of("sourceSets.create", "testSupportJar", "reobfTestSupportJar", "verifyTestSupportIsolation", "untamed-wilds"))assertFalse(build.contains(token),token);
    }
    @Test void onlyScopedNativeMenuIntegrationsRegistered() throws Exception {
        String json=Files.readString(Path.of("src/main/resources/better_journal_inventory.mixins.json"));
        for (String name : List.of("NativeBackpackContextAccess", "NativeCombinedCoreMenuMixin", "NativeCombinedBackpackMenuMixin", "NativeEquippedOpenGuardMixin", "PersonalCraftingSourceMetadataMixin")) assertTrue(json.contains(name), name);
        for(String name:List.of("InventoryFace","PlayerForgeCapability","Surplus","StoragePrediction","StorageContent","StorageSlot","MenuSlotAdder","CraftingGridInvoker"))assertFalse(json.contains(name),name);
    }
    @Test void noInventoryChannelOrOpenKeyReplacement() throws Exception {
        String entry=Files.readString(MAIN.resolve("JournalUi.java")),client=Files.readString(MAIN.resolve("JournalClient.java"));
        for(String token:List.of("SimpleChannel","OpenJournal","messageBuilder","TRASH","SORT","STACK","RESTORE"))assertFalse(entry.contains(token),token);
        assertFalse(client.contains("keyInventory"));assertFalse(client.contains("getMenu().slots"));assertFalse(client.contains("slot.x ="));assertFalse(client.contains("slot.y ="));
    }
    @Test void emiRegistersOnlyPresentationExclusion() throws Exception {
        String plugin=Files.readString(MAIN.resolve("JournalEmiPlugin.java"));
        assertTrue(plugin.contains("addGenericExclusionArea"));assertFalse(plugin.contains("addRecipeHandler"));assertFalse(plugin.contains("craft("));
    }
    @Test void textureScopeRestoresOnExceptions() throws Exception {
        String context=Files.readString(MAIN.resolve("presentation/ContainerThemeContext.java"));
        assertTrue(context.contains("finally"));assertTrue(context.contains("CURRENT.remove()"));assertTrue(context.contains("CURRENT.set(previous)"));
    }
    @Test void generatedTexturesNeverReplaceSourceIdentity() throws Exception {
        String cache=Files.readString(MAIN.resolve("presentation/GuiTextureThemeCache.java"));
        assertFalse(cache.contains("register(original"));assertTrue(cache.contains("register(generated"));assertTrue(cache.contains("64L*1024*1024"));assertTrue(cache.contains("manager.release"));assertTrue(cache.contains(".mcmeta"));
    }
    @Test void nativeTooltipsAndCarriedStacksFollowModalPanel() throws Exception {
        String render=Files.readString(MAIN.resolve("mixin/JournalPanelRenderMixin.java"));
        assertTrue(render.contains("renderLabels"));assertTrue(render.contains("At.Shift.AFTER"));assertFalse(render.contains("renderItem("));
        String texture=Files.readString(MAIN.resolve("mixin/JournalGuiTextureMixin.java"));assertTrue(texture.contains("tooltipBegin"));assertTrue(texture.contains("tooltipEnd"));
    }
    @Test void nativeClicksOutsidePanelNotConsumed() throws Exception {
        String source=Files.readString(MAIN.resolve("JournalClient.java"));
        assertTrue(source.contains("panelBounds(e.getScreen()).contains(e.getMouseX(),e.getMouseY())"));
        assertFalse(source.contains("compactPage"));assertFalse(source.contains("tabSafe"));
        assertTrue(source.contains("e.getButton()!=0)return"));
        assertTrue(source.contains("snapshot(e.getScreen()).emi().contains(e.getMouseX(),e.getMouseY())"));
        assertTrue(source.contains("Panel whitespace must not become a native outside-click/drop"));
    }
}
