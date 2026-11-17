package com.bettercontent.betterjournalinventory;

/** Single source of Journal-owned colors (ARGB). External item/aspect/status colors remain native. */
public final class JournalPalette {
    public static final int BACKGROUND = 0xff0d1513;
    public static final int SURFACE = 0xff1d2a24;
    public static final int TEXT = 0xffe9f4eb;
    public static final int EMERALD = 0xff38d996;
    public static final int LIME = 0xffa9df6b;
    public static final int TANGERINE = 0xffff9748;
    public static final int AMBER = 0xffefc36a;
    public static final int ULTRAVIOLET = 0xffab8aff;
    public static final int SAPPHIRE = 0xff739dff;
    public static final int ORCHID = 0xffea7ccb;

    // Cool framing and headings dominate; warm accents are reserved for warnings.
    public static final int BORDER = SAPPHIRE;
    public static final int HEADING = ORCHID;
    public static final int SELECTION = ULTRAVIOLET;
    public static final int PROGRESS = EMERALD;
    public static final int WARNING = TANGERINE;
    public static final int MUTED_TEXT = blend(SURFACE, TEXT, .70);
    public static final int SELECTED_SURFACE = blend(SURFACE, SELECTION, .25);
    public static final int HOVER_SURFACE = blend(SURFACE, ORCHID, .18);
    public static final int BUTTON_OVERLAY = withAlpha(SURFACE, 0xcc);
    public static final int ARTWORK_OVERLAY = withAlpha(BACKGROUND, 0x59);

    private JournalPalette() {}

    public static int withAlpha(int color, int alpha) {
        return ((alpha & 255) << 24) | (color & 0x00ffffff);
    }

    private static int blend(int from, int to, double amount) {
        int result = 0xff000000;
        for (int shift : new int[]{16, 8, 0}) {
            result |= (int)Math.round(((from >>> shift) & 255) * (1 - amount)
                + ((to >>> shift) & 255) * amount) << shift;
        }
        return result;
    }
}
