package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * The journal chrome for every container screen that is not a full journal
 * page: hides the vanilla player grid completely, and places the real
 * backpack and curio slots (including the creative screen's wrapped copies)
 * into a paper side panel. Only rendering and slot positioning live here —
 * every interaction is vanilla menu behavior on those real slots.
 */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalSurfaceChrome {
    private static final int WIDTH = 196;
    private static final int COLUMNS = 9;
    private static final Map<Screen, State> STATES = new HashMap<>();

    private static final class State {
        int scrollRows;
        boolean expanded = true;
    }

    private JournalSurfaceChrome() {}

    private static AbstractContainerScreen<?> host(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container
            && !(screen instanceof JournalInventoryScreen) && !(screen instanceof JournalBackpackScreen)
            && !(screen instanceof net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen)
            ? container : null;
    }

    private record Layout(int x, int y, int height, boolean compact, int visibleRows, int totalRows) {}

    private static Layout layout(AbstractContainerScreen<?> screen, int rows) {
        int visible = Math.max(1, Math.min(rows, (screen.height - 58) / 20));
        int height = Math.min(screen.height - 8, 45 + visible * 20);
        int left = screen.getGuiLeft() - WIDTH - 8;
        int right = screen.getGuiLeft() + screen.getXSize() + 8;
        boolean compact = left < 4 && right + WIDTH > screen.width - 4;
        int x = left >= 4 ? left : right + WIDTH <= screen.width - 4 ? right : screen.width - WIDTH - 4;
        return new Layout(x, Math.max(4, (screen.height - height) / 2), height, compact, visible, rows);
    }

    private static int bagCapacity(Screen screen) {
        var player = Minecraft.getInstance().player;
        var bag = player == null ? null : EquippedBackpackView.of(player);
        return bag == null ? 0 : bag.storageSlots();
    }

    /** Positions bag and curio slots into the panel and hides the vanilla main grid. */
    private static void position(AbstractContainerScreen<?> screen) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        State state = STATES.computeIfAbsent(screen, s -> new State());
        int active = bagCapacity(screen);
        int rows = (active + COLUMNS - 1) / COLUMNS;
        Layout l = layout(screen, rows);
        state.scrollRows = Math.max(0, Math.min(state.scrollRows, Math.max(0, l.totalRows() - l.visibleRows())));
        boolean shown = active > 0 && (!l.compact() || state.expanded);
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container instanceof JournalBagContainer) {
                int x = -2000, y = -2000;
                int index = slot.getSlotIndex();
                if (shown && index < active) {
                    int row = index / COLUMNS - state.scrollRows;
                    if (row >= 0 && row < l.visibleRows()) {
                        x = l.x() + 8 + index % COLUMNS * 20;
                        y = l.y() + 28 + row * 20;
                    }
                }
                ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
                ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
            } else if (slot.container instanceof JournalCurioContainer) {
                ((SlotPositionAccessor) slot).betterjournalinventory$setX(-2000);
                ((SlotPositionAccessor) slot).betterjournalinventory$setY(-2000);
            }
        }
    }

    /** Full cover of the native player-grid artwork, so no vanilla cell remains visible. */
    private static void hideMainGrid(GuiGraphics g, AbstractContainerScreen<?> screen) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        Inventory inventory = player.getInventory();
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

    @SubscribeEvent
    public static void render(ScreenEvent.BackgroundRendered event) {
        var screen = host(event.getScreen());
        if (screen == null) return;
        position(screen);
        hideMainGrid(event.getGuiGraphics(), screen);
        drawPanel(event.getGuiGraphics(), screen);
    }

    private static void drawPanel(GuiGraphics g, AbstractContainerScreen<?> screen) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        State state = STATES.computeIfAbsent(screen, s -> new State());
        int active = bagCapacity(screen);
        int rows = (active + COLUMNS - 1) / COLUMNS;
        Layout l = layout(screen, rows);
        boolean denied = ((JournalMenuAccess) screen.getMenu()).betterjournalinventory$plan() != null
            && !((JournalMenuAccess) screen.getMenu()).betterjournalinventory$plan().augmented();
        if (denied) {
            int x = screen.getGuiLeft() - WIDTH - 8;
            if (x < 4) x = screen.width - WIDTH - 4;
            g.fill(x, 4, x + WIDTH, 24, JournalClient.RULE);
            g.drawString(Minecraft.getInstance().font, "MENU TRANSFER UNAVAILABLE", x + 8, 11, JournalClient.INK, false);
            return;
        }
        if (active == 0) return;
        if (l.compact() && !state.expanded) {
            int x = screen.width - 57;
            g.fill(x, 4, x + 53, 24, JournalClient.RULE);
            g.drawString(Minecraft.getInstance().font, "BAG", x + 13, 10, JournalClient.INK, false);
            return;
        }
        g.fill(l.x(), l.y(), l.x() + WIDTH, l.y() + l.height(), JournalClient.PAPER);
        g.fill(l.x(), l.y(), l.x() + WIDTH, l.y() + 2, JournalClient.RULE);
        g.drawString(Minecraft.getInstance().font, "BACKPACK / " + active,
            l.x() + 8, l.y() + 9, JournalClient.INK, false);
        if (l.compact()) g.drawString(Minecraft.getInstance().font, "×", l.x() + WIDTH - 14, l.y() + 9, JournalClient.INK, false);
        if (l.totalRows() > l.visibleRows())
            g.drawString(Minecraft.getInstance().font, (state.scrollRows + 1) + "/" + (l.totalRows() - l.visibleRows() + 1),
                l.x() + WIDTH - 42, l.y() + 9, JournalClient.INK, false);
        for (int slot = 0; slot < active; slot++) {
            int row = slot / COLUMNS - state.scrollRows;
            if (row < 0 || row >= l.visibleRows()) continue;
            int x = l.x() + 8 + slot % COLUMNS * 20, y = l.y() + 28 + row * 20;
            g.fill(x - 1, y - 1, x + 17, y + 17, JournalClient.RULE);
            g.fill(x + 1, y + 1, x + 15, y + 15, JournalClient.FIELD);
        }
    }

    @SubscribeEvent
    public static void closing(ScreenEvent.Closing event) {
        STATES.remove(event.getScreen());
    }

    @SubscribeEvent
    public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        var screen = host(event.getScreen());
        if (screen == null) return;
        State state = STATES.computeIfAbsent(screen, s -> new State());
        int active = bagCapacity(screen);
        int rows = (active + COLUMNS - 1) / COLUMNS;
        Layout l = layout(screen, rows);
        if (l.compact() && !state.expanded) return;
        if (event.getMouseX() >= l.x() && event.getMouseX() < l.x() + WIDTH
            && event.getMouseY() >= l.y() && event.getMouseY() < l.y() + l.height()) {
            state.scrollRows = Math.max(0, Math.min(Math.max(0, l.totalRows() - l.visibleRows()),
                state.scrollRows + (event.getScrollDelta() < 0 ? 1 : -1)));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void mouse(ScreenEvent.MouseButtonPressed.Pre event) {
        var screen = host(event.getScreen());
        if (screen == null || event.getButton() < 0 || event.getButton() > 1) return;
        State state = STATES.computeIfAbsent(screen, s -> new State());
        int active = bagCapacity(screen);
        int rows = (active + COLUMNS - 1) / COLUMNS;
        Layout l = layout(screen, rows);
        double mx = event.getMouseX(), my = event.getMouseY();
        if (l.compact() && !state.expanded) {
            if (event.getButton() == 0 && mx >= screen.width - 57 && mx < screen.width - 4 && my >= 4 && my < 24) {
                state.expanded = true;
                event.setCanceled(true);
            }
            return;
        }
        if (mx < l.x() || mx >= l.x() + WIDTH || my < l.y() || my >= l.y() + l.height()) {
            creativePaletteInsert(screen, event);
            return;
        }
        event.setCanceled(true);
        if (l.compact() && event.getButton() == 0 && mx >= l.x() + WIDTH - 20 && my < l.y() + 24) {
            state.expanded = false;
        }
    }

    /**
     * Creative palette shift-insertion: fills the hotbar and then the backpack
     * using vanilla creative slot packets — no custom protocol.
     */
    private static void creativePaletteInsert(AbstractContainerScreen<?> screen, ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(screen instanceof CreativeModeInventoryScreen) || !Screen.hasShiftDown() || event.getButton() != 0) return;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var gameMode = Minecraft.getInstance().gameMode;
        Slot hovered = null;
        double sx = event.getMouseX() - screen.getGuiLeft(), sy = event.getMouseY() - screen.getGuiTop();
        for (Slot slot : screen.getMenu().slots)
            if (slot.isActive() && slot.x >= 0 && sx >= slot.x && sx < slot.x + 16 && sy >= slot.y && sy < slot.y + 16) {
                hovered = slot;
                break;
            }
        if (hovered == null || hovered.container instanceof JournalBagContainer) return;
        ItemStack palette = hovered.getItem();
        if (palette.isEmpty()) return;
        // palette slots are backed by the creative container, not the player inventory
        if (hovered.container == player.getInventory()) return;
        for (int hotbar = 36; hotbar < 45; hotbar++) {
            Slot slot = player.containerMenu.getSlot(hotbar);
            if (slot.getItem().isEmpty()) {
                gameMode.handleCreativeModeItemAdd(palette.copyWithCount(palette.getMaxStackSize()), hotbar);
                event.setCanceled(true);
                return;
            }
        }
        for (int index : JournalUi.bagSlotIds(player.containerMenu)) {
            Slot slot = player.containerMenu.getSlot(index);
            if (slot.getItem().isEmpty()) {
                gameMode.handleCreativeModeItemAdd(palette.copyWithCount(palette.getMaxStackSize()), index);
                event.setCanceled(true);
                return;
            }
        }
        event.setCanceled(true);
    }
}
