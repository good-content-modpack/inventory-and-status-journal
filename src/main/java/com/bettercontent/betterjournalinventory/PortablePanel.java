package com.bettercontent.betterjournalinventory;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;

/** Shared storage surface for inventory-bearing container screens. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class PortablePanel {
    private static final int WIDTH = 196;
    private static final int COLUMNS = 9;
    private static Screen lastScreen;
    private static boolean expanded;
    private static int scrollRows;

    private PortablePanel() {}

    private record Layout(int x, int y, int height, boolean compact, int visibleRows, int totalRows) {}

    private static AbstractContainerScreen<?> host(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container
            && !(screen instanceof JournalInventoryScreen) && !(screen instanceof BackpackScreen)
            ? container : null;
    }

    private static Layout layout(AbstractContainerScreen<?> screen, int slots) {
        var player = Minecraft.getInstance().player;
        boolean limited = player != null && PortableMenuAdapter.classify(screen.getMenu(),player.getInventory())
            == PortableMenuAdapter.Kind.UNSUPPORTED;
        int rows = (slots + COLUMNS - 1) / COLUMNS;
        int visible = Math.max(1, Math.min(rows, (screen.height - (limited ? 72 : 58)) / 20));
        int height = Math.min(screen.height - 8, 45 + visible * 20 + (limited ? 14 : 0));
        int left = screen.getGuiLeft() - WIDTH - 8;
        int right = screen.getGuiLeft() + screen.getXSize() + 8;
        boolean compact = left < 4 && right + WIDTH > screen.width - 4;
        int x = left >= 4 ? left : right + WIDTH <= screen.width - 4 ? right : screen.width - WIDTH - 4;
        return new Layout(x, Math.max(4, (screen.height - height) / 2), height, compact, visible, rows);
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        PortableClientState.cancelDrag();
        if (host(event.getNewScreen()) == null) return;
        lastScreen = event.getNewScreen();
        expanded = false;
        scrollRows = 0;
        JournalUi.requestBagSync();
    }

    @SubscribeEvent
    public static void closing(ScreenEvent.Closing event) {
        if (!(event.getScreen() instanceof JournalInventoryScreen) && host(event.getScreen()) == null) return;
        PortableClientState.cancelDrag();
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.getConnection() != null) JournalUi.closeBagSession();
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post event) {
        var screen = host(event.getScreen());
        var player = Minecraft.getInstance().player;
        if (screen == null || player == null) return;
        JournalClient.refreshTheme();
        // Native container art often includes the now disabled 27 player slots.
        // Cover their cells at their real menu coordinates, including without a bag.
        for (var slot : screen.getMenu().slots) {
            if (!(slot.container instanceof Inventory) || slot.getSlotIndex() < 9 || slot.getSlotIndex() >= 36) continue;
            int x = screen.getGuiLeft() + slot.x - 1, y = screen.getGuiTop() + slot.y - 1;
            if (x < 0 || y < 0 || x + 18 > screen.width || y + 18 > screen.height) continue;
            event.getGuiGraphics().fill(x,y,x+18,y+18,JournalClient.PAPER);
        }
        var bag = EquippedBackpackView.of(player);
        if (bag == null) return;
        if (lastScreen != screen) { lastScreen = screen; scrollRows = 0; expanded = false; }
        Layout l = layout(screen, bag.storageSlots());
        if (l.compact() && !expanded) {
            int x = screen.width - 57;
            event.getGuiGraphics().fill(x, 4, x + 53, 24, JournalClient.RULE);
            event.getGuiGraphics().drawString(Minecraft.getInstance().font, "BAG", x + 13, 10, JournalClient.INK, false);
            return;
        }
        var g = event.getGuiGraphics();
        g.fill(l.x(), l.y(), l.x() + WIDTH, l.y() + l.height(), JournalClient.PAPER);
        g.fill(l.x(), l.y(), l.x() + WIDTH, l.y() + 2, JournalClient.RULE);
        g.drawString(Minecraft.getInstance().font, "BACKPACK / " + bag.storageSlots(),
            l.x() + 8, l.y() + 9, JournalClient.INK, false);
        if (PortableMenuAdapter.classify(screen.getMenu(),player.getInventory()) == PortableMenuAdapter.Kind.UNSUPPORTED)
            g.drawString(Minecraft.getInstance().font, "MENU TRANSFER UNAVAILABLE",
                l.x() + 8, l.y() + l.height() - 12, JournalClient.MUTED, false);
        if (l.compact()) g.drawString(Minecraft.getInstance().font, "×", l.x() + WIDTH - 14, l.y() + 9, JournalClient.INK, false);
        if (l.totalRows() > l.visibleRows())
            g.drawString(Minecraft.getInstance().font, (scrollRows + 1) + "/" + (l.totalRows() - l.visibleRows() + 1),
                l.x() + WIDTH - 42, l.y() + 9, JournalClient.INK, false);
        int top = l.y() + 28;
        scrollRows = Math.max(0, Math.min(scrollRows, l.totalRows() - l.visibleRows()));
        for (int slot = 0; slot < bag.storageSlots(); slot++) {
            int row = slot / COLUMNS - scrollRows;
            if (row < 0 || row >= l.visibleRows()) continue;
            int x = l.x() + 8 + slot % COLUMNS * 20, y = top + row * 20;
            g.fill(x - 1, y - 1, x + 17, y + 17, JournalClient.RULE);
            g.fill(x + 1, y + 1, x + 15, y + 15, JournalClient.FIELD);
            ItemStack stack = bag.storageItem(slot);
            if (!stack.isEmpty()) {
                g.renderItem(stack, x, y);
                g.renderItemDecorations(Minecraft.getInstance().font, stack, x, y);
                if (event.getMouseX() >= x && event.getMouseX() < x + 16
                    && event.getMouseY() >= y && event.getMouseY() < y + 16)
                    g.renderTooltip(Minecraft.getInstance().font, stack, event.getMouseX(), event.getMouseY());
            }
        }
    }

    @SubscribeEvent
    public static void mouse(ScreenEvent.MouseButtonPressed.Pre event) {
        var screen = host(event.getScreen());
        var player = Minecraft.getInstance().player;
        if (screen == null || player == null || event.getButton() < 0 || event.getButton() > 1) return;
        var bag = EquippedBackpackView.of(player);
        if (bag == null) return;
        Layout l = layout(screen, bag.storageSlots());
        double mx = event.getMouseX(), my = event.getMouseY();
        if (l.compact() && !expanded) {
            if (event.getButton() == 0 && mx >= screen.width - 57 && mx < screen.width - 4 && my >= 4 && my < 24) {
                expanded = true; event.setCanceled(true);
            }
            return;
        }
        if (mx < l.x() || mx >= l.x() + WIDTH || my < l.y() || my >= l.y() + l.height()) return;
        event.setCanceled(true);
        if (l.compact() && event.getButton() == 0 && mx >= l.x() + WIDTH - 20 && my < l.y() + 24) {
            expanded = false; return;
        }
        int slot = bagSlotAt(screen,bag.storageSlots(),mx,my);
        if (slot >= 0) {
            if (Screen.hasShiftDown()) {
                if (PortableMenuAdapter.classify(screen.getMenu(),player.getInventory()) != PortableMenuAdapter.Kind.UNSUPPORTED)
                    PortableClientState.transfer(false, slot);
            } else PortableClientState.beginDrag(slot,event.getButton());
        }
    }

    private static int bagSlotAt(AbstractContainerScreen<?> screen, int size, double mx, double my) {
        Layout l = layout(screen,size);
        if (l.compact() && !expanded) return -1;
        int dx = (int) mx - l.x() - 8, dy = (int) my - l.y() - 28;
        if (dx < 0 || dy < 0 || dx >= COLUMNS * 20 || dy >= l.visibleRows() * 20
            || dx % 20 >= 16 || dy % 20 >= 16) return -1;
        int slot = (dy / 20 + scrollRows) * COLUMNS + dx / 20;
        return slot < size ? slot : -1;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void drag(ScreenEvent.MouseDragged.Pre event) {
        if (!PortableClientState.dragging(event.getMouseButton())) return;
        var screen = host(event.getScreen());
        var player = Minecraft.getInstance().player;
        if (screen == null || player == null) return;
        var bag = EquippedBackpackView.of(player);
        if (bag == null) return;
        PortableClientState.addDrag(bagSlotAt(screen,bag.storageSlots(),event.getMouseX(),event.getMouseY()));
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        if (!PortableClientState.dragging(event.getButton())) return;
        var screen = host(event.getScreen());
        var player = Minecraft.getInstance().player;
        if (screen == null || player == null) return;
        var bag = EquippedBackpackView.of(player);
        if (bag != null) PortableClientState.addDrag(bagSlotAt(screen,bag.storageSlots(),event.getMouseX(),event.getMouseY()));
        PortableClientState.endDrag(event.getButton());
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void shiftFromMenu(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0 || !Screen.hasShiftDown()) return;
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
            || screen instanceof BackpackScreen) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        boolean creative = screen instanceof CreativeModeInventoryScreen;
        if (!creative && (PortableClientState.id() == null || EquippedBackpackView.of(player) == null)) return;
        if (PortableMenuAdapter.classify(screen.getMenu(),player.getInventory()) == PortableMenuAdapter.Kind.UNSUPPORTED) return;
        double x = event.getMouseX() - screen.getGuiLeft();
        double y = event.getMouseY() - screen.getGuiTop();
        for (int index = 0; index < screen.getMenu().slots.size(); index++) {
            var slot = screen.getMenu().slots.get(index);
            if (slot.isActive() && slot.hasItem() && x >= slot.x && x < slot.x + 16
                && y >= slot.y && y < slot.y + 16) {
                if (creative && slot.container != player.getInventory()) JournalUi.creativeInsert(slot.getItem());
                else if (creative && slot.getSlotIndex() >= 0 && slot.getSlotIndex() < 9
                    && PortableClientState.id() != null) PortableClientState.transfer(true,36+slot.getSlotIndex());
                else if (!creative) PortableClientState.transfer(true, index);
                else return;
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hotbarKey(ScreenEvent.KeyPressed.Pre event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || PortableClientState.id() == null) return;
        int key = -1;
        var input = InputConstants.getKey(event.getKeyCode(),event.getScanCode());
        for (int i = 0; i < 9; i++) if (mc.options.keyHotbarSlots[i].isActiveAndMatches(input)) { key = i; break; }
        if (key < 0) return;
        double mx = mc.mouseHandler.xpos() * event.getScreen().width / mc.getWindow().getScreenWidth();
        double my = mc.mouseHandler.ypos() * event.getScreen().height / mc.getWindow().getScreenHeight();
        int bagSlot = -1;
        if (event.getScreen() instanceof JournalInventoryScreen journal) bagSlot = journal.bagSlotAt(mx,my);
        else if (host(event.getScreen()) != null) {
            var screen = host(event.getScreen());
            var bag = EquippedBackpackView.of(mc.player);
            if (bag == null) return;
            Layout l = layout(screen,bag.storageSlots());
            if (l.compact() && !expanded) return;
            bagSlot = bagSlotAt(screen,bag.storageSlots(),mx,my);
        }
        if (bagSlot >= 0 && bagSlot < PortableClientState.size()) {
            PortableClientState.swapHotbar(bagSlot,key);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        var screen = host(event.getScreen());
        var player = Minecraft.getInstance().player;
        if (screen == null || player == null) return;
        var bag = EquippedBackpackView.of(player);
        if (bag == null) return;
        Layout l = layout(screen, bag.storageSlots());
        if (l.compact() && !expanded) return;
        if (event.getMouseX() >= l.x() && event.getMouseX() < l.x() + WIDTH
            && event.getMouseY() >= l.y() && event.getMouseY() < l.y() + l.height()) {
            scrollRows = Math.max(0, Math.min(l.totalRows() - l.visibleRows(),
                scrollRows + (event.getScrollDelta() < 0 ? 1 : -1)));
            event.setCanceled(true);
        }
    }
}
