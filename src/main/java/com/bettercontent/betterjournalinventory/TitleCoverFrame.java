package com.bettercontent.betterjournalinventory;

/** Coordinates in the original 1440×900 journal button grid, mapped to the visible cover. */
record TitleCoverFrame(boolean wide, double scale, double originX, double originY, int iconY) {
    static TitleCoverFrame at(int width, int height, boolean hasAdaptiveCover) {
        boolean wide = hasAdaptiveCover && width > height * 1.85;
        // Wide plate: 3200×900 reference units, with a centered 2150×900 (43:18)
        // safe area. The crest/wordmark is centered at 73.5% of that safe area.
        int plateWidth = wide ? 3200 : 1440;
        double scale = Math.max(width / (double) plateWidth, height / 900.0);
        double pageOffset = wide ? (3200 - 2150) / 2.0 + (2150 - 1440) * .735 : 0;
        return new TitleCoverFrame(wide, scale,
            (width - plateWidth * scale) / 2 + pageOffset * scale,
            (height - 900 * scale) / 2,
            !wide && width * 10 > height * 18 ? 690 : 760);
    }
}
