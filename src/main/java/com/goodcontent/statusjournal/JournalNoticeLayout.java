package com.goodcontent.statusjournal;

/** Only an unobstructed single-row strip can hold the compact unsupported-layout notice. */
final class JournalNoticeLayout {
    private JournalNoticeLayout() {}

    static JournalPanelLayout.Box fit(int width, int nativeTop, int lineHeight) {
        int y = 4, height = lineHeight + 6;
        return width >= 52 && nativeTop >= y + height + 2
                ? new JournalPanelLayout.Box(16, y, width - 32, height)
                : new JournalPanelLayout.Box(0, 0, 0, 0);
    }
}
