package com.bettercontent.betterjournalinventory.presentation;

import org.junit.jupiter.api.Test;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

/** Native integration source contracts; not visual or human-pointer acceptance. */
class JournalMendFeedbackTest {
    private String client() throws Exception {
        return Files.readString(Path.of("src/main/java/com/bettercontent/betterjournalinventory/JournalClient.java"));
    }
    @Test void bothWidthsUseTheSameLiveSubjectPresentationAndToggle() throws Exception {
        String source = client();
        assertTrue(source.contains("mendAction(l.contentX(),l.y()+healthTop(l)+63,l.innerWidth())"));
        assertTrue(source.contains("mendAction(l.secondX(),l.y()+modelTop(l)+63,Math.min(92,l.columnWidth()))"));
        assertTrue(source.contains("var view = MendUi.presentation(body)"));
        assertTrue(source.contains("new Action(view.action()"));
        assertTrue(source.contains("view.enabled(), view.detail() + \" / \" + view.status()"));
        assertTrue(source.contains("if(a.enabled())a.run().run()"));
        assertTrue(source.contains("ifPresent(MendUi::toggle)"));
    }
    @Test void narrowWideAndUnavailableViewsShareProgressAndStatus() throws Exception {
        String source = client();
        assertTrue(source.contains("MendUi.progress(g, mc.font, body.orElse(null), x, bodyY+39, width)"));
        assertTrue(source.contains("MendUi.progress(g, mc.font, body, x, y + 14, width)"));
        assertTrue(source.contains("MendUi.progress(g, mc.font, null, x, y + 14, width)"));
        assertFalse(source.contains("body.treatmentSeconds() * maims"));
        assertTrue(source.contains("a.enabled() ? GREEN : FIELD"));
        assertTrue(source.contains("Component.literal(action.explanation())"));
    }
    @Test void screenLifecycleClearsFeedbackWithoutChangingNativeMenuAuthority() throws Exception {
        String source = client();
        int init = source.indexOf("public static void init(");
        int close = source.indexOf("public static void closing(");
        assertTrue(source.substring(init, source.indexOf("private static void warnFit", init)).contains("MendUi.clear()"));
        assertTrue(source.substring(close, source.indexOf("private record Action", close)).contains("MendUi.clear()"));
        assertTrue(source.contains("s instanceof InventoryScreen"));
        assertTrue(source.contains("top.theillusivec4.curios.client.gui.CuriosScreen"));
        assertFalse(source.contains("getMenu().slots"));
    }
}
