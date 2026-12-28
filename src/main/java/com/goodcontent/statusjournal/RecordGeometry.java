package com.goodcontent.statusjournal;

/** Record-local offsets shared by drawing, hit testing, tooltips and scroll bounds. */
record RecordGeometry(boolean narrow, int attributes, boolean mend) {
    static final int XP_TOP = 10, ATTRIBUTE_TOP = 32, POINTS_TOP = 46, PEAK_TOP = 59;
    static final int STAT_TOP = 75, STAT_ROW = 13;
    int columns() { return narrow ? 1 : 2; }
    int statY(int index) { return STAT_TOP + index / columns() * STAT_ROW; }
    JournalPanelLayout.Box statBox(int x, int y, int width, int index) {
        int column = width / columns();
        return new JournalPanelLayout.Box(x + index % columns() * column, y + statY(index), column, STAT_ROW - 1);
    }
    static JournalPanelLayout.Box nutritionMarker(int barX, int barY, int barWidth, float threshold) {
        return new JournalPanelLayout.Box(barX + Math.round(barWidth * threshold) - 1, barY - 3, 3, 10);
    }
    int stanceTop() { return statY(Math.max(0, Math.min(8, attributes) - 1)) + STAT_ROW + 5; }
    int bodyTop() { return stanceTop() + 27; }
    int mendTop() { return bodyTop() + 27; }
    int nutritionHeading() {
        return mend ? mendTop() + 18 + 10 : bodyTop() + 32;
    }
    int nutritionTop() { return nutritionHeading() + 15; }
    int rowHeight() { return narrow ? 16 : 20; }
    int contentHeight(int groups) { return nutritionTop() + Math.max(1, groups) * rowHeight() + 8; }
    static int xpFill(int width, float progress) {
        return Math.round(width * (Float.isFinite(progress) ? Math.max(0, Math.min(1, progress)) : 0));
    }
}
