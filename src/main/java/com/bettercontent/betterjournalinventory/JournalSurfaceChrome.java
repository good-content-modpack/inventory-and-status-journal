package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.ForeignStoragePacking;
import com.bettercontent.betterjournalinventory.core.StoragePages;
import com.bettercontent.betterjournalinventory.core.StorageIntent;
import com.bettercontent.betterjournalinventory.mixin.SlotPositionAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.WeakHashMap;

/**
 * Foreign hosts retain their native first-27 player window and every native control. Only the
 * descriptor-authored surplus slots receive a grow-then-page side/header region. No duplicates,
 * slot ID changes, GUI scale changes, storage scrolling, or client-Curios capacity inference.
 */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalSurfaceChrome {
    private static final WeakHashMap<AbstractContainerScreen<?>, State> STATES = new WeakHashMap<>();
    private JournalSurfaceChrome() {}
    private static final class State {
        final StoragePages pages = new StoragePages();
        StorageBinding binding;
        ForeignStoragePacking.Layout layout;
        final StorageIntent intent = new StorageIntent();
        boolean limitReported;
    }
    private static AbstractContainerScreen<?> host(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> container
            && !(screen instanceof JournalInventoryScreen)
            && !(screen instanceof net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen) ? container : null;
    }
    private static ForeignStoragePacking.Rect nativeBounds(AbstractContainerScreen<?> screen) {
        int left = screen.getGuiLeft(), top = screen.getGuiTop();
        int right = left + screen.getXSize(), bottom = top + screen.getYSize();
        for (var child : screen.children()) if (child instanceof AbstractWidget widget && widget.visible) {
            left = Math.min(left, widget.getX()); top = Math.min(top, widget.getY());
            right = Math.max(right, widget.getX() + widget.getWidth());
            bottom = Math.max(bottom, widget.getY() + widget.getHeight());
        }
        return new ForeignStoragePacking.Rect(left, top, right - left, bottom - top);
    }
    private static State state(AbstractContainerScreen<?> screen) {
        if (host(screen) == null) return null;
        JournalMenus.SurplusAccess access = JournalMenus.surplus(screen.getMenu());
        StorageBinding binding = access.betterjournalinventory$binding();
        int start = access.betterjournalinventory$surplusStart(), count = access.betterjournalinventory$surplusCount();
        int bagStart = access.betterjournalinventory$surplusBagStart();
        if (binding == null || start < 0 || count < 0 || bagStart < 0
            || (long) start + count > screen.getMenu().slots.size() || (long) bagStart + count > binding.capacity()) return null;
        State state = STATES.computeIfAbsent(screen, ignored -> new State());
        var layout = ForeignStoragePacking.plan(screen.width, screen.height, nativeBounds(screen), count);
        int oldFirst = state.pages.first();
        boolean changedBinding = !Objects.equals(state.binding, binding);
        boolean changedGeometry = !Objects.equals(state.layout, layout);
        state.pages.configure(binding, count, layout.pageSize());
        state.binding = binding;
        state.layout = layout;
        if (changedBinding) state.intent.clear();
        if (changedBinding || changedGeometry || oldFirst != state.pages.first()) clearPageInput(screen);
        position(screen, access, state);
        if (count > 0 && layout.limited() && !state.limitReported) {
            state.limitReported = true;
            LoggerFactory.getLogger("better_journal_inventory/layout").info(
                "journal-layout-limit: no non-overlapping foreign storage region; native controls retained; menu={} capacity={}",
                screen.getMenu().getClass().getName(), binding.capacity());
        }
        if (!layout.limited()) state.limitReported = false;
        return state;
    }
    private static void clearPageInput(AbstractContainerScreen<?> screen) {
        screen.clearDraggingState();
        ((ContainerScreenPagingAccess) screen).betterjournalinventory$clearPageInput();
    }
    private static void position(AbstractContainerScreen<?> screen, JournalMenus.SurplusAccess access, State state) {
        int start = access.betterjournalinventory$surplusStart(), count = access.betterjournalinventory$surplusCount();
        for (int local = 0; local < count; local++) {
            Slot slot = screen.getMenu().getSlot(start + local);
            int x = -2000, y = -2000;
            if (state.pages.visible(local) && !state.layout.limited()) {
                var cell = state.layout.cell(local - state.pages.first());
                x = cell.x() - screen.getGuiLeft(); y = cell.y() - screen.getGuiTop();
            }
            ((SlotPositionAccessor) slot).betterjournalinventory$setX(x);
            ((SlotPositionAccessor) slot).betterjournalinventory$setY(y);
        }
    }
    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        var screen = host(event.getScreen());
        if (screen != null) state(screen);
    }
    @SubscribeEvent
    public static void render(ScreenEvent.BackgroundRendered event) {
        var screen = host(event.getScreen());
        if (screen == null) return;
        State state = state(screen);
        if (state == null) return; // Binding/ordered slot installation is not ready; never guess from Curios.
        var access = JournalMenus.surplus(screen.getMenu());
        if (access.betterjournalinventory$surplusCount() == 0) return;
        draw(event.getGuiGraphics(), screen, state, access);
    }
    private static void draw(GuiGraphics g, AbstractContainerScreen<?> screen, State state, JournalMenus.SurplusAccess access) {
        var panel = state.layout.limited() ? state.layout.pager() : state.layout.panel();
        if (panel.width() == 0 || panel.height() == 0) return;
        g.fill(panel.x(), panel.y(), panel.x() + panel.width(), panel.y() + panel.height(), JournalClient.PAPER);
        g.fill(panel.x(), panel.y(), panel.x() + panel.width(), panel.y() + 2, JournalClient.RULE);
        var font = Minecraft.getInstance().font;
        String heading = state.layout.limited() ? "NO BAG ROOM" : "BAG / " + state.binding.capacity();
        g.drawString(font, font.plainSubstrByWidth(heading, panel.width() - 16), panel.x() + 8, panel.y() + 7, JournalClient.INK, false);
        drawNavigation(g, state.layout.previous(), "<", state.pages.page() > 0);
        drawNavigation(g, state.layout.next(), ">", state.pages.page() + 1 < state.pages.count());
        String page = (state.pages.page() + 1) + "/" + state.pages.count();
        g.drawString(font, font.plainSubstrByWidth(page, panel.width() - 48), panel.x() + 24, panel.y() + 22, JournalClient.INK, false);
        if (state.layout.limited()) return;
        for (int local = state.pages.first(); local < state.pages.end(); local++) {
            var cell = state.layout.cell(local - state.pages.first());
            g.fill(cell.x() - 1, cell.y() - 1, cell.x() + 17, cell.y() + 17, JournalClient.RULE);
            g.fill(cell.x() + 1, cell.y() + 1, cell.x() + 15, cell.y() + 15, JournalClient.FIELD);
        }
    }
    private static void drawNavigation(GuiGraphics g, ForeignStoragePacking.Rect rect, String label, boolean active) {
        g.fill(rect.x(), rect.y(), rect.x() + rect.width(), rect.y() + rect.height(), JournalClient.RULE);
        g.fill(rect.x() + 1, rect.y() + 1, rect.x() + rect.width() - 1, rect.y() + rect.height() - 1, JournalClient.FIELD);
        g.drawString(Minecraft.getInstance().font, label, rect.x() + 4, rect.y() + 2, active ? JournalClient.INK : JournalClient.MUTED, false);
    }
    public static void changeStoragePage(AbstractContainerScreen<?> screen, int direction) {
        State state = state(screen);
        if (state != null) state.intent.clear();
        if (state != null && state.pages.move(direction)) {
            clearPageInput(screen);
            position(screen, JournalMenus.surplus(screen.getMenu()), state);
        }
    }
    /** The network owner calls only for the first positive authoritative destination of a pending action. */
    public static void revealStorageSlot(AbstractContainerScreen<?> screen, int absoluteMenuSlot) {
        State state = state(screen);
        if (state == null) return;
        var access = JournalMenus.surplus(screen.getMenu());
        int local = absoluteMenuSlot - access.betterjournalinventory$surplusStart();
        if (local < 0 || local >= access.betterjournalinventory$surplusCount()) return;
        state.pages.reveal(local);
        state.intent.clear();
        clearPageInput(screen);
        position(screen, access, state);
    }
    public static boolean storageSlotPresented(AbstractContainerScreen<?> screen, int absoluteMenuSlot) {
        State state = state(screen);
        if (state == null) return true;
        var access = JournalMenus.surplus(screen.getMenu());
        int local = absoluteMenuSlot - access.betterjournalinventory$surplusStart();
        return local < 0 || local >= access.betterjournalinventory$surplusCount()
            || !state.layout.limited() && state.pages.visible(local);
    }
    private static java.util.List<StorageIntent.Item> observeStorage(AbstractContainerScreen<?> screen, State state) {
        var access = JournalMenus.surplus(screen.getMenu());
        int capacity = state.binding.capacity(), bagStart = access.betterjournalinventory$surplusBagStart();
        var observations = new java.util.ArrayList<StorageIntent.Item>(java.util.Collections.nCopies(capacity, new StorageIntent.Item("", 0)));
        var player = Minecraft.getInstance().player;
        if (bagStart > 0 && player != null) for (Slot slot : screen.getMenu().slots) {
            int index = slot.getSlotIndex() - 9;
            if (slot.container == player.getInventory() && index >= 0 && index < Math.min(bagStart, capacity))
                observations.set(index, JournalClient.storageObservation(slot.getItem()));
        }
        for (int local = 0; local < access.betterjournalinventory$surplusCount(); local++)
            observations.set(bagStart + local, JournalClient.storageObservation(screen.getMenu().getSlot(access.betterjournalinventory$surplusStart() + local).getItem()));
        return observations;
    }
    public static void noteStorageIntent(AbstractContainerScreen<?> screen) {
        State state = state(screen);
        if (state != null) state.intent.begin(state.binding, observeStorage(screen, state), 100);
    }
    public static boolean hasPendingStorageIntent(AbstractContainerScreen<?> screen) { State state = STATES.get(screen); return state != null && state.intent.pending(); }
    public static void clearStorageIntent(AbstractContainerScreen<?> screen) { State state = STATES.get(screen); if (state != null) state.intent.clear(); }
    /** Counts packet callback: never reveals on a passive update without a captured pending action. */
    public static void authoritativeStorageChanged(AbstractContainerScreen<?> screen) {
        State state = state(screen);
        if (state == null || !state.intent.pending()) return;
        int index = state.intent.firstPositive(state.binding, observeStorage(screen, state));
        if (index < 0) return;
        var access = JournalMenus.surplus(screen.getMenu());
        int bagStart = access.betterjournalinventory$surplusBagStart();
        if (index >= bagStart) revealStorageSlot(screen, access.betterjournalinventory$surplusStart() + index - bagStart);
        // An earlier positive alias destination is already visible in the untouched native grid.
    }
    public static String layoutLimit(AbstractContainerScreen<?> screen) { State state = state(screen); return state != null && JournalMenus.surplus(screen.getMenu()).betterjournalinventory$surplusCount() > 0 && state.layout.limited() ? "no non-overlapping foreign storage region" : ""; }
    public static int storagePage(AbstractContainerScreen<?> screen) { State state = state(screen); return state == null ? 0 : state.pages.page(); }
    public static int storagePageCount(AbstractContainerScreen<?> screen) { State state = state(screen); return state == null ? 1 : state.pages.count(); }

    @SubscribeEvent
    public static void mouse(ScreenEvent.MouseButtonPressed.Pre event) {
        var screen = host(event.getScreen());
        if (screen == null || event.getButton() != 0) return;
        State state = state(screen);
        if (state == null || state.layout.pager().width() == 0) return;
        if (state.layout.previous().contains(event.getMouseX(), event.getMouseY())) {
            changeStoragePage(screen, -1); event.setCanceled(true);
        } else if (state.layout.next().contains(event.getMouseX(), event.getMouseY())) {
            changeStoragePage(screen, 1); event.setCanceled(true);
        }
    }
    @SubscribeEvent
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        var screen = host(event.getScreen());
        if (screen == null || JournalClient.textInputFocused(screen)) return;
        int direction = event.getKeyCode() == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : event.getKeyCode() == GLFW.GLFW_KEY_PAGE_UP ? -1 : 0;
        if (direction == 0) return;
        State state = state(screen);
        if (state != null && JournalMenus.surplus(screen.getMenu()).betterjournalinventory$surplusCount() > 0) {
            changeStoragePage(screen, direction); event.setCanceled(true);
        }
    }
    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        for (State state : STATES.values()) state.intent.tick();
    }
}
