package com.bettercontent.betterjournalinventory;

/** Menu-local selection only: restored GUI visibility is not a new user selection. */
public final class InitialPersonalCraftingSelection {
    private boolean initialized;
    public int afterScreenInitialization(int explicitSelection) {
        if (initialized) return explicitSelection;
        initialized = true;
        return -1;
    }
}
