package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/** The journal keeps the real crafting, armor, offhand and hotbar menu slots interactive. */
public final class JournalInventoryScreen extends AbstractContainerScreen<net.minecraft.world.inventory.InventoryMenu> {
    private static final int BORDER = 0xffa48657;
    private static final int PAPER = 0xffefe3c4;
    private static final int SLOT = 0xfff9efd7;
    private static final int INK = 0xff254637;

    public JournalInventoryScreen(Player player) {
        super(player.inventoryMenu, player.getInventory(), Component.literal("Field Journal"));
        imageWidth = 218;
    }

    @Override
    protected void init() {
        imageHeight = height - 16;
        super.init();
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int x = -2000, y = -2000;
            if (i == 0) { x = 72; y = 195; }
            else if (i >= 1 && i <= 4) { x = 20 + ((i - 1) % 2) * 20; y = 185 + ((i - 1) / 2) * 20; }
            else if (i >= 5 && i <= 8) { x = 137; y = 176 + (i - 5) * 20; }
            else if (i >= 36 && i <= 44) { x = 8 + (i - 36) * 20; y = imageHeight - 68; }
            else if (i == 45) { x = 193; y = imageHeight - 68; }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PAPER);
        graphics.fill(x, y, x + imageWidth, y + 2, BORDER);
        graphics.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x, y, x + 2, y + imageHeight, BORDER);
        graphics.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 12, y + 20, x + imageWidth - 12, y + 21, BORDER);
        graphics.fill(x + 12, y + 158, x + imageWidth - 12, y + 159, BORDER);
        graphics.fill(x + 12, y + imageHeight - 91, x + imageWidth - 12, y + imageHeight - 90, BORDER);
        if (minecraft != null && minecraft.player != null)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x + imageWidth / 2, y + 150, 53,
                x + imageWidth / 2 - mouseX, y + 72 - mouseY, minecraft.player);
        for (int i = 0; i < menu.slots.size(); i++) {
            if (i >= 9 && i <= 35) continue;
            Slot slot = menu.slots.get(i);
            int sx = x + slot.x - 1, sy = y + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, BORDER);
            graphics.fill(sx + 2, sy + 2, sx + 16, sy + 16, SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, "INVENTORY / EQUIPMENT", 12, 8, INK, false);
        graphics.drawString(font, "CRAFT", 18, 167, INK, false);
        graphics.drawString(font, "ARMOR", 135, 166, INK, false);
        graphics.drawString(font, "HOTBAR", 8, imageHeight - 82, INK, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }
}
