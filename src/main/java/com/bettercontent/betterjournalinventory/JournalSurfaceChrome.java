package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Presentation chrome for foreign container screens: the bag window rides on
 * the menu's own (bag-backed) player-main slots and the fixed surplus block,
 * both repositioned beside the native storage; the native player-grid artwork
 * is covered completely. All interaction is vanilla menu behavior on those
 * real slots. Exotic menus keep their full native layout plus a warning.
 */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalSurfaceChrome {
    private static final int COLUMNS = JournalClient.BAG_COLUMNS;
    private static final int WIDTH = COLUMNS * 20 + 16;

    private JournalSurfaceChrome() {}

    private static AbstractContainerScreen<?> host(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container
            && !(screen instanceof JournalInventoryScreen)
            && !(screen instanceof net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen)
            ? container : null;
    }

    private record Layout(int x, int y) {}

    private static Layout panelLayout(AbstractContainerScreen<?> screen, int rows) {
        int height = 45 + rows * 20;
        int left = screen.getGuiLeft() - WIDTH - 8;
        int right = screen.getGuiLeft() + screen.getXSize() + 8;
        int x = left >= 4 ? left : right + WIDTH <= screen.width - 4 ? right : screen.width - WIDTH - 4;
        return new Layout(x, Math.max(4, (screen.height - height) / 2));
    }

    private static int bagCapacity() {
        var player = Minecraft.getInstance().player;
        var bag = player == null ? null : EquippedBackpackView.of(player);
        return bag == null ? 0 : Math.min(bag.storageSlots(), JournalMenu.BAG_COUNT);
    }

    @SubscribeEvent
    public static void render(ScreenEvent.BackgroundRendered event) {
        var screen = host(event.getScreen());
        if (screen == null) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        JournalMenus.SurplusAccess access = JournalMenus.surplus(screen.getMenu());
        if (access.betterjournalinventory$surplusStart() < 0) {
            if (hasPlayerSlots(screen, player.getInventory()))
                event.getGuiGraphics().drawString(Minecraft.getInstance().font,
                    "MENU TRANSFER UNAVAILABLE", 4, 4, JournalClient.INK, false);
            return;
        }
        int capacity = bagCapacity();
        int rows = Math.max(1, (capacity + COLUMNS - 1) / COLUMNS);
        Layout panel = panelLayout(screen, rows);
        position(screen, player.getInventory(), access, capacity, panel);
        hideMainGrid(event.getGuiGraphics(), screen, player.getInventory());
        drawPanel(event.getGuiGraphics(), screen, panel, capacity, rows);
    }

    private static boolean hasPlayerSlots(AbstractContainerScreen<?> screen, Inventory inventory) {
        for (Slot slot : screen.getMenu().slots) if (slot.container == inventory) return true;
        return false;
    }

    private static void position(AbstractContainerScreen<?> screen, Inventory inventory,
                                 JournalMenus.SurplusAccess access, int capacity, Layout panel) {
        int surplusStart = access.betterjournalinventory$surplusStart();
        for (Slot slot : screen.getMenu().slots) {
            int bagIndex = -1;
            if (slot.container == inventory && slot.getSlotIndex() >= 9 && slot.getSlotIndex() < 36) {
                bagIndex = slot.getSlotIndex() - 9;
            } else {
                int offset = menuIndexOf(screen, slot) - surplusStart;
                if (surplusStart >= 0 && offset >= 0 && offset < JournalMenu.BAG_COUNT - 27) bagIndex = 27 + offset;
            }
            if (bagIndex < 0) continue;
            int x = -2000, y = -2000;
            if (bagIndex < capacity) {
                x = panel.x() + 8 + (bagIndex % COLUMNS) * 20;
                y = panel.y() + 28 + (bagIndex / COLUMNS) * 20;
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
    }

    private static int menuIndexOf(AbstractContainerScreen<?> screen, Slot slot) {
        for (int i = 0; i < screen.getMenu().slots.size(); i++) if (screen.getMenu().slots.get(i) == slot) return i;
        return -1;
    }

    private static void hideMainGrid(GuiGraphics g, AbstractContainerScreen<?> screen, Inventory inventory) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container != inventory || slot.getSlotIndex() < 9 || slot.getSlotIndex() >= 36) continue;
            if (slot.x < 0 || slot.y < 0) continue;
            minX = Math.min(minX, slot.x); minY = Math.min(minY, slot.y);
            maxX = Math.max(maxX, slot.x + 16); maxY = Math.max(maxY, slot.y + 16);
        }
        if (minX == Integer.MAX_VALUE) return;
        g.fill(screen.getGuiLeft() + minX - 4, screen.getGuiTop() + minY - 4,
            screen.getGuiLeft() + maxX + 4, screen.getGuiTop() + maxY + 4, JournalClient.PAPER);
    }

    private static void drawPanel(GuiGraphics g, AbstractContainerScreen<?> screen, Layout panel, int capacity, int rows) {
        int height = 45 + rows * 20;
        g.fill(panel.x(), panel.y(), panel.x() + WIDTH, panel.y() + height, JournalClient.PAPER);
        g.fill(panel.x(), panel.y(), panel.x() + WIDTH, panel.y() + 2, JournalClient.RULE);
        g.drawString(Minecraft.getInstance().font, "BACKPACK / " + capacity,
            panel.x() + 8, panel.y() + 9, JournalClient.INK, false);
        for (int slot = 0; slot < capacity; slot++) {
            int x = panel.x() + 8 + (slot % COLUMNS) * 20, y = panel.y() + 28 + (slot / COLUMNS) * 20;
            g.fill(x - 1, y - 1, x + 17, y + 17, JournalClient.RULE);
            g.fill(x + 1, y + 1, x + 15, y + 15, JournalClient.FIELD);
        }
    }
}
