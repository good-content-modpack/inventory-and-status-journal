package com.bettercontent.journalui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/** The ordinary player inventory uses the same paper-and-slot center as backpacks. */
public final class JournalInventoryScreen extends InventoryScreen {
    public JournalInventoryScreen(Player player) {
        super(player);
        imageWidth = 176;
        imageHeight = 166;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos - 10, y = topPos - 13;
        graphics.fill(x, y, x + imageWidth + 20, y + imageHeight + 26, 0xffeadfc5);
        graphics.fill(x, y, x + imageWidth + 20, y + 2, 0xffa88d5f);
        graphics.fill(x, y + imageHeight + 24, x + imageWidth + 20, y + imageHeight + 26, 0xffa88d5f);
        graphics.fill(x, y, x + 2, y + imageHeight + 26, 0xffa88d5f);
        graphics.fill(x + imageWidth + 18, y, x + imageWidth + 20, y + imageHeight + 26, 0xffa88d5f);
        for (Slot slot : menu.slots) {
            if (slot.x < 0 || slot.y < 0 || slot.x + 18 > imageWidth || slot.y + 18 > imageHeight) continue;
            int sx = leftPos + slot.x - 1, sy = topPos + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xffbca77f);
            graphics.fill(sx + 2, sy + 2, sx + 16, sy + 16, 0xfff5ead1);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, "PACK / INVENTORY", 7, -8, 0xff254637, false);
        graphics.drawString(font, "CRAFTING", 98, 7, 0xff5e6244, false);
    }
}
