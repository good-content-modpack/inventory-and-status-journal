package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import com.bettercontent.betterdeathsdoor.client.ClientRevivalInput;
import com.bettercontent.betterdeathsdoor.network.BodyActionPacket;
import com.bettercontent.betterdeathsdoor.network.RevivalNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;

/** The journal keeps the real crafting, armor, offhand and hotbar menu slots interactive. */
public final class JournalInventoryScreen extends AbstractContainerScreen<net.minecraft.world.inventory.InventoryMenu>
    implements JournalResultOverlay {
    private static int BORDER = 0xff987750;
    private static int PAPER = 0xff182b26;
    private static int SLOT = 0xff263a30;
    private static int INK = 0xfff4e6c7;
    private int backpackScrollRows;
    private boolean bodyViewOpened;

    public JournalInventoryScreen(Player player) {
        super(player.inventoryMenu, player.getInventory(), Component.literal("Field Journal"));
        imageWidth = 218;
    }

    @Override
    protected void init() {
        imageWidth = JournalClient.centerWidth(this);
        imageHeight = JournalClient.centerLayout(this).height();
        super.init();
        topPos = JournalClient.centerTop(this);
        var layout = JournalClient.centerLayout(this);
        int hotbarX = hotbarX();
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int x = -2000, y = -2000;
            if (JournalClient.showInventory(this)) {
                if (i == 0) { x = JournalClient.equipmentCraftX(imageWidth) + 40; y = layout.craftY() + 10; }
                else if (i >= 1 && i <= 4) { x = JournalClient.equipmentCraftX(imageWidth) + ((i - 1) % 2) * 20; y = layout.craftY() + ((i - 1) / 2) * 20; }
                else if (i >= 5 && i <= 8) {
                    x = JournalClient.equipmentArmorX(imageWidth) + ((i - 5) % 2) * 20;
                    y = layout.craftY() + ((i - 5) / 2) * 20;
                }
                else if (i >= 36 && i <= 44) { x = hotbarX + (i - 36) * 20; y = layout.hotbarY(); }
                else if (i == 45) { x = hotbarX + 193; y = layout.hotbarY(); }
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
        if (!bodyViewOpened) { ClientRevivalInput.openOwnBody(); bodyViewOpened = true; }
    }

    @Override
    public void removed() {
        bodyViewOpened = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.getConnection() != null)
            RevivalNetwork.CHANNEL.sendToServer(new BodyActionPacket(mc.player.getUUID(), BodyActionPacket.CLOSE));
        super.removed();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        BORDER = JournalClient.RULE; PAPER = JournalClient.PAPER;
        SLOT = JournalClient.FIELD; INK = JournalClient.INK;
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        int x = leftPos, y = topPos;
        var layout = JournalClient.centerLayout(this);
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PAPER);
        graphics.fill(x, y, x + imageWidth, y + 2, BORDER);
        graphics.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x, y, x + 2, y + imageHeight, BORDER);
        graphics.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 12, y + 20, x + imageWidth - 12, y + 21, BORDER);
        if (JournalClient.showTools(this)) return;
        graphics.fill(x + 12, y + layout.hotbarY() - 18, x + imageWidth - 12, y + layout.hotbarY() - 17, BORDER);
        graphics.fill(x + 12, y + layout.craftY() - 18, x + imageWidth - 12, y + layout.craftY() - 17, BORDER);
        for (int i = 0; i < menu.slots.size(); i++) {
            if (i >= 9 && i <= 35) continue;
            Slot slot = menu.slots.get(i);
            int sx = x + slot.x - 1, sy = y + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, BORDER);
            graphics.fill(sx + 2, sy + 2, sx + 16, sy + 16,
                i >= 5 && i <= 8 || i == 45 ? JournalClient.equipmentSlotFill() : SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        graphics.drawString(font, "INVENTORY / EQUIPMENT", 12, 8, INK, false);
        if (JournalClient.showTools(this)) return;
        var layout = JournalClient.centerLayout(this);
        graphics.drawString(font, "HOTBAR", hotbarX(), layout.hotbarY() - 13, INK, false);
        graphics.drawString(font, "CRAFT", JournalClient.equipmentCraftX(imageWidth), layout.craftY() - 13, INK, false);
        graphics.drawString(font, "ARMOR", JournalClient.equipmentArmorX(imageWidth), layout.craftY() - 13, INK, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderBackpackStorage(graphics, mouseX, mouseY);
        renderTooltip(graphics, mouseX, mouseY);
    }

    /**
     * Some screen overlays render after the menu slots and hide the result stack.
     * JournalClient re-stamps it after every overlay while retaining
     * InventoryMenu's normal click logic.
     */
    @Override
    public void betterjournalinventory$drawCraftResultOnTop(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this)) return;
        Slot result = menu.getSlot(0);
        if (result.x < 0 || result.y < 0 || !result.hasItem()) return;
        int x = leftPos + result.x, y = topPos + result.y;
        if (!menu.getCarried().isEmpty() && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return;
        graphics.renderItem(result.getItem(), x, y);
        graphics.renderItemDecorations(font, result.getItem(), x, y);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        var bag = backpack();
        var layout = JournalClient.centerLayout(this);
        if (bag != null && JournalClient.showInventory(this) && mouseX >= leftPos + backpackGridLeft() && mouseX < leftPos + imageWidth - 8
            && mouseY >= backpackGridTop() - 19 && mouseY < backpackGridBottom()) {
            backpackScrollRows = Math.max(0, Math.min(Math.max(0, layout.storageRows() - layout.visibleStorageRows()),
                backpackScrollRows - (int) Math.signum(delta)));
            return true;
        }
        return JournalClient.scrollNutrition(this, mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    private EquippedBackpackView.Snapshot backpack() {
        return minecraft == null ? null : EquippedBackpackView.of(minecraft.player);
    }

    private int hotbarX() { return (imageWidth - 206) / 2; }
    private int backpackColumns() { return JournalClient.centerLayout(this).columns(); }
    private int backpackGridLeft() { return (imageWidth - backpackColumns() * 20) / 2 + 1; }
    private int backpackGridTop() { return topPos + JournalClient.centerLayout(this).storageY(); }
    private int backpackGridBottom() { return backpackGridTop() + JournalClient.centerLayout(this).visibleStorageRows() * 20; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int slot = bagSlotAt(mouseX,mouseY);
        if (slot >= 0 && (button == 0 || button == 1)) {
            if (Screen.hasShiftDown()) PortableClientState.transfer(false, slot);
            else PortableClientState.beginDrag(slot,button);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (PortableClientState.dragging(button)) {
            PortableClientState.addDrag(bagSlotAt(mouseX,mouseY));
            return true;
        }
        return super.mouseDragged(mouseX,mouseY,button,dragX,dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (PortableClientState.dragging(button)) {
            PortableClientState.addDrag(bagSlotAt(mouseX,mouseY));
            PortableClientState.endDrag(button);
            return true;
        }
        return super.mouseReleased(mouseX,mouseY,button);
    }

    int bagSlotAt(double mouseX, double mouseY) {
        var bag = backpack();
        if (bag == null || bag.id() == null || !bag.id().equals(PortableClientState.id())
            || !JournalClient.showInventory(this)) return -1;
        int left = leftPos + backpackGridLeft(), top = backpackGridTop();
        int col = (int) (mouseX - left) / 20, row = (int) (mouseY - top) / 20;
        int slot = (row + backpackScrollRows) * backpackColumns() + col;
        return mouseX >= left && mouseY >= top && col >= 0 && col < backpackColumns()
            && row >= 0 && row < JournalClient.centerLayout(this).visibleStorageRows()
            && (mouseX - left) % 20 < 16 && (mouseY - top) % 20 < 16
            && slot >= 0 && slot < bag.storageSlots() ? slot : -1;
    }

    private void renderBackpackStorage(GuiGraphics graphics, int mouseX, int mouseY) {
        var bag = backpack();
        if (bag == null || !JournalClient.showInventory(this)) return;
        int columns = backpackColumns();
        var layout = JournalClient.centerLayout(this);
        int rows = layout.storageRows();
        backpackScrollRows = Math.max(0, Math.min(backpackScrollRows, Math.max(0, rows - layout.visibleStorageRows())));
        int left = leftPos + backpackGridLeft(), top = backpackGridTop(), bottom = backpackGridBottom();
        graphics.drawString(font, "BACKPACK / " + bag.storageSlots() + " SLOTS", leftPos + 16, top - 15, INK, false);
        if (layout.storageScrolls()) graphics.drawString(font, (backpackScrollRows + 1) + "/" + (rows - layout.visibleStorageRows() + 1),
            leftPos + imageWidth - 34, top - 15, INK, false);
        graphics.enableScissor(left - 2, top - 2, leftPos + imageWidth - 8, bottom);
        ItemStackTooltip hovered = null;
        for (int slot = 0; slot < bag.storageSlots(); slot++) {
            int row = slot / columns - backpackScrollRows;
            if (row < 0 || row >= layout.visibleStorageRows()) continue;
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
