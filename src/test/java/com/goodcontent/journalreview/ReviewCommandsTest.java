package com.goodcontent.journalreview;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ReviewCommandsTest {
    @TempDir Path root;

    @Test void fixtureRootIsAnExplicitWritableDirectory() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> ReviewCommands.root(null));
        assertThrows(IllegalArgumentException.class, () -> ReviewCommands.root(" "));
        assertThrows(IOException.class, () -> ReviewCommands.root(root.resolve("missing").toString()));
        assertThrows(IOException.class, () -> ReviewCommands.root(Files.createFile(root.resolve("file")).toString()));
        assertEquals(root.toRealPath(), ReviewCommands.root(root.toString()));
    }

    @Test void invalidRequestDoesNotPoisonLaterRequestOnEitherSide() throws Exception {
        for (String side : new String[]{"client", "server"}) {
            for (String invalid : new String[]{"", "command\nother", "x".repeat(513)}) {
                ReviewCommands.write(root, side + ".request", invalid);
                assertThrows(IOException.class, () -> ReviewCommands.claim(root, side));
                assertNull(ReviewCommands.claim(root, side));
                ReviewCommands.write(root, side + ".request", "capture later_1\n");
                assertEquals("capture later_1", ReviewCommands.claim(root, side));
            }
        }
        assertTrue(ReviewCommands.captureName("later_1"));
        assertFalse(ReviewCommands.captureName("../other"));
        assertFalse(ReviewCommands.captureName("x".repeat(81)));
    }

    @Test void onlyOneClaimantConsumesAnAtomicallyPublishedCommand() throws Exception {
        var service = Executors.newFixedThreadPool(2);
        try {
            ReviewCommands.write(root, "server.request", "bag");
            var first = service.submit(() -> ReviewCommands.claim(root, "server"));
            var second = service.submit(() -> ReviewCommands.claim(root, "server"));
            String a = first.get(5, TimeUnit.SECONDS), b = second.get(5, TimeUnit.SECONDS);
            assertTrue("bag".equals(a) && b == null || "bag".equals(b) && a == null);
            ReviewCommands.write(root, "server.request", "no-bag");
            assertEquals("no-bag", ReviewCommands.claim(root, "server"));
        } finally { service.shutdownNow(); }
    }
}
