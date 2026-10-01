package com.bettercontent.betterjournalinventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import net.p3pp3rf1y.sophisticatedbackpacks.client.KeybindHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;

/** The equipped backpack uses its native server menu inside the inventory journal. */
public final class JournalBackpackScreen extends BackpackScreen {
    private static final int BORDER = 0xffa48657;
    private static final int PAPER = 0xffefe3c4;
    private static final int SLOT = 0xfff9efd7;
    private static final int INK = 0xff254637;

    public JournalBackpackScreen(BackpackContainer menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        var key = InputConstants.getKey(keyCode, scanCode);
        if (menu.isFirstLevelStorage() && (keyCode == 256 || minecraft.options.keyInventory.isActiveAndMatches(key)
            || KeybindHandler.BACKPACK_OPEN_KEYBIND.isActiveAndMatches(key))) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void init() {
        super.init();
        if (JournalClient.compact(this) && !JournalClient.showInventory(this)) {
            for (var child : children()) {
                if (child instanceof AbstractWidget widget) {
                    widget.visible = false;
                    widget.active = false;
                } else if (child instanceof WidgetBase widget) {
                    widget.setVisible(false);
                }
            }
        }
        imageWidth = JournalClient.centerWidth(this);
        imageHeight = JournalClient.panelHeight(this);
        leftPos = (width - imageWidth) / 2;
        topPos = JournalClient.panelTop(this);
        positionSlots();
    }

    private int columns() { return Math.max(10, (imageWidth - 16) / 20); }
    private int gridX() { return (imageWidth - columns() * 20) / 2 + 1; }
    private int hotbarX() { return (imageWidth - 206) / 2; }
    private JournalBackpackMenuAccess additions() { return (JournalBackpackMenuAccess) menu; }

    private void positionSlots() {
        int storage = 0, upgrade = 0;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int x = -2000, y = -2000;
            if (!JournalClient.showInventory(this)) {
                ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
                ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
                continue;
            }
            if (menu.isStorageInventorySlot(i)) {
                x = gridX() + storage % columns() * 20;
                y = 134 + storage / columns() * 20;
                storage++;
            } else if (menu.upgradeSlots.contains(slot)) {
                x = gridX() + upgrade * 20;
                y = 315;
                upgrade++;
            } else if (minecraft != null && minecraft.player != null
                && slot.container == minecraft.player.getInventory() && slot.getContainerSlot() < 9) {
                int playerIndex = slot.getContainerSlot();
                if (playerIndex >= 0 && playerIndex < 9) {
                    x = hotbarX() + playerIndex * 20;
                    y = JournalClient.hotbarY(imageHeight);
                }
            } else if (additions().betterjournalinventory$isUnified()) {
                int result = additions().betterjournalinventory$craftResultSlot();
                if (i == result) { x = 78; y = 66; }
                else if (i >= result + 1 && i <= result + 4) {
                    int input = i - result - 1;
                    x = 18 + input % 2 * 20;
                    y = 56 + input / 2 * 20;
                } else if (i >= additions().betterjournalinventory$armorStart()
                    && i < additions().betterjournalinventory$armorStart() + 4) {
                    int armor = i - additions().betterjournalinventory$armorStart();
                    x = imageWidth - 58 + armor % 2 * 20;
                    y = 56 + armor / 2 * 20;
                } else if (i == additions().betterjournalinventory$offhandSlot()) {
                    x = hotbarX() + 193;
                    y = JournalClient.hotbarY(imageHeight);
                }
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PAPER);
        graphics.fill(x, y, x + imageWidth, y + 2, BORDER);
        graphics.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x, y, x + 2, y + imageHeight, BORDER);
        graphics.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 12, y + 20, x + imageWidth - 12, y + 21, BORDER);
        if (!JournalClient.showInventory(this)) return;
        graphics.fill(x + 12, y + 111, x + imageWidth - 12, y + 112, BORDER);
        graphics.fill(x + 12, y + JournalClient.hotbarY(imageHeight) - 23,
            x + imageWidth - 12, y + JournalClient.hotbarY(imageHeight) - 22, BORDER);
        if (minecraft != null && minecraft.player != null)
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x + imageWidth / 2, y + 105, 30,
                x + imageWidth / 2 - mouseX, y + 72 - mouseY, minecraft.player);
        for (Slot slot : menu.slots) {
            if (slot.x < 0 || slot.y < 0) continue;
            int sx = x + slot.x - 1, sy = y + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, BORDER);
            graphics.fill(sx + 2, sy + 2, sx + 16, sy + 16, SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        graphics.drawString(font, JournalClient.showTools(this) ? "INVENTORY / TOOLS" : "INVENTORY / EQUIPMENT", 12, 8, INK, false);
        if (!JournalClient.showInventory(this)) return;
        graphics.drawString(font, "CRAFT", 18, 39, INK, false);
        graphics.drawString(font, "ARMOR", imageWidth - 58, 39, INK, false);
        graphics.drawString(font, "BACKPACK / " + menu.getNumberOfStorageInventorySlots() + " SLOTS", 16, 116, INK, false);
        graphics.drawString(font, "UPGRADES", 16, 300, INK, false);
        graphics.drawString(font, "HOTBAR", hotbarX(), JournalClient.hotbarY(imageHeight) - 14, INK, false);
    }
}
