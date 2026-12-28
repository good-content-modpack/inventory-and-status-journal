package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JournalNoticeTest {
    @Test void smallWindowNoticeCannotOverlapLiveSlotsOrProtrudingWidgets() {
        var notice = JournalNoticeLayout.fit(320, 37, 9);
        assertTrue(notice.height() > 0);
        assertTrue(notice.y() + notice.height() < 37);
        assertFalse(notice.contains(130, 45)); // native armor slot
        assertEquals(0, JournalNoticeLayout.fit(320, 16, 9).height());
        assertEquals(0, JournalNoticeLayout.fit(30, 37, 9).height());
    }

    @Test void allThirtyEffectsFitIntoReachablePagesAt240Pixels() {
        for (int header : new int[]{0, 1, 3}) {
            var first = EffectTooltipPage.select(30, 0, 240, 10, header);
            assertEquals(0, first.from());
            assertTrue(first.count() > 1);
            assertTrue((first.to() + header + 1) * 10 <= 240 - 24);
            int next = 0;
            for (int i = 0; i < first.count(); i++) {
                var page = EffectTooltipPage.select(30, i, 240, 10, header);
                assertEquals(next, page.from());
                next = page.to();
            }
            assertEquals(30, next);
            assertEquals(30, EffectTooltipPage.select(30, 100, 240, 10, header).to());
        }
    }
}
