package com.bettercontent.betterjournalinventory.core;

/** Minecraft-free journal slot packing. Coordinates are MENU-relative, never screen-relative. */
public final class JournalPacking {
    public static final int WIDE_COLUMNS = 12;
    public static final int WIDE_WIDTH = 256;
    public static final int COMPACT_BREAKPOINT = WIDE_WIDTH + 496;
    public static final int PITCH = 20;
    public static final int SLOT_SIZE = 16;

    private JournalPacking() {}

    public record Cell(int x, int y) {}

    public record Layout(int height, int preferredHeight, int columns, int curioColumns, int storageRows,
                         int storageY, int hotbarY, int craftY, int actionY,
                         int craftX, int armorX, int curiosX, int bagX, int hotbarX) {
        public Cell bag(int index) { return new Cell(bagX + index % columns * PITCH, storageY + index / columns * PITCH); }
        public Cell hotbar(int index) { return new Cell(hotbarX + index * PITCH, hotbarY); }
        public Cell offhand() { return new Cell(hotbarX + 193, hotbarY); }
        public Cell input(int index) { return new Cell(craftX + index % 2 * PITCH, craftY + index / 2 * PITCH); }
        public Cell result() { return new Cell(craftX + 40, craftY + 10); }
        public Cell armor(int index) { return new Cell(armorX + index % 2 * PITCH, craftY + index / 2 * PITCH); }
        public Cell curio(int index) { return new Cell(curiosX + index % curioColumns * PITCH, craftY + index / curioColumns * PITCH); }
        public boolean toolsPage(int panelHeight) { return preferredHeight > panelHeight; }
        public int controlsY(boolean toolsPage) { return toolsPage ? 32 : actionY; }
    }

    public static boolean compact(int screenWidth) { return screenWidth < COMPACT_BREAKPOINT; }
    public static int centerWidth(int screenWidth) { return compact(screenWidth) ? screenWidth - 16 : WIDE_WIDTH; }
    public static int panelTop(int screenWidth) { return compact(screenWidth) ? 32 : 8; }
    public static int panelHeight(int screenWidth, int screenHeight) { return screenHeight - (compact(screenWidth) ? 40 : 16); }

    public static Layout pack(int width, int panelHeight, int storage, int curios, boolean compact) {
        if (storage < 0 || storage > 72 || curios < 0 || curios > 24 || width < 218 || panelHeight < 1)
            throw new IllegalArgumentException("unsupported journal packing dimensions/capacity");
        int columns = compact ? Math.max(1, (width - 16) / PITCH) : WIDE_COLUMNS;
        int curioColumns = compact ? Math.max(6, (curios + 1) / 2) : 4;
        int rows = (storage + columns - 1) / columns;
        int equipmentRows = Math.max(2, (curios + curioColumns - 1) / curioColumns);
        int storageY = rows == 0 ? 0 : compact ? 36 : 44;
        int cursor = rows == 0 ? 25 : storageY + rows * PITCH;
        int hotbarY = cursor + (compact ? 12 : 13);
        int craftY = hotbarY + (compact ? 32 : 41);
        int actionY = craftY + equipmentRows * PITCH + 8;
        int preferred = actionY + (storage > 0 ? 48 : 26);
        int equipmentWidth = 110 + curioColumns * PITCH;
        int craftX = (width - equipmentWidth) / 2;
        return new Layout(Math.min(panelHeight, preferred), preferred, columns, curioColumns, rows,
            storageY, hotbarY, craftY, actionY, craftX, craftX + 65, craftX + 110,
            (width - columns * PITCH) / 2 + 1, (width - 206) / 2);
    }
}
