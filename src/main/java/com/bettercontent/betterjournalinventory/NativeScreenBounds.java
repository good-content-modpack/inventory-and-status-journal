package com.bettercontent.betterjournalinventory;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Read-only decoration extent; never changes native menu slots, origins, or dimensions. */
public final class NativeScreenBounds {
    private NativeScreenBounds() {}
    /** Native Curios V2 draws its frame eight pixels left of the first negative slot. */
    public static int curiosDecorationLeft(int guiLeft, int slotX) { return guiLeft + slotX - 8; }
    public static int occupiedTop(AbstractContainerScreen<?> screen) {
        int top = screen.getGuiTop();
        for (var slot : screen.getMenu().slots) if (slot.isActive())
            top = Math.min(top, screen.getGuiTop() + slot.y - 1);
        return top;
    }
    public static int curiosDecorationLeft(AbstractContainerScreen<?> screen) {
        int left = screen.getGuiLeft();
        for (var slot : screen.getMenu().slots) if (slot.isActive() && slot.x < 0)
            left = Math.min(left, curiosDecorationLeft(screen.getGuiLeft(), slot.x));
        return left;
    }
}
