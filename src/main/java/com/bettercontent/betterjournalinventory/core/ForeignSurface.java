package com.bettercontent.betterjournalinventory.core;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Decides whether a foreign container menu gets the surplus bag block: the
 * menu must present the standard player grid (unique hotbar 0-8 and main 9-35
 * container indices over the player inventory) so the journal chrome can treat
 * the player region as the bag window. Anything exotic stays fully native.
 */
public final class ForeignSurface {
    /** Menu class name fragments that always stay native. Extend per diagnosis. */
    private static final Set<String> DENYLIST = Set.of();

    private ForeignSurface() {}

    public static boolean supports(String menuClassName, List<int[]> playerSlots) {
        return supports(menuClassName, playerSlots, DENYLIST);
    }

    /** @param playerSlots one {containerIndex, menuIndex} pair per player-inventory-backed slot */
    public static boolean supports(String menuClassName, List<int[]> playerSlots, Set<String> denylist) {
        if (menuClassName != null)
            for (String denied : denylist) if (menuClassName.contains(denied)) return false;
        Set<Integer> seen = new HashSet<>();
        boolean[] hotbar = new boolean[9];
        boolean[] main = new boolean[27];
        for (int[] pair : playerSlots) {
            int containerIndex = pair[0];
            if (containerIndex >= 0 && containerIndex < 9) {
                if (hotbar[containerIndex]) return false;
                hotbar[containerIndex] = true;
            } else if (containerIndex >= 9 && containerIndex < 36) {
                if (main[containerIndex - 9]) return false;
                main[containerIndex - 9] = true;
            } else if (containerIndex > 40) {
                return false;
            }
            if (!seen.add(containerIndex)) return false;
        }
        for (boolean slot : hotbar) if (!slot) return false;
        for (boolean slot : main) if (!slot) return false;
        return true;
    }
}
