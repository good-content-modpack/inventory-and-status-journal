package com.goodcontent.statusjournal;

/** Coordinates in the original 1440×900 journal button grid, mapped to the visible cover. */
record TitleCoverFrame(boolean wide, boolean narrow, double scale, double originX, double originY, int height) {
    static TitleCoverFrame at(int width, int height, boolean hasAdaptiveCover) {
        boolean wide = hasAdaptiveCover && width > height * 1.85;
        boolean narrow = hasAdaptiveCover && width < height * 1.4;
        // Wide: centered 2150×900 safe area within 3200×900. Narrow: columns
        // [212, 1364) of the original. Both keep the crest at 73.5% of the page.
        int plateWidth = wide ? 3200 : narrow ? 1152 : 1440;
        double scale = Math.max(width / (double) plateWidth, height / 900.0);
        double pageOffset = wide ? (3200 - 2150) / 2.0 + (2150 - 1440) * .735 : narrow ? -212 : 0;
        return new TitleCoverFrame(wide, narrow, scale,
            (width - plateWidth * scale) / 2 + pageOffset * scale,
            (height - 900 * scale) / 2, height);
    }

    int left() { return (int) Math.round(originX + 800 * scale); }
    int buttonWidth() { return (int) Math.round(520 * scale); }

    int buttonHeight() {
        // Leave at least two GUI pixels between rows, even at maximum GUI scale.
        int preferred = Math.max(20, Math.min(32, (int) Math.round(48 * scale)));
        return Math.min(preferred, (int) Math.floor(70 * scale) - 2);
    }

    int rowTop(int row) {
        return (int) Math.round(originY + (380 + 70 * row) * scale
                + (Math.round(48 * scale) - buttonHeight()) / 2.0);
    }

    int iconY() { return 760; }

    int iconTop() {
        // The live copyright link occupies the bottom 12 GUI pixels.
        return Math.min(height - 35, (int) Math.round(originY + (iconY() + 20) * scale - 10));
    }
}
