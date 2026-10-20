package com.bettercontent.betterjournalinventory;

/** Record-local offsets shared by drawing, hit testing, tooltips and scroll bounds. */
final class RecordGeometry {
    static final int XP_TOP = 30;
    static final int ATTRIBUTE_TOP = 74;
    static final int POINTS_TOP = 87;
    static final int PEAK_TOP = 100;
    static final int CONTENT_SHIFT = 53;
    static int afterHeader(int originalOffset) { return originalOffset + CONTENT_SHIFT; }
    static int nutritionRowHeight(int panelHeight, int aspects) {
        return Math.max(14, Math.min(20, (panelHeight - 300 - CONTENT_SHIFT) / aspects));
    }
    static int nutritionTop(boolean narrow) { return afterHeader(narrow ? 310 : 190); }
    static int modelTop(boolean narrow, int aspects, int rowHeight) {
        return afterHeader(narrow ? 318 + aspects * 34 : 198 + aspects * rowHeight);
    }
    static int contentHeight(boolean narrow, int aspects, int rowHeight) {
        return modelTop(narrow, aspects, rowHeight) + 90 + 12;
    }
    static int healthTop(int bodyTop, boolean narrow, int injuryHeight) {
        return bodyTop + (narrow ? injuryHeight + 20 : 0);
    }
    static int injuryContentHeight(int bodyTop, boolean narrow, int injuryHeight) {
        return Math.max(healthTop(bodyTop, narrow, injuryHeight) + 102, bodyTop + injuryHeight + 16);
    }
    static int xpFill(int width, float progress) {
        return Math.round(width * (Float.isFinite(progress) ? Math.max(0, Math.min(1, progress)) : 0));
    }
    private RecordGeometry() {}
}
