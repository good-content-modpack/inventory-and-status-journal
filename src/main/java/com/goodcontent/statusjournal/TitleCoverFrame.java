package com.goodcontent.statusjournal;

/** Coordinates in the original 1440×900 journal button grid, mapped to the visible cover. */
record TitleCoverFrame(boolean wide, boolean narrow, double scale, double originX, double originY, int width, int height) {
    private static final int GAP = 2, EDGE = 4, ICON_SIZE = 20, FOOTER = 15;

    static TitleCoverFrame at(int width, int height) {
        boolean wide = width > height * 1.85;
        boolean narrow = width < height * 1.4;
        // Wide: centered 2150×900 safe area within 3200×900. Narrow: columns
        // [212, 1364) of the original. Both keep the crest at 73.5% of the page.
        int plateWidth = wide ? 3200 : narrow ? 1152 : 1440;
        double scale = Math.max(width / (double) plateWidth, height / 900.0);
        double pageOffset = wide ? (3200 - 2150) / 2.0 + (2150 - 1440) * .735 : narrow ? -212 : 0;
        return new TitleCoverFrame(wide, narrow, scale,
            (width - plateWidth * scale) / 2 + pageOffset * scale,
            (height - 900 * scale) / 2, width, height);
    }

    boolean fitsControls() {
        return width >= 2 * EDGE + 2 * ICON_SIZE + GAP && iconLimit() - EDGE >= 5 * (1 + GAP);
    }

    int left() {
        int authored = (int) Math.round(originX + 800 * scale);
        return Math.max(EDGE, Math.min(authored, width - EDGE - buttonWidth()));
    }

    int buttonWidth() {
        int preferred = Math.max(2 * ICON_SIZE + GAP, (int) Math.round(520 * scale));
        return Math.min(preferred, width - 2 * EDGE);
    }

    int buttonHeight() {
        int preferred = Math.max(20, Math.min(32, (int) Math.round(48 * scale)));
        int step = Math.max(1 + GAP, (int) Math.floor(70 * scale));
        return Math.min(Math.min(preferred, step - GAP), (iconLimit() - EDGE) / 5 - GAP);
    }

    private int rowStep() {
        int available = (iconLimit() - EDGE - buttonHeight() - GAP) / 4;
        return Math.min(Math.max(buttonHeight() + GAP, (int) Math.round(70 * scale)), available);
    }

    int rowTop(int row) {
        int authored = (int) Math.round(originY + 380 * scale + (Math.round(48 * scale) - buttonHeight()) / 2.0);
        int latest = iconLimit() - 4 * rowStep() - buttonHeight() - GAP;
        return Math.max(EDGE, Math.min(authored, latest)) + row * rowStep();
    }

    int iconY() { return 760; }
    private int iconLimit() { return height - FOOTER - ICON_SIZE; }

    int iconTop() {
        int authored = (int) Math.round(originY + (iconY() + 20) * scale - 10);
        return Math.max(rowTop(4) + buttonHeight() + GAP, Math.min(iconLimit(), authored));
    }
}
