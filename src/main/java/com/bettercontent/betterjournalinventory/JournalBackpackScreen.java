package com.bettercontent.betterjournalinventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import com.bettercontent.betterdeathsdoor.client.ClientRevivalInput;
import com.bettercontent.betterdeathsdoor.network.BodyActionPacket;
import com.bettercontent.betterdeathsdoor.network.RevivalNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import net.p3pp3rf1y.sophisticatedbackpacks.client.KeybindHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import net.p3pp3rf1y.sophisticatedcore.client.gui.controls.WidgetBase;

/** The equipped backpack uses its native server menu inside the inventory journal. */
public final class JournalBackpackScreen extends BackpackScreen implements JournalResultOverlay {
    private static int BORDER = 0xff987750;
    private static int PAPER = 0xff182b26;
    private static int SLOT = 0xff263a30;
    private static int INK = 0xfff4e6c7;
    private static final ResourceLocation[] ARMOR_ICONS = {
        new ResourceLocation("item/empty_armor_slot_helmet"),
        new ResourceLocation("item/empty_armor_slot_chestplate"),
        new ResourceLocation("item/empty_armor_slot_leggings"),
        new ResourceLocation("item/empty_armor_slot_boots")
    };
    private static final ResourceLocation OFFHAND_ICON = new ResourceLocation("item/empty_armor_slot_shield");
    private int storageScrollRows;
    private boolean bodyViewOpened;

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
        for (var child : children()) {
            if (child instanceof AbstractWidget widget) {
                widget.visible = false;
                widget.active = false;
            } else if (child instanceof WidgetBase widget) {
                widget.setVisible(false);
            }
        }
        // Native backpack controls still consume clicks when hidden. The journal
        // draws its own controls and keeps only the menu's actual slots.
        clearWidgets();
        imageWidth = JournalClient.centerWidth(this);
        imageHeight = JournalClient.centerLayout(this).height();
        leftPos = (width - imageWidth) / 2;
        topPos = JournalClient.centerTop(this);
        positionSlots();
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

    private JournalClient.CenterLayout layout() { return JournalClient.centerLayout(this); }
    private int columns() { return layout().columns(); }
    private int gridX() { return (imageWidth - columns() * 20) / 2 + 1; }
    private int hotbarX() { return (imageWidth - 206) / 2; }
    private int hotbarIndex(int menuIndex) {
        int first = menu.getNumberOfStorageInventorySlots() + 27;
        return menuIndex >= first && menuIndex < first + 9 ? menuIndex - first : -1;
    }
    private JournalBackpackMenuAccess additions() { return (JournalBackpackMenuAccess) menu; }

    private void positionSlots() {
        var layout = layout();
        storageScrollRows = Math.max(0, Math.min(storageScrollRows, layout.storageRows() - layout.visibleStorageRows()));
        int columns = layout.columns();
        int storageX = (imageWidth - columns * 20) / 2 + 1;
        int storage = 0;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            int x = -2000, y = -2000;
            if (!JournalClient.showInventory(this)) {
                ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
                ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
                continue;
            }
            if (menu.isStorageInventorySlot(i)) {
                int row = storage / columns - storageScrollRows;
                if (row >= 0 && row < layout.visibleStorageRows()) {
                    x = storageX + storage % columns * 20;
                    y = layout.storageY() + row * 20;
                }
                storage++;
            } else if (hotbarIndex(i) >= 0) {
                int playerIndex = hotbarIndex(i);
                if (playerIndex >= 0 && playerIndex < 9) {
                    x = hotbarX() + playerIndex * 20;
                    y = layout.hotbarY();
                }
            } else if (additions().betterjournalinventory$isUnified()) {
                int result = additions().betterjournalinventory$craftResultSlot();
                if (i == result) { x = JournalClient.equipmentCraftX(imageWidth) + 40; y = layout.craftY() + 10; }
                else if (i >= result + 1 && i <= result + 4) {
                    int input = i - result - 1;
                    x = JournalClient.equipmentCraftX(imageWidth) + input % 2 * 20;
                    y = layout.craftY() + input / 2 * 20;
                } else if (i >= additions().betterjournalinventory$armorStart()
                    && i < additions().betterjournalinventory$armorStart() + 4) {
                    int armor = i - additions().betterjournalinventory$armorStart();
                    x = JournalClient.equipmentArmorX(imageWidth) + armor % 2 * 20;
                    y = layout.craftY() + armor / 2 * 20;
                } else if (i == additions().betterjournalinventory$offhandSlot()) {
                    x = hotbarX() + 193;
                    y = layout.hotbarY();
                }
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
        for (int i = 0; i < menu.upgradeSlots.size(); i++) {
            Slot slot = menu.upgradeSlots.get(i);
            boolean inventory = JournalClient.showInventory(this);
            int x = inventory ? storageX + i % columns * 20 : -2000;
            int y = inventory ? layout.upgradeY() + i / columns * 20 : -2000;
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
    }

    @Override
    public Slot findSlot(double mouseX, double mouseY) {
        for (Slot slot : menu.upgradeSlots) if (isHovering(slot, mouseX, mouseY)) return slot;
        for (Slot slot : menu.slots) if (isHovering(slot, mouseX, mouseY)) return slot;
        return null;
    }

    @Override
    protected boolean isHovering(Slot slot, double mouseX, double mouseY) {
        return slot.x >= 0 && slot.y >= 0 && slot.isActive()
            && mouseX >= leftPos + slot.x && mouseX < leftPos + slot.x + 16
            && mouseY >= topPos + slot.y && mouseY < topPos + slot.y + 16;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (JournalClient.showInventory(this) && (button == 0 || button == 1)) {
            positionSlots();
            Slot slot = findSlot(mouseX, mouseY);
            if (slot != null) {
                slotClicked(slot, slot.index, button, hasShiftDown() ? ClickType.QUICK_MOVE : ClickType.PICKUP);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ClickType type) {
        if (slot != null) slotId = slot.index;
        if (slot != null && menu.upgradeSlots.contains(slot))
            super.slotClicked(slot, slotId, button, type);
        else minecraft.gameMode.handleInventoryMouseClick(menu.containerId, slotId, button, type, minecraft.player);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        var layout = layout();
        int left = leftPos + gridX(), top = topPos + layout.storageY();
        if (JournalClient.showInventory(this) && layout.storageScrolls() && mouseX >= left && mouseX < left + columns() * 20
            && mouseY >= top && mouseY < top + layout.visibleStorageRows() * 20) {
            storageScrollRows = Math.max(0, Math.min(layout.storageRows() - layout.visibleStorageRows(),
                storageScrollRows - (int) Math.signum(delta)));
            positionSlots();
            return true;
        }
        return JournalClient.scrollNutrition(this, mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        BORDER = JournalClient.RULE; PAPER = JournalClient.PAPER;
        SLOT = JournalClient.FIELD; INK = JournalClient.INK;
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        int x = leftPos, y = topPos;
        graphics.fill(x, y, x + imageWidth, y + imageHeight, PAPER);
        graphics.fill(x, y, x + imageWidth, y + 2, BORDER);
        graphics.fill(x, y + imageHeight - 2, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x, y, x + 2, y + imageHeight, BORDER);
        graphics.fill(x + imageWidth - 2, y, x + imageWidth, y + imageHeight, BORDER);
        graphics.fill(x + 12, y + 20, x + imageWidth - 12, y + 21, BORDER);
        if (!JournalClient.showInventory(this)) {
            drawSlotFrames(graphics);
            return;
        }
        var layout = layout();
        graphics.fill(x + 12, y + layout.hotbarY() - 18, x + imageWidth - 12, y + layout.hotbarY() - 17, BORDER);
        graphics.fill(x + 12, y + layout.craftY() - 18, x + imageWidth - 12, y + layout.craftY() - 17, BORDER);
        drawSlotFrames(graphics);
    }

    private void drawSlotFrames(GuiGraphics graphics) {
        var layout = layout();
        for (Slot slot : menu.slots) {
            if (slot.x < 0 || slot.y < 0) continue;
            int sx = leftPos + slot.x - 1, sy = topPos + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, BORDER);
            boolean armor = slot.x >= JournalClient.equipmentArmorX(imageWidth)
                && slot.x < JournalClient.equipmentArmorX(imageWidth) + 40
                && slot.y >= layout.craftY() && slot.y < layout.craftY() + 40;
            boolean offhand = slot.x == hotbarX() + 193 && slot.y == layout.hotbarY();
            int fill = armor || offhand ? JournalClient.equipmentSlotFill() : SLOT;
            graphics.fill(sx + 2, sy + 2, sx + 16, sy + 16, fill);
            if (!slot.hasItem() && (armor || offhand)) {
                int armorIndex = (slot.y - layout.craftY()) / 20 * 2
                    + (slot.x - JournalClient.equipmentArmorX(imageWidth)) / 20;
                ResourceLocation icon = offhand ? OFFHAND_ICON : ARMOR_ICONS[armorIndex];
                graphics.blit(leftPos + slot.x, topPos + slot.y, 0, 16, 16,
                    minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(icon));
            }
        }
        for (Slot slot : menu.upgradeSlots) {
            if (slot.x < 0 || slot.y < 0) continue;
            int sx = leftPos + slot.x - 1, sy = topPos + slot.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, BORDER);
            graphics.fill(sx + 2, sy + 2, sx + 16, sy + 16, SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) && !JournalClient.showTools(this)) return;
        graphics.drawString(font, JournalClient.showTools(this) ? "INVENTORY / TOOLS" : "INVENTORY / EQUIPMENT", 12, 8, INK, false);
        if (!JournalClient.showInventory(this)) return;
        var layout = layout();
        graphics.drawString(font, "BACKPACK / " + menu.getNumberOfStorageInventorySlots() + " SLOTS", 16, layout.storageY() - 15, INK, false);
        if (layout.storageScrolls()) graphics.drawString(font,
            (storageScrollRows + 1) + "/" + (layout.storageRows() - layout.visibleStorageRows() + 1),
            imageWidth - 38, layout.storageY() - 15, INK, false);
        if (!menu.upgradeSlots.isEmpty()) graphics.drawString(font, "UPGRADES", 16, layout.upgradeY() - 13, INK, false);
        graphics.drawString(font, "HOTBAR", hotbarX(), layout.hotbarY() - 13, INK, false);
        graphics.drawString(font, "CRAFT", JournalClient.equipmentCraftX(imageWidth), layout.craftY() - 13, INK, false);
        graphics.drawString(font, "ARMOR", JournalClient.equipmentArmorX(imageWidth), layout.craftY() - 13, INK, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Sophisticated Backpacks may reapply its native slot layout while rendering.
        positionSlots();
        super.render(graphics, mouseX, mouseY, partialTick);
        positionSlots();
        // Its upgrade controls also paint over slot items. Re-stamp every
        // positioned slot at the journal layout on top of the native rendering.
        for (Slot slot : menu.slots) drawSlotItem(graphics, slot, mouseX, mouseY);
        for (Slot slot : menu.upgradeSlots) drawSlotItem(graphics, slot, mouseX, mouseY);
    }

    private void drawSlotItem(GuiGraphics graphics, Slot slot, int mouseX, int mouseY) {
        if (slot.x < 0 || slot.y < 0 || slot.getItem().isEmpty()) return;
        int x = leftPos + slot.x, y = topPos + slot.y;
        if (!menu.getCarried().isEmpty() && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) return;
        graphics.renderItem(slot.getItem(), x, y);
        graphics.renderItemDecorations(font, slot.getItem(), x, y);
    }

    @Override
    public void betterjournalinventory$drawCraftResultOnTop(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!JournalClient.showInventory(this) || !additions().betterjournalinventory$isUnified()) return;
        drawSlotItem(graphics, menu.slots.get(additions().betterjournalinventory$craftResultSlot()), mouseX, mouseY);
    }
}
