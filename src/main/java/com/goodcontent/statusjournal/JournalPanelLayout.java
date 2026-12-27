package com.goodcontent.statusjournal;

/** Immutable GUI-only layout. Native occupied geometry, never arbitrary overlay widgets. */
public record JournalPanelLayout(boolean supported, int minimumWidth, int minimumHeight,
        Box record, Box emi, boolean narrow) {
    public record Box(int x, int y, int width, int height) {
        public int right() { return x + width; }
        public boolean contains(double px, double py) { return px >= x && px < right() && py >= y && py < y + height; }
    }
    /** The record frame consumes input; only this inset draws or activates its contents. */
    static Box recordViewport(Box panel) {
        int inset = 3;
        return new Box(panel.x() + inset, panel.y() + inset,
                Math.max(0, panel.width() - 2 * inset), Math.max(0, panel.height() - 2 * inset));
    }
    public static final int GAP = 8, RECORD_MIN = 112, EMI_MIN = 96, MAX = 300;
    public static JournalPanelLayout fit(int width, int height, int nativeLeft, int nativeRight, int nativeBottom) {
        int occupied = nativeRight - nativeLeft;
        int requiredWidth = occupied + RECORD_MIN + EMI_MIN + 4 * GAP;
        int requiredHeight = Math.max(216, nativeBottom + GAP);
        int recordWidth = Math.min(MAX, nativeLeft - 2 * GAP);
        int emiWidth = Math.min(MAX, width - nativeRight - 2 * GAP);
        boolean supported = recordWidth >= RECORD_MIN && emiWidth >= EMI_MIN && height >= requiredHeight;
        // An off-centre native menu may need more room than a centred menu of the same size.
        requiredWidth = Math.max(requiredWidth, width + 2 * Math.max(Math.max(0, RECORD_MIN - recordWidth), Math.max(0, EMI_MIN - emiWidth)));
        return new JournalPanelLayout(supported, requiredWidth, requiredHeight,
            // Keep the outer edges fixed even when panel widths hit MAX on wide screens.
            new Box(GAP, GAP, Math.max(0, recordWidth), Math.max(0, height - 2 * GAP)),
            new Box(width - GAP - Math.max(0, emiWidth), GAP, Math.max(0, emiWidth), Math.max(0, height - 2 * GAP)), recordWidth < 260);
    }
}
