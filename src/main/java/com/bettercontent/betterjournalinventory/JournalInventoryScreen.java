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
    private int backpackScrollRows;

    public JournalInventoryScreen(Player player) {
        super(player.inventoryMenu, player.getInventory(), Component.literal("Field Journal"));
        imageWidth = 218;
    }

    @Override
    protected void init() {
        imageWidth = JournalClient.centerWidth(this);
        imageHeight = JournalClient.panelHeight(this);
        super.init();
        topPos = JournalClient.panelTop(this);
        int craftY = 56;
        int hotbarY = JournalClient.hotbarY(imageHeight);
        int hotbarX = hotbarX();
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int x = -2000, y = -2000;
            if (JournalClient.showInventory(this)) {
                if (i == 0) { x = 78; y = craftY + 10; }
                else if (i >= 1 && i <= 4) { x = 18 + ((i - 1) % 2) * 20; y = craftY + ((i - 1) / 2) * 20; }
                else if (i >= 5 && i <= 8) {
                    x = imageWidth - 58 + ((i - 5) % 2) * 20;
                    y = craftY + ((i - 5) / 2) * 20;
                }
                else if (i >= 36 && i <= 44) { x = hotbarX + (i - 36) * 20; y = hotbarY; }
                else if (i == 45) { x = hotbarX + 193; y = hotbarY; }
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        int x = leftPos, y = topPos;
        int craftY = 56;
        int hotbarY = JournalClient.hotbarY(imageHeight);
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PAPER);
        graphics.fill(x, y, x + imageWidth, y + 2, BORDER);
        graphics.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x, y, x + 2, y + imageHeight, BORDER);
        graphics.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 12, y + 20, x + imageWidth - 12, y + 21, BORDER);
        if (JournalClient.showTools(this)) return;
        graphics.fill(x + 12, y + 111, x + imageWidth - 12, y + 112, BORDER);
        graphics.fill(x + 12, y + hotbarY - 23, x + imageWidth - 12, y + hotbarY - 22, BORDER);
        if (imageHeight >= 260 && minecraft != null && minecraft.player != null)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x + imageWidth / 2,
                y + 105, imageHeight < 400 ? 20 : 30,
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
        graphics.drawString(font, "CRAFT", 18, 39, INK, false);
        graphics.drawString(font, "ARMOR", imageWidth - 58, 39, INK, false);
        graphics.drawString(font, "HOTBAR", hotbarX(), JournalClient.hotbarY(imageHeight) - 14, INK, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderBackpackStorage(graphics, mouseX, mouseY);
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
        var bag = backpack();
        if (bag != null && JournalClient.showInventory(this) && mouseX >= leftPos + backpackGridLeft() && mouseX < leftPos + imageWidth - 8
            && mouseY >= backpackGridTop() - 19 && mouseY < backpackGridBottom()) {
            int rows = (bag.storageSlots() + backpackColumns() - 1) / backpackColumns();
            backpackScrollRows = Math.max(0, Math.min(Math.max(0, rows - backpackVisibleRows()),
                backpackScrollRows - (int) Math.signum(delta)));
            return true;
        }
        return JournalClient.scrollNutrition(this, mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    private EquippedBackpackView.Snapshot backpack() {
        return minecraft == null ? null : EquippedBackpackView.of(minecraft.player);
    }

    private int hotbarX() { return (imageWidth - 206) / 2; }
    private int backpackColumns() { return Math.max(10, (imageWidth - 16) / 20); }
    private int backpackGridLeft() { return (imageWidth - backpackColumns() * 20) / 2 + 1; }
    private int backpackGridTop() { return topPos + 134; }
    private int backpackGridBottom() { return topPos + JournalClient.curiosY(this) - 18; }
    private int backpackVisibleRows() { return Math.max(1, (backpackGridBottom() - backpackGridTop()) / 20); }

    private void renderBackpackStorage(GuiGraphics graphics, int mouseX, int mouseY) {
        var bag = backpack();
        if (bag == null || !JournalClient.showInventory(this)) return;
        int columns = backpackColumns();
        int rows = (bag.storageSlots() + columns - 1) / columns;
        backpackScrollRows = Math.max(0, Math.min(backpackScrollRows, Math.max(0, rows - backpackVisibleRows())));
        int left = leftPos + backpackGridLeft(), top = backpackGridTop(), bottom = backpackGridBottom();
        graphics.drawString(font, "BACKPACK / " + bag.storageSlots() + " SLOTS", leftPos + 16, top - 18, INK, false);
        graphics.drawString(font, (backpackScrollRows + 1) + "/" + Math.max(1, rows - backpackVisibleRows() + 1),
            leftPos + imageWidth - 34, top - 18, INK, false);
        graphics.enableScissor(left - 2, top - 2, leftPos + imageWidth - 8, bottom);
        ItemStackTooltip hovered = null;
        for (int slot = 0; slot < bag.storageSlots(); slot++) {
            int row = slot / columns - backpackScrollRows;
            if (row < 0 || row >= backpackVisibleRows()) continue;
            int sx = left + slot % columns * 20, sy = top + row * 20;
            graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, BORDER);
            graphics.fill(sx + 1, sy + 1, sx + 15, sy + 15, SLOT);
            var stack = bag.storageItem(slot);
            if (!stack.isEmpty()) {
                graphics.renderItem(stack, sx, sy);
                graphics.renderItemDecorations(font, stack, sx, sy);
                if (mouseX >= sx && mouseX < sx + 16 && mouseY >= sy && mouseY < sy + 16)
                    hovered = new ItemStackTooltip(stack, mouseX, mouseY);
            }
        }
        graphics.disableScissor();
        if (hovered != null) graphics.renderTooltip(font, hovered.stack(), hovered.x(), hovered.y());
    }

    private record ItemStackTooltip(net.minecraft.world.item.ItemStack stack, int x, int y) {}
}
