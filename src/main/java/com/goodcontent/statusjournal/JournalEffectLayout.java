package com.goodcontent.statusjournal;

/** Pure upper-center geometry. Never moves the native menu to create presentation space. */
record JournalEffectLayout(Mode mode, JournalPanelLayout.Box box, int capacity) {
    enum Mode { EMPTY, ROWS, ICONS, UNSUPPORTED }
    static final int GAP = 8, ROW = 24, ICON = 18;
    static JournalEffectLayout fit(int screenWidth, int nativeLeft, int nativeRight, int nativeTop, int count) {
        int x = Math.max(GAP, nativeLeft), right = Math.min(screenWidth - GAP, nativeRight);
        int width = Math.max(0, right - x), available = nativeTop > 2 * GAP ? nativeTop - 2 * GAP : 0;
        if (count == 0) return new JournalEffectLayout(Mode.EMPTY, new JournalPanelLayout.Box(x, GAP, width, 0), 0);
        if (width >= 96 && available >= 2 * ROW) {
            int rows = Math.min(count, available / ROW), height = rows * ROW;
            return new JournalEffectLayout(Mode.ROWS, new JournalPanelLayout.Box(x, nativeTop - GAP - height, width, height), rows);
        }
        if (width >= ICON && available >= ICON)
            return new JournalEffectLayout(Mode.ICONS, new JournalPanelLayout.Box(x, nativeTop - GAP - ICON, width, ICON), width / ICON);
        // The same bounds account for protruding native widgets. Never draw or capture input
        // below that proven free strip when it is too short even for a diagnostic.
        int noticeHeight = 14;
        if (width >= 8 && available >= noticeHeight)
            return new JournalEffectLayout(Mode.UNSUPPORTED, new JournalPanelLayout.Box(x, nativeTop - GAP - noticeHeight, width, noticeHeight), 0);
        return new JournalEffectLayout(Mode.UNSUPPORTED, new JournalPanelLayout.Box(x, GAP, width, 0), 0);
    }
    int maxScroll(int count) { return mode == Mode.ROWS ? Math.max(0, count - capacity) : 0; }
}
