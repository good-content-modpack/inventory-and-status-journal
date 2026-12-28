package com.goodcontent.statusjournal;

/** Lines reserved for a header/footer are subtracted before allocating effect rows. */
record EffectTooltipPage(int from, int to, int index, int count) {
    static EffectTooltipPage select(int effects, int requested, int height, int lineHeight, int headerLines) {
        int rows = Math.max(1, (height - 24) / Math.max(1, lineHeight) - headerLines - 1);
        int pages = Math.max(1, (effects + rows - 1) / rows);
        int index = Math.max(0, Math.min(requested, pages - 1));
        int first = index * rows;
        return new EffectTooltipPage(first, Math.min(effects, first + rows), index, pages);
    }
}
