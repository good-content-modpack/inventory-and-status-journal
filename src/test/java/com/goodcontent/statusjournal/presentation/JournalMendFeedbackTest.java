package com.goodcontent.statusjournal.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Native integration source contracts; not visual or human-pointer acceptance. */
class JournalMendFeedbackTest {
    private String client() throws Exception {
        return Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/JournalClient.java"));
    }
    @Test void bothWidthsUseTheSameLiveSubjectPresentationAndToggle() throws Exception {
        String source = client();
        assertTrue(source.contains("record.mend() ? List.of(select, mendAction(l.contentX(), l.y()+record.mendTop(), l.innerWidth())) : List.of(select)"));
        assertTrue(source.contains("body != null && MendUi.presentation(body).enabled()"));
        assertTrue(source.contains("var view = MendUi.presentation(body)"));
        assertTrue(source.contains("new Action(view.action()"));
        assertTrue(source.contains("view.enabled(), view.status()"));
        assertTrue(source.contains("if(a.enabled())a.run().run()"));
        assertTrue(source.contains("ifPresent(MendUi::toggle)"));
    }
    @Test void narrowWideAndUnavailableViewsShareProgressAndStatus() throws Exception {
        String source = client();
        assertTrue(source.contains("body == null ? \"Body syncing...\" : \"No injuries or maims\""));
        assertTrue(source.contains("view.active() ? \"Mending \" + Math.round(view.progress()*100) + \"%\" : \"Injured\""));
        assertTrue(source.contains("narrowText(g, mc, status, x, y+13, l.innerWidth()"));
        assertFalse(source.contains("MendUi.progress("));
        assertFalse(source.contains("body.treatmentSeconds() * maims"));
        assertTrue(source.contains("a.enabled() ? GREEN : FIELD"));
        assertTrue(source.contains("Component.literal(action.explanation())"));
    }
    @Test void screenLifecycleClearsFeedbackWithoutChangingNativeMenuAuthority() throws Exception {
        String source = client();
        int init = source.indexOf("public static void init(");
        int close = source.indexOf("public static void closing(");
        String opening = source.substring(init, source.indexOf("private static void warnFit", init));
        int newSession = opening.indexOf("if (!SESSION.enter(screen, player)) return;");
        assertTrue(newSession >= 0 && opening.indexOf("recordScroll=0") > newSession && opening.indexOf("MendUi.clear()") > newSession);
        String closing = source.substring(close, source.indexOf("void observeJournalSession", close));
        int endSession = closing.indexOf("if (!SESSION.end(event.getScreen())) return;");
        assertTrue(endSession >= 0 && closing.indexOf("MendUi.clear()") > endSession);
        assertTrue(source.contains("s instanceof InventoryScreen"));
        assertTrue(source.contains("top.theillusivec4.curios.client.gui.CuriosScreen"));
        assertFalse(source.contains("getMenu().slots"));
    }
}
