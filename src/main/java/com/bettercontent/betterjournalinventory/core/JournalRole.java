package com.bettercontent.betterjournalinventory.core;

/** The role a menu slot plays on a journal-treated inventory surface. */
public enum JournalRole {
    HOTBAR,
    /** The inert, completely hidden vanilla main inventory grid (indices 9-35). */
    MAIN,
    /** Equipped-backpack storage (journal panels or the backpack menu's own grid). */
    BAG,
    /** The host surface's own storage region (chest, machine, and similar). */
    CONTAINER,
    CRAFT_RESULT,
    CRAFT_INPUT,
    ARMOR,
    OFFHAND,
    CURIOS,
    UPGRADE,
    UPGRADE_SETTINGS,
    OTHER
}
