package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.InitialPersonalCraftingSelection;
import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class InitialPersonalCraftingSelectionTest {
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
