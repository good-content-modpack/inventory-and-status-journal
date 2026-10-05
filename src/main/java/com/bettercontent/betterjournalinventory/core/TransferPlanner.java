package com.bettercontent.betterjournalinventory.core;

import java.util.ArrayList;
import java.util.List;

/**
 * The journal quick-move rule table, expressed over menu slot ids so it is
 * identical on both logical sides and unit-testable.
 *
 * <p>Rules (the bag plays the role the vanilla main grid used to play):
 * <ul>
 *   <li>container source &rarr; hotbar, then bag</li>
 *   <li>bag source &rarr; container region, then hotbar</li>
 *   <li>hotbar source &rarr; bag, then container region</li>
 *   <li>craft result / craft input &rarr; bag, then hotbar</li>
 *   <li>armor / offhand / curios &rarr; bag, then hotbar</li>
 *   <li>inert main-grid slots are never sources or destinations</li>
 *   <li>upgrade slots delegate to the host menu's own quick-move</li>
 * </ul>
 */
public final class TransferPlanner {
    private TransferPlanner() {}

    /** Destination slot ids in try order, or {@code null} to delegate to the host menu. */
    public static List<Integer> destinations(SurfacePlan plan, int sourceMenuIndex) {
        JournalRole source = plan.role(sourceMenuIndex);
        List<JournalRole> targets = switch (source) {
            case CONTAINER -> List.of(JournalRole.HOTBAR, JournalRole.BAG);
            case BAG -> List.of(JournalRole.CONTAINER, JournalRole.HOTBAR);
            case HOTBAR -> List.of(JournalRole.BAG, JournalRole.CONTAINER);
            case CRAFT_RESULT, CRAFT_INPUT, ARMOR, OFFHAND, CURIOS ->
                List.of(JournalRole.BAG, JournalRole.HOTBAR);
            default -> null;
        };
        if (targets == null) return null;
        List<Integer> destinations = new ArrayList<>();
        for (JournalRole target : targets)
            for (int index : SurfacePlanner.indices(plan, target))
                if (index != sourceMenuIndex) destinations.add(index);
        return destinations;
    }

    /** Whether quick-move on this slot must be handled by the host menu instead. */
    public static boolean delegatesToHost(SurfacePlan plan, int sourceMenuIndex) {
        JournalRole source = plan.role(sourceMenuIndex);
        return source == JournalRole.UPGRADE || source == JournalRole.UPGRADE_SETTINGS
            || source == JournalRole.MAIN || source == JournalRole.OTHER;
    }
}
