package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Slot/page reachability, not visual or human-pointer acceptance. */
class JournalPagingTest {
    @Test
    void fullNativeAndUpgradedCapacityIsCoveredExactlyOnceAcrossViewportPages() {
        for (int[] size : new int[][]{{427, 240}, {640, 360}, {1280, 720}, {1920, 1080}})
            for (int capacity : new int[]{0, 27, 72, 81, 108, 120, 180, 288, 512})
                for (int curios : new int[]{12, 24}) checkAllPages(size[0], size[1], capacity, curios);
    }

    @Test
    void frameGrowsBeforePagingAndDoesNotChangeScaleOrViewport() {
        var small72 = JournalPacking.viewport(427, 240, 72, 12);
        var small120 = JournalPacking.viewport(427, 240, 120, 12);
        assertEquals(411, small120.width());
        assertEquals(76, small120.layout().pageSize());
        assertEquals(small72.layout().storageRows(), small120.layout().storageRows());
        assertEquals(4, small120.layout().storageRows());
        var larger72 = JournalPacking.viewport(640, 360, 72, 12);
        var larger180 = JournalPacking.viewport(640, 360, 180, 12);
        assertTrue(larger180.layout().height() > larger72.layout().height());
        assertTrue(larger180.layout().pageSize() >= 180);
        var wide72 = JournalPacking.viewport(1280, 720, 72, 12);
        var wide512 = JournalPacking.viewport(1280, 720, 512, 12);
        assertTrue(wide512.width() > wide72.width());
        assertTrue(wide512.layout().pageSize() >= 512);
        assertTrue(wide512.width() <= 1280 - 496);
    }

    @Test
    void resizeKeepsOldFirstCellVisibleClampsAndNewBindingResets() {
        StoragePages pages = new StoragePages();
        pages.configure("bag-id/revision1", 512, 76);
        pages.move(5);
        int oldFirst = pages.first();
        pages.configure("bag-id/revision1", 512, 300);
        assertTrue(pages.visible(oldFirst));
        assertEquals(1, pages.page());
        int largeFirst = pages.first();
        pages.configure("bag-id/revision1", 512, 76);
        assertTrue(pages.visible(largeFirst));
        pages.configure("different-bag-id/revision2", 81, 76);
        assertEquals(0, pages.page());
        pages.move(Integer.MAX_VALUE);
        assertEquals(1, pages.page());
        pages.move(Integer.MIN_VALUE);
        assertEquals(0, pages.page());
    }

    @Test
    void explicitRevealMovesToDestinationButBackgroundConfigureNeverJumps() {
        StoragePages pages = new StoragePages();
        pages.configure("same-binding", 512, 76);
        assertTrue(pages.reveal(400));
        assertTrue(pages.visible(400));
        int page = pages.page();
        for (int tick = 0; tick < 20; tick++) pages.configure("same-binding", 512, 76);
        assertEquals(page, pages.page());
        assertFalse(pages.reveal(-1));
        assertFalse(pages.reveal(512));
        assertEquals(page, pages.page());
        assertTrue(pages.reveal(0));
        assertEquals(0, pages.page());
    }

    private static void checkAllPages(int width, int height, int capacity, int curios) {
        var viewport = JournalPacking.viewport(width, height, capacity, curios);
        var layout = viewport.layout();
        StoragePages pages = new StoragePages();
        pages.configure("binding", capacity, layout.pageSize());
        HashSet<Integer> covered = new HashSet<>();
        List<JournalPacking.Cell> fixed = new ArrayList<>();
        for (int index = 0; index < 9; index++) fixed.add(layout.hotbar(index));
        fixed.add(layout.offhand()); fixed.add(layout.result());
        for (int index = 0; index < 4; index++) { fixed.add(layout.input(index)); fixed.add(layout.armor(index)); }
        for (int index = 0; index < curios; index++) fixed.add(layout.curio(index));
        for (var cell : fixed) bounds(cell, viewport, width, height);
        for (int a = 0; a < fixed.size(); a++) for (int b = a + 1; b < fixed.size(); b++)
            assertFalse(overlap(fixed.get(a), fixed.get(b)));
        for (int page = 0; page < pages.count(); page++) {
            assertEquals(page, pages.page());
            HashSet<JournalPacking.Cell> locations = new HashSet<>();
            for (int index = 0; index < capacity; index++) {
                var cell = layout.bagOnPage(index, pages.first());
                if (pages.visible(index)) {
                    assertTrue(covered.add(index), "duplicate logical bag cell across pages");
                    assertTrue(locations.add(cell));
                    bounds(cell, viewport, width, height);
                    assertEquals(index, layout.hitStorage(cell.x() + 8, cell.y() + 8, pages.first()));
                    for (var other : fixed) assertFalse(overlap(cell, other));
                } else {
                    assertEquals(JournalPacking.HIDDEN, cell);
                    assertFalse(cell.contains(cell.x() + 8, cell.y() + 8));
                }
            }
            assertEquals(-1, layout.hitStorage(-1992, -1992, pages.first()));
            if (page + 1 < pages.count()) assertTrue(pages.move(1));
        }
        assertEquals(capacity, covered.size());
        int controlsY = layout.controlsY(viewport.compact() && layout.toolsPage(viewport.panelHeight()));
        assertTrue(viewport.top() + controlsY + (capacity == 0 ? 18 : 40) <= height);
    }
    private static void bounds(JournalPacking.Cell cell, JournalPacking.Viewport view, int width, int height) {
        assertTrue(cell.x() >= 1 && cell.y() >= 1);
        assertTrue(cell.x() + 17 <= view.width());
        assertTrue(cell.y() + 17 <= view.layout().height());
        assertTrue(view.left() + cell.x() >= 0 && view.top() + cell.y() >= 0);
        assertTrue(view.left() + cell.x() + 16 <= width && view.top() + cell.y() + 16 <= height);
    }
    private static boolean overlap(JournalPacking.Cell a, JournalPacking.Cell b) {
        return a.x() < b.x() + 16 && a.x() + 16 > b.x() && a.y() < b.y() + 16 && a.y() + 16 > b.y();
    }
}
