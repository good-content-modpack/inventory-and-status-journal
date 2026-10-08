package com.bettercontent.betterjournalinventory.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Pinned EMI inventory-handler layout: shaped 3x3 indices versus compact shapeless inputs. */
public final class EmiCraftingTargets {
    private EmiCraftingTargets() {}

    public static <T> List<T> forRecipe(List<T> physicalGrid, boolean shapeless) {
        if (physicalGrid.size() != 4) throw new IllegalArgumentException("journal requires four physical crafting cells");
        if (shapeless) return new ArrayList<>(physicalGrid);
        // Null means no destination for EMI's missing third column/bottom row.
        // List.of deliberately cannot be used: it rejects the required nullable holes.
        return Arrays.asList(physicalGrid.get(0), physicalGrid.get(1), null,
            physicalGrid.get(2), physicalGrid.get(3), null, null, null, null);
    }
}
