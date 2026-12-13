package com.bettercontent.betterjournalinventory;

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
