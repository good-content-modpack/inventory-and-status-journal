package com.bettercontent.betterjournalinventory.core;

/** Minecraft-free grow-then-page journal presentation. All cells are menu-relative. */
public final class JournalPacking {
    public static final int WIDE_COLUMNS = 12, WIDE_WIDTH = 256;
    public static final int COMPACT_BREAKPOINT = WIDE_WIDTH + 496;
    public static final int PITCH = 20, SLOT_SIZE = 16;
    public static final Cell HIDDEN = new Cell(-2000, -2000);

    private JournalPacking() {}
    public record Cell(int x, int y) {
        public boolean contains(double px, double py) {
            return x >= 0 && y >= 0 && px >= x && px < x + SLOT_SIZE && py >= y && py < y + SLOT_SIZE;
        }
    }
    public record Viewport(int width, int left, int top, int panelHeight, boolean compact, Layout layout) {}

    public record Layout(int height, int preferredHeight, int columns, int curioColumns, int storageRows,
                         int storageY, int hotbarY, int craftY, int actionY,
                         int craftX, int armorX, int curiosX, int bagX, int hotbarX, int capacity, int pageSize) {
        /** Visible row-major cell. Call bagOnPage for a logical full-storage index. */
        public Cell bag(int visibleIndex) { return new Cell(bagX + visibleIndex % columns * PITCH, storageY + visibleIndex / columns * PITCH); }
        public Cell bagOnPage(int storageIndex, int firstVisible) {
            int local = storageIndex - firstVisible;
            return storageIndex < 0 || storageIndex >= capacity || local < 0 || local >= pageSize ? HIDDEN : bag(local);
        }
        public int hitStorage(double x, double y, int firstVisible) {
            for (int local = 0; local < Math.min(pageSize, capacity - firstVisible); local++)
                if (bag(local).contains(x, y)) return firstVisible + local;
            return -1;
        }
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

    /** Grow rows first, then wide center width if needed, and paginate only after viewport limits. */
    public static Viewport viewport(int screenWidth, int screenHeight, int storage, int curios) {
        boolean compact = compact(screenWidth);
        int height = panelHeight(screenWidth, screenHeight);
        int width = centerWidth(screenWidth);
        if (!compact && storage > 0) {
            int rows = rowBudget(height, curios, false);
            int neededColumns = (storage - 1) / rows + 1;
            int maximumColumns = Math.max(WIDE_COLUMNS, (screenWidth - 496 - 16) / PITCH);
            int columns = Math.min(maximumColumns, Math.max(WIDE_COLUMNS, neededColumns));
            width = Math.max(WIDE_WIDTH, 16 + columns * PITCH);
        }
        Layout layout = pack(width, height, storage, curios, compact);
        return new Viewport(width, (screenWidth - width) / 2,
            panelTop(screenWidth) + Math.max(0, (height - layout.height()) / 2), height, compact, layout);
    }

    private static int curioColumns(int curios, boolean compact) { return compact ? Math.max(6, (curios + 1) / 2) : 4; }
    private static int rowBudget(int panelHeight, int curios, boolean compact) {
        int equipmentRows = Math.max(2, (curios + curioColumns(curios, compact) - 1) / curioColumns(curios, compact));
        int base = compact ? 36 + 12 + 32 + (equipmentRows - 1) * PITCH + SLOT_SIZE + 4
            : 44 + 13 + 41 + equipmentRows * PITCH + 8 + 48;
        return Math.max(1, (panelHeight - base) / PITCH);
    }

    public static Layout pack(int width, int panelHeight, int storage, int curios, boolean compact) {
        if (storage < 0 || curios < 0 || curios > 24 || width < 218 || panelHeight < 1)
            throw new IllegalArgumentException("unsupported journal packing dimensions/capacity");
        int columns = compact || width > WIDE_WIDTH ? Math.max(1, (width - 16) / PITCH) : WIDE_COLUMNS;
        int curioColumns = curioColumns(curios, compact);
        int totalRows = storage == 0 ? 0 : (storage - 1) / columns + 1;
        int rows = Math.min(totalRows, rowBudget(panelHeight, curios, compact));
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
            (width - columns * PITCH) / 2 + 1, (width - 206) / 2, storage, Math.max(1, columns * rows));
    }
}
