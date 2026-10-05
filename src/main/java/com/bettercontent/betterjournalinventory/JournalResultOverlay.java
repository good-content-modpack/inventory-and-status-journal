package com.bettercontent.betterjournalinventory;

import net.minecraft.client.gui.GuiGraphics;

/** Journal menus whose crafting result must outlive late-drawn screen overlays. */
public interface JournalResultOverlay {
    void betterjournalinventory$drawCraftResultOnTop(GuiGraphics graphics, int mouseX, int mouseY);
}
