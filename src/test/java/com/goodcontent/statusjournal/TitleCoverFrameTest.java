package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TitleCoverFrameTest {
    @Test void desktopKeepsItsOriginalCoverTransform() {
        var frame = TitleCoverFrame.at(960, 540, true);
        assertFalse(frame.wide());
        assertEquals(960 / 1440.0, frame.scale());
        assertEquals(0, frame.originX());
        assertEquals(-30, frame.originY());
        assertEquals(760, frame.iconY());
        assertFalse(TitleCoverFrame.at(1720, 720, false).wide()); // old pack layout
    }

    @Test void compactAndResizedMenusKeepButtonsIconsAndFooterSeparate() {
        for (int h : new int[]{240, 360, 480, 540}) {
            for (int w = Math.max(320, h * 5 / 4); w <= h * 32 / 9; w++) {
                var frame = TitleCoverFrame.at(w, h, true);
                assertTrue(frame.left() >= w / 2);
                assertTrue(frame.left() + frame.buttonWidth() <= w);
                assertTrue(frame.buttonHeight() >= 16);
                for (int row = 1; row <= 4; row++) {
                    assertTrue(frame.rowTop(row - 1) + frame.buttonHeight() + 2 <= frame.rowTop(row));
                }
                assertTrue(frame.rowTop(4) + frame.buttonHeight() + 2 <= frame.iconTop());
                assertTrue(frame.iconTop() + 20 <= h - 15);
            }
        }
        assertTrue(TitleCoverFrame.at(427, 342, true).narrow());
    }

    @Test void ultrawideUsesFullHeightAndKeepsControlsOnRightPage() {
        for (int pixels : new int[]{2880, 3440, 5120}) for (int guiScale : new int[]{2, 3}) {
            int w = (pixels + guiScale - 1) / guiScale, h = 1440 / guiScale;
            var f = TitleCoverFrame.at(w, h, true);
            assertTrue(f.wide());
            assertEquals(0, f.originY(), 0.5); // ceil-rounded GUI width at scale 3
            assertTrue(f.originX() + 770 * f.scale() >= w / 2.0);
            assertTrue(f.originX() + 1320 * f.scale() <= w);
            assertTrue((f.iconY() + 20) * f.scale() - 10 > 708 * f.scale()); // below Quit
            assertTrue((f.iconY() + 20) * f.scale() + 10 < h);
        }
    }
}
