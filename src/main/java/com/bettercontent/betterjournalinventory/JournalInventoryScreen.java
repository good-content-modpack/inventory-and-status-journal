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
        imageHeight = JournalClient.panelHeight(this);
        super.init();
        topPos = JournalClient.panelTop(this);
        int craftY = JournalClient.craftY(imageHeight);
        int hotbarY = JournalClient.hotbarY(imageHeight);
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int x = -2000, y = -2000;
            if (JournalClient.showInventory(this)) {
                if (i == 0) { x = 72; y = craftY + 10; }
                else if (i >= 1 && i <= 4) { x = 20 + ((i - 1) % 2) * 20; y = craftY + ((i - 1) / 2) * 20; }
                else if (i >= 5 && i <= 8) { x = 137; y = craftY - 9 + (i - 5) * 20; }
                else if (i >= 36 && i <= 44) { x = 8 + (i - 36) * 20; y = hotbarY; }
                else if (i == 45) { x = 193; y = hotbarY; }
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        int x = leftPos, y = topPos;
        int craftY = JournalClient.craftY(imageHeight);
        int hotbarY = JournalClient.hotbarY(imageHeight);
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PAPER);
        graphics.fill(x, y, x + imageWidth, y + 2, BORDER);
        graphics.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x, y, x + 2, y + imageHeight, BORDER);
        graphics.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 12, y + 20, x + imageWidth - 12, y + 21, BORDER);
        if (JournalClient.showTools(this)) return;
        graphics.fill(x + 12, y + craftY - 27, x + imageWidth - 12, y + craftY - 26, BORDER);
        graphics.fill(x + 12, y + hotbarY - 23, x + imageWidth - 12, y + hotbarY - 22, BORDER);
        if (imageHeight >= 260 && minecraft != null && minecraft.player != null)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x + imageWidth / 2, y + craftY - 35,
                imageHeight < 400 ? 29 : Math.max(22, Math.min(53, (craftY - 35) / 2)),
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
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        graphics.drawString(font, "INVENTORY / EQUIPMENT", 12, 8, INK, false);
        if (JournalClient.showTools(this)) return;
        graphics.drawString(font, "CRAFT", 18, JournalClient.craftY(imageHeight) - 18, INK, false);
        graphics.drawString(font, "ARMOR", 135, JournalClient.craftY(imageHeight) - 19, INK, false);
        graphics.drawString(font, "HOTBAR", 8, JournalClient.hotbarY(imageHeight) - 14, INK, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        // Some screen overlays render after the menu slots. Keep the real result
        // stack visible on top while retaining InventoryMenu's normal click logic.
        if (JournalClient.showInventory(this) && menu.getSlot(0).hasItem()) {
            var result = menu.getSlot(0);
            graphics.renderItem(result.getItem(), leftPos + result.x, topPos + result.y);
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return JournalClient.scrollNutrition(this, mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }
}
