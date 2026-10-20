package com.bettercontent.betterjournalinventory;

/** Pure upper-center geometry. Never moves the native menu to create presentation space. */
record JournalEffectLayout(Mode mode, JournalPanelLayout.Box box, int capacity) {
    enum Mode { EMPTY, ROWS, ICONS, UNSUPPORTED }
    static final int GAP = 8, ROW = 24, ICON = 18;
    static JournalEffectLayout fit(int screenWidth, int nativeLeft, int nativeRight, int nativeTop, int count) {
        int x = Math.max(GAP, nativeLeft), right = Math.min(screenWidth - GAP, nativeRight);
        int width = Math.max(0, right - x), available = Math.max(0, nativeTop - 2 * GAP);
        if (count == 0) return new JournalEffectLayout(Mode.EMPTY, new JournalPanelLayout.Box(x, GAP, width, 0), 0);
        if (width >= 96 && available >= 2 * ROW) {
            int rows = Math.min(count, available / ROW), height = rows * ROW;
            return new JournalEffectLayout(Mode.ROWS, new JournalPanelLayout.Box(x, nativeTop - GAP - height, width, height), rows);
        }
        if (width >= ICON && available >= ICON)
            return new JournalEffectLayout(Mode.ICONS, new JournalPanelLayout.Box(x, nativeTop - GAP - ICON, width, ICON), width / ICON);
        // Diagnostic only: keep a nonempty hover target even when the native frame is off-screen.
        int noticeWidth = Math.max(1, Math.min(Math.max(ICON, width), screenWidth - 2 * GAP));
        int noticeX = Math.max(0, Math.min(x, screenWidth - GAP - noticeWidth));
        return new JournalEffectLayout(Mode.UNSUPPORTED, new JournalPanelLayout.Box(noticeX, GAP, noticeWidth, ICON), 0);
    }
    int maxScroll(int count) { return mode == Mode.ROWS ? Math.max(0, count - capacity) : 0; }
}
