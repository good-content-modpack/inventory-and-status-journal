package com.bettercontent.betterjournalinventory.core;

/**
 * Minimal description of one menu slot used by the pure surface planner.
 *
 * @param playerBacked    whether the slot reads the vanilla player {@code Inventory}
 * @param containerIndex  the slot's index inside its backing container
 * @param menuIndex       the slot's position in the menu's slot id space
 * @param result          whether the slot is a crafting result slot
 * @param hintedRole      explicit role for journal-owned slots, or {@code null} to derive it
 */
public record SlotRef(boolean playerBacked, int containerIndex, int menuIndex, boolean result,
                      JournalRole hintedRole) {
    public static SlotRef player(int containerIndex, int menuIndex) {
        return new SlotRef(true, containerIndex, menuIndex, false, null);
    }

    public static SlotRef container(int menuIndex) {
        return new SlotRef(false, -1, menuIndex, false, null);
    }

    public static SlotRef of(JournalRole role, int menuIndex) {
        return new SlotRef(false, -1, menuIndex, false, role);
    }
}
