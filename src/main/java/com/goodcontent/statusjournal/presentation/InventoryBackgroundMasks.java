package com.goodcontent.statusjournal.presentation;

import com.goodcontent.statusjournal.JournalPalette;
import java.util.Map;

/** Explicit native 256px sheets only. Resolve the mask once before walking pixels. */
public final class InventoryBackgroundMasks {
    @FunctionalInterface
    interface Mask {
        boolean background(int x, int y);

        default int transform(int x, int y, int abgr) {
            if ((abgr >>> 24) == 0 || !background(x, y)) return abgr;
            int r = abgr & 255, g = (abgr >>> 8) & 255, b = (abgr >>> 16) & 255;
            if (JournalPalette.isChromeRgb((r << 16) | (g << 8) | b)) return abgr;
            double l = (.2126 * r + .7152 * g + .0722 * b) / 255.;
            int rgb = l > .95 ? JournalPalette.BORDER : l < .12 ? JournalPalette.BACKGROUND
                    : l < .65 ? JournalPalette.SURFACE : JournalPalette.BACKGROUND;
            return (abgr & 0xff000000) | ((rgb & 255) << 16) | (rgb & 0xff00) | ((rgb >>> 16) & 255);
        }
    }

    private static final Mask WHOLE_SHEET = (x, y) -> true;
    private static final Map<String, Mask> MASKS = Map.ofEntries(
        Map.entry("minecraft:textures/gui/widgets.png", (x, y) -> rect(x, y, 0, 46, 200, 60)),
        Map.entry("minecraft:textures/gui/container/inventory.png", (x, y) -> rect(x, y, 0, 0, 176, 166) && !rect(x, y, 134, 24, 22, 20)),
        Map.entry("minecraft:textures/gui/recipe_book.png", (x, y) -> rect(x, y, 0, 0, 147, 166)),
        Map.entry("curios:textures/gui/inventory.png", (x, y) -> rect(x, y, 0, 0, 48, 156) || rect(x, y, 94, 0, 44, 156)),
        Map.entry("curios:textures/gui/inventory_revamp.png", (x, y) -> rect(x, y, 0, 0, 30, 164) || rect(x, y, 92, 0, 30, 164)),
        Map.entry("sophisticatedcore:textures/gui/gui_controls.png", (x, y) -> rect(x, y, 128, 0, 128, 256)
            || rect(x, y, 0, 0, 28, 198) || rect(x, y, 28, 100, 99, 27) || rect(x, y, 28, 146, 82, 56) || rect(x, y, 86, 25, 30, 30)),
        Map.entry("sophisticatedcore:textures/gui/slots_background.png", WHOLE_SHEET),
        Map.entry("sophisticatedcore:textures/gui/storage_background_9.png", WHOLE_SHEET),
        Map.entry("sophisticatedcore:textures/gui/storage_background_9_wider.png", WHOLE_SHEET),
        Map.entry("sophisticatedcore:textures/gui/storage_background_12.png", WHOLE_SHEET),
        Map.entry("sophisticatedcore:textures/gui/storage_background_12_wider.png", WHOLE_SHEET)
    );

    private InventoryBackgroundMasks() {}

    static Mask find(String id) { return MASKS.get(id); }
    private static boolean rect(int x, int y, int left, int top, int width, int height) {
        return x >= left && y >= top && x < left + width && y < top + height;
    }
    public static boolean known(String id, int width, int height) { return width == 256 && height == 256 && find(id) != null; }
    public static boolean background(String id, int x, int y) {
        Mask mask = find(id);
        return mask != null && mask.background(x, y);
    }
    public static int transform(String id, int width, int height, int x, int y, int abgr) {
        if (width != 256 || height != 256) return abgr;
        Mask mask = find(id);
        return mask == null ? abgr : mask.transform(x, y, abgr);
    }
}
