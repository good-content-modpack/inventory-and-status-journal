package com.bettercontent.betterjournalinventory.core;

import java.util.List;

/** Surplus-only paging outside a native host's bounds. No native aliases or controls are moved. */
public final class ForeignStoragePacking {
    private static final int HEADER = 36, MARGIN = 4, GAP = 8;
    private ForeignStoragePacking() {}
    public record Rect(int x, int y, int width, int height) {
        public boolean contains(double px, double py) {
            return width > 0 && height > 0 && px >= x && px < x + width && py >= y && py < y + height;
        }
        public boolean overlaps(Rect other) {
            return width > 0 && height > 0 && other.width > 0 && other.height > 0
                && x < other.x + other.width && x + width > other.x
                && y < other.y + other.height && y + height > other.y;
        }
    }
    public record Layout(Rect panel, int columns, int rows, int pageSize, boolean limited, Rect pager) {
        public JournalPacking.Cell cell(int local) {
            if (limited || local < 0 || local >= pageSize) return JournalPacking.HIDDEN;
            return new JournalPacking.Cell(panel.x + 8 + local % columns * 20, panel.y + HEADER + local / columns * 20);
        }
        public Rect previous() { return new Rect(pager.x + 8, pager.y + 20, 14, 12); }
        public Rect next() { return new Rect(pager.x + pager.width - 22, pager.y + 20, 14, 12); }
    }
    public static Layout plan(int screenWidth, int screenHeight, Rect host, int capacity) {
        if (capacity < 0) throw new IllegalArgumentException("negative foreign capacity");
        List<Rect> regions = List.of(
            new Rect(MARGIN, MARGIN, Math.max(0, host.x - GAP - MARGIN), screenHeight - 2 * MARGIN),
            new Rect(host.x + host.width + GAP, MARGIN, Math.max(0, screenWidth - MARGIN - host.x - host.width - GAP), screenHeight - 2 * MARGIN),
            new Rect(MARGIN, MARGIN, screenWidth - 2 * MARGIN, Math.max(0, host.y - GAP - MARGIN)),
            new Rect(MARGIN, host.y + host.height + GAP, screenWidth - 2 * MARGIN,
                Math.max(0, screenHeight - MARGIN - host.y - host.height - GAP)));
        Layout best = null;
        for (Rect region : regions) {
            int maxColumns = (region.width - 16) / 20;
            int maxRows = (region.height - HEADER - 4) / 20;
            if (maxColumns < 1 || maxRows < 1) continue;
            int neededColumns = capacity == 0 ? 1 : (capacity - 1) / maxRows + 1;
            int columns = Math.min(maxColumns, Math.max(Math.min(12, maxColumns), neededColumns));
            int rows = Math.min(maxRows, Math.max(1, capacity == 0 ? 1 : (capacity - 1) / columns + 1));
            int width = 16 + columns * 20, height = HEADER + rows * 20 + 4;
            Rect panel = new Rect(region.x + (region.width - width) / 2, region.y + (region.height - height) / 2, width, height);
            Layout candidate = new Layout(panel, columns, rows, columns * rows, false, panel);
            if (best == null || candidate.pageSize > best.pageSize) best = candidate;
        }
        if (best != null) return best;
        // Explicit limitation, never silently cover a native button/slot. Show reachable controls
        // in a free header band if possible; no fake cells are painted in a zero-room layout.
        for (Rect region : regions) if (region.width >= 80 && region.height >= HEADER) {
            Rect pager = new Rect(region.x + (region.width - 80) / 2, region.y, 80, HEADER);
            return new Layout(new Rect(0, 0, 0, 0), 0, 0, 1, true, pager);
        }
        return new Layout(new Rect(0, 0, 0, 0), 0, 0, 1, true, new Rect(0, 0, 0, 0));
    }
}
