package com.bettercontent.betterjournalinventory;

import com.bettercontent.gameplaynotices.BetterUiTheme;

/** Journal-facing names for the shared GUI palette. Item/aspect/status colors remain native. */
public final class JournalPalette {
    public static final int BACKGROUND = BetterUiTheme.BACKGROUND, SURFACE = BetterUiTheme.SURFACE, TEXT = BetterUiTheme.TEXT;
    public static final int EMERALD = BetterUiTheme.EMERALD, LIME = BetterUiTheme.LIME, TANGERINE = BetterUiTheme.TANGERINE,
        AMBER = BetterUiTheme.AMBER, ULTRAVIOLET = BetterUiTheme.ULTRAVIOLET, SAPPHIRE = BetterUiTheme.SAPPHIRE, ORCHID = BetterUiTheme.ORCHID;
    public static final int BORDER = BetterUiTheme.BORDER, HEADING = BetterUiTheme.HEADING, SELECTION = BetterUiTheme.SELECTION,
        PROGRESS = BetterUiTheme.PROGRESS, WARNING = TANGERINE;
    public static final int MUTED_TEXT = BetterUiTheme.MUTED_TEXT, SELECTED_SURFACE = BetterUiTheme.SELECTED_SURFACE,
        HOVER_SURFACE = BetterUiTheme.HOVER_SURFACE;
    public static final int BUTTON_OVERLAY = withAlpha(SURFACE, 0xcc);
    public static final int ARTWORK_OVERLAY = withAlpha(BACKGROUND, 0x59);

    private JournalPalette() {}

    public static int withAlpha(int color, int alpha) {
        return BetterUiTheme.withAlpha(color, alpha);
    }

    /** Only authored chrome colors. Do not classify arbitrary colored icons as background. */
    public static boolean isChromeRgb(int rgb) {
        int c = rgb | 0xff000000;
        return c == BACKGROUND || c == SURFACE || c == TEXT || c == MUTED_TEXT || c == BORDER
            || c == SELECTION || c == SELECTED_SURFACE || c == HOVER_SURFACE;
    }
}
