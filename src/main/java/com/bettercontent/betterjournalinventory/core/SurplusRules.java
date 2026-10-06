package com.bettercontent.betterjournalinventory.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The tiny quick-move delegation for the foreign-surface surplus block (bag
 * slots 27-71, which live outside the host menu's own quick-move ranges).
 * Everything else defers to the host menu's vanilla behavior.
 */
public final class SurplusRules {
    private SurplusRules() {}

    /**
     * Destination menu-slot order for a surplus source: hotbar first (vanilla
     * main-to-hotbar semantics), then the visible bag window for merging.
     */
    public static List<Integer> destinations(List<Integer> hotbarIds, List<Integer> windowIds) {
        List<Integer> targets = new ArrayList<>(hotbarIds.size() + windowIds.size());
        targets.addAll(hotbarIds);
        targets.addAll(windowIds);
        return targets;
    }

    /** Whether this slot id belongs to the surplus block. */
    public static boolean isSurplus(int slotId, int surplusStart, int surplusCount) {
        return surplusStart >= 0 && slotId >= surplusStart && slotId < surplusStart + surplusCount;
    }
}
