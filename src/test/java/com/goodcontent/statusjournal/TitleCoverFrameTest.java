package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class TitleCoverFrameTest {
    @Test void desktopKeepsItsOriginalCoverTransform() {
        var frame = TitleCoverFrame.at(960, 540);
        assertFalse(frame.wide());
        assertEquals(960 / 1440.0, frame.scale());
        assertEquals(0, frame.originX());
        assertEquals(-30, frame.originY());
        assertEquals(760, frame.iconY());
    }

    @Test void layoutRequiresPackOwnedImageMarkerBeforeChangingAnyElement() throws Exception {
        String source = Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/TitleJournalLayout.java"));
        int marker = source.indexOf("getMenuBackgroundByInstanceIdentifier(\"good_content_journal_cover\")");
        int guard = source.indexOf("if (!(cover instanceof ImageMenuBackground image)) return;");
        int widgets = source.indexOf("for (var element : layer.vanillaWidgetElements)");
        assertTrue(marker >= 0 && guard > marker && widgets > guard);
    }

    @Test void compactAndResizedMenusKeepButtonsIconsAndFooterSeparate() {
        for (int h : new int[]{240, 360, 480, 540}) {
            for (int w = Math.max(320, h * 5 / 4); w <= h * 32 / 9; w++) {
                var frame = TitleCoverFrame.at(w, h);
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
        assertTrue(TitleCoverFrame.at(427, 342).narrow());
    }

    @Test void cropsBeyondAuthoredFitKeepAllControlsAndFooterOnScreen() {
        for (int[] view : new int[][] { {360, 360}, {280, 360}, {800, 300}, {1400, 270}, {1600, 150} }) {
            int w = view[0], h = view[1];
            var frame = TitleCoverFrame.at(w, h);
            String size = w + "x" + h;
            assertTrue(frame.fitsControls(), size);
            assertTrue(frame.left() >= 0 && frame.left() + frame.buttonWidth() <= w, size);
            assertTrue(frame.buttonWidth() >= 42 && frame.buttonHeight() > 0, size);
            for (int row = 1; row <= 4; row++)
                assertTrue(frame.rowTop(row) >= frame.rowTop(row - 1) + frame.buttonHeight() + 2, size);
            assertTrue(frame.rowTop(0) >= 0 && frame.iconTop() >= frame.rowTop(4) + frame.buttonHeight() + 2, size);
            assertTrue(frame.iconTop() + 20 <= h - 15, size);
        }
        assertFalse(TitleCoverFrame.at(30, 30).fitsControls());
    }

    @Test void ultrawideUsesFullHeightAndKeepsControlsOnRightPage() {
        for (int pixels : new int[]{2880, 3440, 5120}) for (int guiScale : new int[]{2, 3}) {
            int w = (pixels + guiScale - 1) / guiScale, h = 1440 / guiScale;
            var f = TitleCoverFrame.at(w, h);
            assertTrue(f.wide());
            assertEquals(0, f.originY(), 0.5); // ceil-rounded GUI width at scale 3
            assertTrue(f.originX() + 770 * f.scale() >= w / 2.0);
            assertTrue(f.originX() + 1320 * f.scale() <= w);
            assertTrue((f.iconY() + 20) * f.scale() - 10 > 708 * f.scale()); // below Quit
            assertTrue((f.iconY() + 20) * f.scale() + 10 < h);
        }
    }
}
