package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.InitialPersonalCraftingSelection;
import com.bettercontent.betterjournalinventory.NativeSavedTabVisibility;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class InitialPersonalCraftingSelectionTest {
    @Test void constructorRestorationIsScopedAcrossRepeatedNativeReconstruction() throws Exception {
        assertFalse(NativeSavedTabVisibility.isRestoring());
        boolean first = NativeSavedTabVisibility.enter();
        assertTrue(NativeSavedTabVisibility.isRestoring());
        boolean nested = NativeSavedTabVisibility.enter();
        NativeSavedTabVisibility.exit(nested);
        assertTrue(NativeSavedTabVisibility.isRestoring());
        NativeSavedTabVisibility.exit(first);
        assertFalse(NativeSavedTabVisibility.isRestoring());
        String tabs = Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/mixin/PersonalCraftingTabsMixin.java"));
        assertTrue(tabs.contains("UpgradeSettingsTab;onAfterInit()V"));
        assertTrue(tabs.contains("try { tab.onAfterInit(); }"));
        assertTrue(tabs.contains("finally { NativeSavedTabVisibility.exit(previous); }"));
        String menu = Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/mixin/NativeCombinedCoreMenuMixin.java"));
        assertTrue(menu.contains("journal$personal == null || NativeSavedTabVisibility.isRestoring()"));
    }
    @Test void restoredNativeVisibilityCannotSelectInitialEmiGrid() {
        assertEquals(-1, new InitialPersonalCraftingSelection().afterScreenInitialization(0));
        assertEquals(-1, new InitialPersonalCraftingSelection().afterScreenInitialization(3));
    }
    @Test void recipeScreenReturnAndReloadPreserveSubsequentExplicitSelection() {
        var selection = new InitialPersonalCraftingSelection();
        assertEquals(-1, selection.afterScreenInitialization(0));
        assertEquals(0, selection.afterScreenInitialization(0));
        assertEquals(3, selection.afterScreenInitialization(3));
        assertEquals(-1, selection.afterScreenInitialization(-1));
        assertEquals(-1, new InitialPersonalCraftingSelection().afterScreenInitialization(3));
    }
    @Test void onlyTransientSelectionResetsAfterNativeWidgetRestoration() throws Exception {
        String screen = Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/mixin/NativeCombinedScreenMixin.java"));
        assertTrue(screen.contains("@Inject(method = \"init\", at = @At(\"RETURN\"), remap = true)"));
        assertTrue(screen.contains("access.journal$initialScreenReady()"));
        String helper = Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/InitialPersonalCraftingSelection.java"));
        assertFalse(helper.contains("setOpenTabId"));
        assertFalse(helper.contains("setIsOpen"));
        assertFalse(helper.contains("ItemStack"));
    }
}
