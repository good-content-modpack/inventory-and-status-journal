package com.bettercontent.betterjournalinventory.presentation;

import com.bettercontent.betterjournalinventory.NativeEmiRowBudget;
import org.junit.jupiter.api.Test;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class NativeEmiRowBudgetTest {
    @Test void supported1600x900Gui3KeepsNativeIndexAndFavoritesConcurrent() {
        var budget = NativeEmiRowBudget.fit(300, 77, 16);
        assertEquals(9, budget.totalRows());
        assertEquals(2, budget.favoriteRows());
        assertEquals(6, budget.indexRows());
        assertTrue(budget.fits());
        // Native EMI: constrained bounds start at search bottom=94; then margin
        // 4 and header 18, with two 3px subpanel gaps. No absolute 96px margin.
        assertEquals(6, (300 - 16 - 94 - 4 - 18 - 6 - 3 * 18) / 18);
        assertEquals(0, Math.max(0, (300 - 16 - 94 - 96 - 18 - 6 - 3 * 18) / 18));
    }
    @Test void minimumSupportedHeightAndWideScreenReserveBothNativeRows() {
        for (int height : new int[]{216, 240, 300, 360, 480}) {
            for (int searchY : new int[]{37, 77}) {
                var budget = NativeEmiRowBudget.fit(height, searchY, 16);
                assertTrue(budget.fits());
                assertTrue(budget.indexRows() >= 1);
                assertTrue(budget.favoriteRows() >= 1);
                assertEquals(budget.totalRows(), budget.indexRows() + budget.favoriteRows() + 1);
            }
        }
        assertFalse(NativeEmiRowBudget.fit(180, 77, 16).fits());
    }
    @Test void boundsProviderUsesNativeBakeLifecycleAndMarginsHaveNoFeedbackLoop() throws Exception {
        Path root = Path.of("src/main/java/com/bettercontent/betterjournalinventory");
        String plugin = Files.readString(root.resolve("JournalEmiPlugin.java"));
        String bounds = Files.readString(root.resolve("EmiJournalBounds.java"));
        assertTrue(plugin.contains("addGenericScreenBoundsProvider"));
        assertFalse(bounds.contains("providerRegistered"));
        assertFalse(bounds.contains("targetGridY"));
        assertTrue(bounds.contains("NativeEmiRowBudget.TOP_MARGIN"));
        assertTrue(bounds.contains("budget.favoriteRows()"));
        assertTrue(bounds.contains("SidebarType.FAVORITES"));
    }
}
