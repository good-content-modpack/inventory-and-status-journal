package com.bettercontent.betterjournalinventory;

/** Presentation inputs only; EMI owns exclusions, ScreenSpace capacity and item rendering. */
public record NativeEmiRowBudget(int totalRows, int favoriteRows) {
    public static final int TOP_MARGIN = 4;
    private static final int ROW = 18, SUBPANEL_GAPS = 6;

    public static NativeEmiRowBudget fit(int guiHeight, int searchY, int bottomMargin) {
        // Search begins at searchY+4, is 12px high and EMI excludes a 1px border.
        // The native grid follows that exclusion, the relative margin and header.
        int gridTop = headerBottom(searchY) + TOP_MARGIN + ROW;
        int total = Math.max(0, (guiHeight - gridTop - bottomMargin - SUBPANEL_GAPS) / ROW);
        return new NativeEmiRowBudget(total, Math.max(1, total / 4));
    }

    public static int headerBottom(int searchY) { return searchY + 4 + 12 + 1; }

    public int indexRows() { return Math.max(0, totalRows - 1 - favoriteRows); }
    public boolean fits() { return indexRows() >= 1 && favoriteRows >= 1; }
}
