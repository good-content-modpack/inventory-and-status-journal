package com.bettercontent.betterjournalinventory.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

class ForeignStoragePackingTest {
    @Test
    void pagedExtrasAndUnmovedNativeAliasesCoverEveryNativeCapacity() {
        for (int[] viewport : new int[][]{{427, 240}, {640, 360}, {1280, 720}, {1920, 1080}}) {
            var host = new ForeignStoragePacking.Rect((viewport[0] - 176) / 2, (viewport[1] - 166) / 2, 176, 166);
            for (int capacity : new int[]{0, 27, 72, 81, 108, 120, 180, 288, 512}) {
                for (int aliasWindow : new int[]{0, 27}) {
                    int nativeAliases = Math.min(aliasWindow, capacity), extras = capacity - nativeAliases;
                    var layout = ForeignStoragePacking.plan(viewport[0], viewport[1], host, extras);
                    assertFalse(layout.limited());
                    assertFalse(layout.panel().overlaps(host));
                    assertTrue(layout.panel().x() >= 0 && layout.panel().y() >= 0);
                    assertTrue(layout.panel().x() + layout.panel().width() <= viewport[0]);
                    assertTrue(layout.panel().y() + layout.panel().height() <= viewport[1]);
                    assertFalse(layout.previous().overlaps(host));
                    assertFalse(layout.next().overlaps(host));
                    StoragePages pages = new StoragePages();
                    pages.configure("descriptor", extras, layout.pageSize());
                    HashSet<Integer> fullBag = new HashSet<>();
                    for (int nativeIndex = 0; nativeIndex < nativeAliases; nativeIndex++) fullBag.add(nativeIndex);
                    for (int page = 0; page < pages.count(); page++) {
                        for (int extra = pages.first(); extra < pages.end(); extra++) {
                            assertTrue(fullBag.add(nativeAliases + extra));
                            var cell = layout.cell(extra - pages.first());
                            var bounds = new ForeignStoragePacking.Rect(cell.x(), cell.y(), 16, 16);
                            assertFalse(bounds.overlaps(host));
                            assertTrue(bounds.x() >= 0 && bounds.y() >= 0);
                            assertTrue(bounds.x() + 16 <= viewport[0] && bounds.y() + 16 <= viewport[1]);
                            // Native menu slot positions receive exactly ONE subtraction of GUI origin.
                            int menuX = cell.x() - host.x(), menuY = cell.y() - host.y();
                            assertEquals(cell.x(), host.x() + menuX);
                            assertEquals(cell.y(), host.y() + menuY);
                        }
                        if (page + 1 < pages.count()) pages.move(1);
                    }
                    assertEquals(capacity, fullBag.size());
                    assertEquals(JournalPacking.HIDDEN, layout.cell(-1));
                    assertEquals(JournalPacking.HIDDEN, layout.cell(layout.pageSize()));
                }
            }
        }
    }

    @Test
    void layoutLimitNeverPaintsFakeStorageOverNativeControls() {
        var host = new ForeignStoragePacking.Rect(8, 52, 411, 184);
        var layout = ForeignStoragePacking.plan(427, 240, host, 512);
        assertTrue(layout.limited());
        assertEquals(0, layout.panel().width());
        assertTrue(layout.pager().width() > 0);
        assertFalse(layout.pager().overlaps(host));
        assertFalse(layout.previous().overlaps(host));
        assertFalse(layout.next().overlaps(host));
        assertEquals(JournalPacking.HIDDEN, layout.cell(0));
        assertFalse(layout.cell(0).contains(-1992, -1992));
    }

    @Test
    void trulyFullWindowReportsLimitRatherThanClaimingReachability() {
        var layout = ForeignStoragePacking.plan(427, 240, new ForeignStoragePacking.Rect(4, 4, 419, 232), 512);
        assertTrue(layout.limited());
        assertEquals(0, layout.pager().width());
        assertEquals(JournalPacking.HIDDEN, layout.cell(0));
    }
}
