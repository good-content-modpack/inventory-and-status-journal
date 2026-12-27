package com.goodcontent.statusjournal;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JournalScreenSessionTest {
    @Test void rebuildOfTheSameScreenDoesNotCreateAnotherSession() {
        var session = new JournalScreenSession();
        Object screen = new Object(), player = new Object();
        assertTrue(session.enter(screen, player));
        assertFalse(session.enter(screen, player));
        assertFalse(session.observe(screen, player));
        assertFalse(session.end(new Object()), "A retired screen cannot clear the live session");
        assertTrue(session.matches(screen, player));
    }

    @Test void departureAndPlayerReplacementCannotReuseTheOldSession() {
        var session = new JournalScreenSession();
        Object screen = new Object(), player = new Object(), replacement = new Object();
        assertTrue(session.enter(screen, player));
        assertFalse(session.matches(screen, replacement));
        assertTrue(session.observe(screen, replacement));
        assertTrue(session.enter(screen, replacement));
        assertTrue(session.end(screen));
        assertTrue(session.enter(screen, replacement));
        assertTrue(session.observe(null, replacement));
        assertTrue(session.enter(screen, replacement));
    }
}
