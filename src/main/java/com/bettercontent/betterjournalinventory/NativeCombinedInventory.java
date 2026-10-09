package com.bettercontent.betterjournalinventory;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Client view predicate only; the server menu owns the transient component and slots. */
public final class NativeCombinedInventory {
    private NativeCombinedInventory() { }
    public static boolean isCombined(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container
            && container.getMenu() instanceof CombinedMenuAccess access
            && access.personalCrafting() != null;
    }
}
