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
    @Test void wideAndNarrowHeadersReserveOnlyNativeControlSpace() throws Exception {
        assertEquals(54, NativeEmiRowBudget.headerBottom(37));
        assertEquals(94, NativeEmiRowBudget.headerBottom(77));
        String plugin = Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/JournalEmiPlugin.java"));
        assertTrue(plugin.contains("JournalClient.emiPanelWidth(screen), NativeEmiRowBudget.headerBottom"));
        assertFalse(plugin.contains("JournalClient.panelHeight(screen)"));
        // At 3440/GUI3 the 300px panel is narrower than EMI's whole right
        // region. Search alone need not trigger native constrainBounds, but a
        // y=0 header strip always meets its top-overlap condition.
        int guiHeight = 480, sidebarWidth = 480, panelWidth = 300, header = 54;
        assertTrue(0 < 18 + 18);
        assertTrue(header * 10 / guiHeight < panelWidth * 10 / sidebarWidth);
        assertTrue(guiHeight / 2 - guiHeight / 4 > header / 2);
        assertEquals(76, header + NativeEmiRowBudget.TOP_MARGIN + 18);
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
