package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Pure slot-bounds/accounting tests, not a screenshot or pixel-acceptance substitute. */
class JournalPackingTest {
    @Test
    void defaultGuiScaleThreePacksEveryRealSlotForNoBasicAndMaxBackpacks() {
        for (int[] viewport : new int[][]{{427, 240}, {640, 360}}) {
            for (int bag : new int[]{0, 27, 72}) {
                for (int curios : new int[]{12, 24}) assertPacking(viewport[0], viewport[1], bag, curios);
            }
        }
    }

    @Test
    void smallestDefaultViewportFitsMaxBagAndCraftWithoutScrollingOrScaling() {
        int width = JournalPacking.centerWidth(427);
        var layout = JournalPacking.pack(width, 200, 72, 12, true);
        assertEquals(411, width);
        assertEquals(19, layout.columns());
        assertEquals(4, layout.storageRows());
        assertEquals(6, layout.curioColumns());
        assertEquals(36, layout.storageY());
        assertEquals(160, layout.craftY());
        assertTrue(layout.toolsPage(200));
        assertEquals(202, JournalPacking.panelTop(427) + layout.result().y());
        assertTrue(32 + layout.input(3).y() + 16 <= 240);
    }

    @Test
    void largerDefaultViewportKeepsInlineControlsReachable() {
        var layout = JournalPacking.pack(JournalPacking.centerWidth(640), 320, 72, 12, true);
        assertEquals(30, layout.columns());
        assertEquals(3, layout.storageRows());
        assertFalse(layout.toolsPage(320));
    }

    @Test
    void wideLayoutKeepsEstablishedColumnsOffsetsAndBreakpoint() {
        assertTrue(JournalPacking.compact(751));
        assertFalse(JournalPacking.compact(752));
        assertEquals(256, JournalPacking.centerWidth(1280));
        var wide = JournalPacking.pack(256, 704, 72, 12, false);
        assertEquals(12, wide.columns());
        assertEquals(4, wide.curioColumns());
        assertEquals(44, wide.storageY());
        assertEquals(177, wide.hotbarY());
        assertEquals(218, wide.craftY());
        assertEquals(33, wide.craftX());
        assertEquals(98, wide.armorX());
        assertEquals(143, wide.curiosX());
        assertEquals(new JournalPacking.Cell(9, 44), wide.bag(0));
        assertEquals(new JournalPacking.Cell(143, 218), wide.curio(0));
    }

    private static void assertPacking(int screenWidth, int screenHeight, int bag, int curios) {
        int width = JournalPacking.centerWidth(screenWidth);
        int panelHeight = JournalPacking.panelHeight(screenWidth, screenHeight);
        var layout = JournalPacking.pack(width, panelHeight, bag, curios, true);
        int left = (screenWidth - width) / 2;
        int top = JournalPacking.panelTop(screenWidth) + Math.max(0, (panelHeight - layout.height()) / 2);
        List<JournalPacking.Cell> cells = new ArrayList<>();
        for (int index = 0; index < bag; index++) cells.add(layout.bag(index));
        for (int index = 0; index < 9; index++) cells.add(layout.hotbar(index));
        cells.add(layout.offhand());
        for (int index = 0; index < 4; index++) {
            cells.add(layout.input(index));
            cells.add(layout.armor(index));
        }
        cells.add(layout.result());
        for (int index = 0; index < curios; index++) cells.add(layout.curio(index));
        assertEquals(bag + 19 + curios, cells.size());
        for (int index = 0; index < cells.size(); index++) {
            var cell = cells.get(index);
            String context = screenWidth + "x" + screenHeight + " bag=" + bag + " curios=" + curios + " cell=" + cell;
            assertTrue(cell.x() >= 1 && cell.y() >= 1, context);
            assertTrue(cell.x() + 17 <= width, context);
            assertTrue(cell.y() + 17 <= layout.height(), context);
            assertTrue(left + cell.x() >= 0 && top + cell.y() >= 0, context);
            assertTrue(left + cell.x() + 16 <= screenWidth && top + cell.y() + 16 <= screenHeight, context);
            for (int other = index + 1; other < cells.size(); other++) {
                var b = cells.get(other);
                assertFalse(cell.x() < b.x() + 16 && cell.x() + 16 > b.x()
                    && cell.y() < b.y() + 16 && cell.y() + 16 > b.y(), context + " overlaps " + b);
            }
        }
        int controlsY = layout.controlsY(layout.toolsPage(panelHeight));
        int rows = bag > 0 ? 2 : 1;
        assertTrue(top + controlsY >= 0);
        assertTrue(top + controlsY + (rows - 1) * 22 + 18 <= screenHeight);
        assertTrue((width - 202) / 2 >= 0 && (width - 202) / 2 + 202 <= width);
    }
}
