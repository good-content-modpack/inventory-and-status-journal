package com.goodcontent.statusjournal;

/** A native screen may reinitialize its widgets without opening another journal session. */
final class JournalScreenSession {
    private Object screen;
    private Object player;

    boolean enter(Object nextScreen, Object nextPlayer) {
        if (screen == nextScreen && player == nextPlayer) return false;
        screen = nextScreen;
        player = nextPlayer;
        return true;
    }

    boolean matches(Object currentScreen, Object currentPlayer) {
        return screen != null && screen == currentScreen && player == currentPlayer;
    }

    boolean end(Object closingScreen) {
        if (screen == null || screen != closingScreen) return false;
        clear();
        return true;
    }

    boolean observe(Object currentScreen, Object currentPlayer) {
        if (screen == null || matches(currentScreen, currentPlayer)) return false;
        clear();
        return true;
    }

    private void clear() { screen = null; player = null; }
}
