package com.bettercontent.journaltestsupport;

import java.util.ArrayList;
import java.util.List;

/** Independent fixture oracle: replay output placement and intervening container remainders. */
public final class CraftingExpectation {
    private CraftingExpectation() {}
    public record Stack(String key, int count, int maximum) {
        public Stack {
            if (count < 0 || maximum < 1) throw new IllegalArgumentException("invalid stack");
        }
        Stack withCount(int value) { return new Stack(key, value, maximum); }
        boolean empty() { return count == 0; }
    }

    public static int crafts(List<Stack> bag, List<Stack> hotbar, List<Stack> inputs,
                             List<Stack> remainders, Stack output, int attempts) {
        if (inputs.size() != remainders.size() || output.empty() || attempts < 0)
            throw new IllegalArgumentException("invalid recipe oracle inputs");
        var b = new ArrayList<>(bag); var h = new ArrayList<>(hotbar);
        var grid = new ArrayList<>(inputs);
        int crafted = 0;
        while (crafted < attempts) {
            var nextBag = new ArrayList<>(b); var nextHotbar = new ArrayList<>(h);
            int remaining = place(nextBag, output, output.count(), false);
            remaining = place(nextHotbar, output, remaining, false);
            if (remaining != 0) break; // Whole result must fit before consuming any input.
            b = nextBag; h = nextHotbar;
            for (int i = 0; i < grid.size(); i++) {
                Stack ingredient = grid.get(i), returned = remainders.get(i);
                if (!ingredient.empty()) grid.set(i, ingredient.withCount(ingredient.count() - 1));
                if (returned.empty()) continue;
                Stack left = grid.get(i);
                if (left.empty()) grid.set(i, returned);
                else if (left.key().equals(returned.key())) grid.set(i, left.withCount(left.count() + returned.count()));
                else {
                    // Vanilla inventory pickup merges hotbar then bag, before empty cells.
                    int n = place(h, returned, returned.count(), true);
                    n = place(b, returned, n, true);
                    n = empty(h, returned, n);
                    empty(b, returned, n); // Unplaced remainders are dropped, not an output destination.
                }
            }
            crafted++;
        }
        return crafted;
    }

    private static int place(List<Stack> cells, Stack item, int remaining, boolean mergeOnly) {
        for (int i = 0; i < cells.size() && remaining > 0; i++) {
            Stack cell = cells.get(i);
            if (!cell.empty() && cell.key().equals(item.key())) {
                int n = Math.min(remaining, Math.max(0, Math.min(cell.maximum(), item.maximum()) - cell.count()));
                cells.set(i, cell.withCount(cell.count() + n)); remaining -= n;
            }
        }
        return mergeOnly ? remaining : empty(cells, item, remaining);
    }
    private static int empty(List<Stack> cells, Stack item, int remaining) {
        for (int i = 0; i < cells.size() && remaining > 0; i++) if (cells.get(i).empty()) {
            int n = Math.min(remaining, Math.min(cells.get(i).maximum(), item.maximum()));
            cells.set(i, new Stack(item.key(), n, item.maximum())); remaining -= n;
        }
        return remaining;
    }
}
