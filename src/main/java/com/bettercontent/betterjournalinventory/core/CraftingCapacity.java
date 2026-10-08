package com.bettercontent.betterjournalinventory.core;

/** Pure, non-mutating preflight for one indivisible crafting result. */
public final class CraftingCapacity {
    private CraftingCapacity() {}

    public static int available(boolean accepts, boolean empty, boolean matching,
                                int occupied, int slotLimit, int itemLimit) {
        if (!accepts || (!empty && !matching)) return 0;
        if (occupied < 0) throw new IllegalArgumentException("negative target count");
        int limit = Math.max(0, Math.min(slotLimit, itemLimit));
        return empty ? limit : Math.max(0, limit - occupied);
    }

    /** Decrementing the required count avoids overflow even with enormous target limits. */
    public static boolean fits(int required, int... capacities) {
        if (required < 0) throw new IllegalArgumentException("negative result count");
        int remaining = required;
        for (int capacity : capacities) {
            remaining -= Math.min(remaining, Math.max(0, capacity));
            if (remaining == 0) return true;
        }
        return remaining == 0;
    }
}
