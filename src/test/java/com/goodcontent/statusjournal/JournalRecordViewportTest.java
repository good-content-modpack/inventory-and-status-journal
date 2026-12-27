package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class JournalRecordViewportTest {
    @Test void clippedRowsCannotBeActivatedThroughAnyBorder() {
        var panel = new JournalPanelLayout.Box(8, 8, 112, 200);
        var viewport = JournalPanelLayout.recordViewport(panel);
        double[][] clipped = {{10, 25}, {117, 25}, {25, 10}, {25, 205}};
        for (var p : clipped) {
            assertTrue(panel.contains(p[0], p[1]), "Frame still absorbs the click");
            assertFalse(viewport.contains(p[0], p[1]), "Clipped content cannot activate");
        }
        assertTrue(viewport.contains(11, 11));
        assertTrue(viewport.contains(116, 204));
    }

    @Test void drawAndClickShareTheViewportBeforeResolvingScrolledActions() throws Exception {
        String client = Files.readString(Path.of("src/main/java/com/goodcontent/statusjournal/JournalClient.java"));
        assertTrue(client.contains("g.enableScissor(viewport.x(),viewport.y(),viewport.right(),viewport.y()+viewport.height())"));
        int click = client.indexOf("void click(ScreenEvent.MouseButtonPressed.Pre e)");
        int consume = client.indexOf("e.setCanceled(true); // Panel whitespace", click);
        int viewport = client.indexOf("if(!l.viewport().contains(e.getMouseX(),e.getMouseY()))return;", consume);
        int scroll = client.indexOf("double y=e.getMouseY()+recordScroll;", viewport);
        int allocate = client.indexOf("allocate(defs.get(i))", scroll);
        assertTrue(click >= 0 && consume > click && viewport > consume && scroll > viewport && allocate > scroll);
    }
}
