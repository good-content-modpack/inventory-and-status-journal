package com.bettercontent.betterjournalinventory;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Read-only decoration extent; never changes native menu slots, origins, or dimensions. */
public final class NativeScreenBounds {
    private NativeScreenBounds() {}
    public static int curiosDecorationLeft(AbstractContainerScreen<?> screen) {
        int left = screen.getGuiLeft();
        for (var slot : screen.getMenu().slots) if (slot.isActive() && slot.x < 0)
            left = Math.min(left, CombinedInventoryLayout.nativeDecorationLeft(screen.getGuiLeft(), slot.x));
        return left;
    }
}
