package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

/** Regression contracts for removal, not a substitute for paired real-client acceptance. */
class SeparateNativeInventoryTest {
    private static final Path MAIN = Path.of("src/main/java/com/goodcontent/statusjournal");
    private static String source(String file) throws Exception { return Files.readString(MAIN.resolve(file)); }

    @Test void ordinaryInventoryRequestsCuriosRegardlessOfEquippedBag() throws Exception {
        String opening = source("NativeInventoryOpening.java");
        assertTrue(opening.contains("new CPacketOpenCurios(ItemStack.EMPTY)"));
        assertTrue(opening.contains("getCarried().isEmpty()"));
        assertTrue(opening.contains("player.isAlive() && !player.isCreative() && !player.isSpectator()"));
        assertTrue(opening.contains("player.containerMenu == player.inventoryMenu"));
        assertTrue(opening.contains("handler.isEmpty()"));
        assertTrue(opening.contains("slots.getSlots() == 1"));
        assertFalse(opening.contains("setNewScreen"), "Never substitute a client-predicted container");
        int begin = opening.indexOf("REQUEST.begin(");
        int cancel = opening.indexOf("event.setCanceled(true);", begin);
        int send = opening.indexOf("sendToServer(new CPacketOpenCurios", begin);
        assertTrue(begin >= 0 && cancel > begin && send > cancel, "Cancel intermediate vanilla before requesting native open");
        assertTrue(opening.contains("nativeScreen.getMenu() == player.containerMenu"));
        assertTrue(opening.contains("REQUEST.acceptResponse(System.nanoTime())"));
        assertTrue(opening.contains("player.closeContainer()"), "Late abandoned menu must be closed natively");
        assertTrue(opening.contains("old.getMenu() != player.inventoryMenu"), "Never restore replaced foreign menus");
        assertTrue(opening.contains("if (fallback) return"), "Timeout fallback must not recurse");
        assertTrue(opening.contains("REQUEST.expire(System.nanoTime())"));
        int close = opening.indexOf("player.closeContainer();");
        int fallback = opening.indexOf("mc.setScreen(new InventoryScreen(player))");
        assertTrue(close >= 0 && fallback > close && opening.contains("Response.DRAIN_THEN_VANILLA"),
                "Fallback must wait for exact native close rather than exposing inventory during drain");
        assertTrue(opening.contains("TickEvent.Phase.END"));
        assertTrue(opening.contains("GLFW.GLFW_KEY_ESCAPE"));
        assertTrue(opening.contains("connection != mc.getConnection()"));
        assertTrue(opening.contains("playerIdentity != mc.player"));
        assertTrue(opening.contains("levelIdentity != mc.level"));
        assertTrue(opening.contains("mc.screen != origin"));
        for (String forbidden : List.of("BackpackOpenMessage", "SBPPacketHandler", "getContentsUuid", "getStackInSlot", "getCapability"))
            assertFalse(opening.contains(forbidden), forbidden);
    }

    @Test void journalOnlyOwnsPersonalInventoryAndDoesNotReserveBackpackSpace() throws Exception {
        String panels = source("JournalClient.java");
        String owned = panels.substring(panels.indexOf("public static boolean owned("), panels.indexOf("static boolean showRecord("));
        assertTrue(owned.contains("instanceof InventoryScreen"));
        assertTrue(owned.contains("CuriosScreen"));
        for (String forbidden : List.of("NativeCombined", "BackpackScreen", "StorageScreen", "CombinedInventoryLayout", "availableCenterBounds"))
            assertFalse(panels.contains(forbidden), forbidden);
        String plugin = source("JournalEmiPlugin.java");
        assertFalse(plugin.contains("equipment"));
        assertFalse(plugin.contains("addRecipeHandler"));
        assertTrue(plugin.contains("JournalClient.owned(candidate)"));
        assertTrue(source("EmiJournalBounds.java").contains("!JournalClient.showEmi(screen)"));
        // Native backpacks/foreign containers keep the preexisting optional dark theme,
        // without being panel hosts or having their storage/menu altered.
        assertTrue(source("presentation/ContainerThemeContext.java").contains("JournalClient.owned(screen) || JournalPresentationConfig.ENABLED.get()"));
    }

    @Test void equipmentSchemaOnlyRecognizesExistingCapabilityAndNeverCreatesSlots() throws Exception {
        String schema = source("NativeEquipmentSchema.java");
        assertTrue(schema.contains("\"better_backpack\""));
        assertTrue(schema.contains("List.of("));
        for (String forbidden : List.of("new InventoryMenu", "new CurioSlot", "Slot>", "mayPickup", "mayPlace", "allowModification"))
            assertFalse(schema.contains(forbidden), forbidden);
        String bounds = source("NativeScreenBounds.java");
        assertTrue(bounds.contains("slot.isActive() && slot.x < 0"));
        assertTrue(bounds.contains("guiLeft + slotX - 8"));
        assertFalse(bounds.contains("slot.x ="));
        assertFalse(bounds.contains("slot.y ="));
    }

    @Test void retiredCombinedClassesAndSophisticatedLinkageAbsentFromProduction() throws Exception {
        try (var jar = new ZipFile("build/reobfJar/output.jar")) {
            assertNull(jar.getEntry("META-INF/accesstransformer.cfg"));
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (!entry.getName().endsWith(".class")) continue;
                String name = entry.getName();
                for (String retired : List.of("CombinedInventoryLayout", "CombinedMenuAccess", "NativeCombined", "PersonalCrafting", "PersonalRecipeGrid", "NativeBackpackContextAccess", "NativeEquippedOpenGuard", "InitialPersonalCraftingSelection", "NativeSavedTabVisibility", "NativeInventoryPresentationAccess"))
                    assertFalse(name.contains(retired), name);
                String bytecode = new String(jar.getInputStream(entry).readAllBytes(), StandardCharsets.ISO_8859_1);
                assertFalse(bytecode.contains("net/p3pp3rf1y/"), "No direct Sophisticated classes, descriptors or packets: " + name);
            }
        }
    }

    @Test void nativeCuriosBookIsClosedBeforePlacementAndItsButtonCannotOpenIt() throws Exception {
        String bridge = source("mixin/NativeCuriosRecipeBookMixin.java");
        assertTrue(bridge.contains("CuriosScreen.class") && bridge.contains("CuriosScreenV2.class"));
        assertTrue(bridge.contains("RecipeBookComponent;init(IILnet/minecraft/client/Minecraft;ZLnet/minecraft/world/inventory/RecipeBookMenu;)V"));
        assertTrue(bridge.contains("shift = At.Shift.AFTER, remap = true"));
        assertTrue(bridge.contains("journal$closeBeforePlacement"));
        assertTrue(bridge.contains("journal$blockBookOpening"));
        assertTrue(bridge.contains("method = \"containerTick\""));
        assertTrue(bridge.contains("method = \"render\""));
        assertTrue(bridge.contains("screen.init(Minecraft.getInstance(), screen.width, screen.height)"));
        for (String forbidden : List.of("personalScope", "EmiConfig", "sendToServer", "new RecipeBookComponent", "book.toggleVisibility()"))
            assertFalse(bridge.contains(forbidden), forbidden);
        String scope = source("NativeCuriosRecipeBook.java");
        assertTrue(scope.contains("if (!book.isVisible()) return false"));
        assertTrue(scope.contains("journal$setVisible(false)"));
        assertTrue(scope.contains("button.visible = false") && scope.contains("button.active = false"));
        assertTrue(scope.contains("name.equals(\"top.theillusivec4.curios.client.gui.CuriosScreen\")"));
        assertTrue(scope.contains("name.equals(\"top.theillusivec4.curios.client.gui.CuriosScreenV2\")"));
        assertTrue(scope.contains("button.getX() == nativeScreen.getGuiLeft() + 104"));
        assertFalse(scope.contains("new ImageButton"));
        assertFalse(scope.contains("NativeEquipmentSchema"));
        assertTrue(source("JournalClient.java").contains("priority=EventPriority.LOWEST"));
        assertTrue(source("mixin/NativeRecipeBookVisibilityAccess.java").contains("@Invoker(\"setVisible\")"));
    }

    @Test void modalNativeBookKeepsForegroundAndFallbackPanelRendering() throws Exception {
        String panels = source("JournalClient.java");
        String post = panels.substring(panels.indexOf("public static void render(ScreenEvent.Render.Post"), panels.indexOf("public static void renderPersistentPanels"));
        assertTrue(post.contains("renderPersistentPanels(event.getScreen(), event.getGuiGraphics())"));
        assertTrue(panels.contains("frame.panels.drawn()"));
        assertTrue(source("mixin/JournalPanelRenderMixin.java").contains("JournalClient.renderPersistentPanels"));
        assertFalse(post.contains("renderItem("));
    }
}
