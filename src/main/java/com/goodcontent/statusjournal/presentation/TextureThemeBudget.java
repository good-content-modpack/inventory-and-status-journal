package com.goodcontent.statusjournal.presentation;

/** Hold admitted textures until reload rather than repeatedly decoding an over-budget working set. */
final class TextureThemeBudget {
    private static final long TOTAL = 64L * 1024 * 1024;
    // Mandatory 256px allowlisted sheets fit independently of arbitrary optional packs.
    private static final long MANDATORY = 4L * 1024 * 1024;
    private long mandatory, optional;

    boolean fits(boolean required, long size) {
        return size > 0 && size <= (required ? MANDATORY - mandatory : TOTAL - MANDATORY - optional);
    }
    void record(boolean required, long size) {
        if (!fits(required, size)) throw new IllegalArgumentException("Theme texture exceeds available capacity");
        if (required) mandatory += size;
        else optional += size;
    }
    void reset() { mandatory = optional = 0; }
}
