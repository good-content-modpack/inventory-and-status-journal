package com.bettercontent.betterjournalinventory;

import com.bettercontent.bettercompatfixes.compat.epicfight.StyleScreen;
import com.bettercontent.betterdeathsdoor.client.ClientRevivalState;
import com.bettercontent.betterdeathsdoor.client.MendUi;
import com.bettercontent.betterdeathsdoor.network.BodyView;
import com.bettercontent.betterrpgprogression.client.cache.ClientCache;
import com.bettercontent.betterrpgprogression.client.cache.ClientStatDef;
import com.bettercontent.betterrpgprogression.client.ui.StatsScreen;
import com.bettercontent.betterrpgprogression.client.ui.AutoAllocationScreen;
import com.bettercontent.betterrpgprogression.common.network.Network;
import com.bettercontent.betterrpgprogression.common.network.packets.C2SApplyStats;
import com.bettercontent.bettersurvivalphysiology.client.ClientMetabolicState;
import com.bettercontent.bettersurvivalphysiology.presentation.AspectIdentity;
import com.bettercontent.bettersurvivalphysiology.presentation.DietBenefits;
import com.bettercontent.bettersurvivalphysiology.metabolism.MetabolicMath;
import dev.emi.emi.config.SidebarSide;
import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem;
import net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen;
import net.p3pp3rf1y.sophisticatedbackpacks.network.BackpackOpenMessage;
import net.p3pp3rf1y.sophisticatedbackpacks.network.SBPPacketHandler;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class JournalClient {
    static final int INK = 0xff254637, MUTED = 0xff58654b, PAPER = 0xffefe3c4;
    static final int RULE = 0xffa48657, FIELD = 0xfff9efd7, GREEN = 0xff405d49;
    private static final ResourceLocation ASPECT_BADGES = new ResourceLocation("better_survival_physiology", "textures/gui/aspect_badges.png");
    private static JournalUi.Scope scope = JournalUi.Scope.INVENTORY;
    private static long pendingSince;
    private static boolean pendingSent;
    private static boolean pendingSound;
    private static int recordScroll;
    private enum Page { INVENTORY, RECORD, EMI, TOOLS }
    private static Page compactPage = Page.INVENTORY;

    private JournalClient() {}
    private record Action(String label, int x, int y, int width, int height, Runnable run) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + height; }
    }
    static boolean owned(Screen screen) { return screen instanceof JournalInventoryScreen || screen instanceof BackpackScreen || screen instanceof JournalOpeningScreen; }
    private static boolean backpack(Screen screen) { return screen instanceof BackpackScreen; }
    private record Layout(int x, int y, int width, int height, int centerX, int centerWidth, int emiX, int emiWidth) {
        static Layout forScreen(Screen screen) {
            int centerWidth = JournalClient.centerWidth(screen);
            int gap = 8;
            boolean compact = compact(screen);
            int sideWidth = compact ? Math.min(300, screen.width - 16) :
                Math.min(300, (screen.width - centerWidth - 2 * gap - 16) / 2);
            int centerX = (screen.width - centerWidth) / 2;
            int x = compact ? (screen.width - sideWidth) / 2 : centerX - gap - sideWidth;
            return new Layout(x, compact ? 32 : 8, sideWidth, screen.height - (compact ? 40 : 16), centerX, centerWidth,
                compact ? x : centerX + centerWidth + gap, sideWidth);
        }
        int contentX() { return x + 12; }
        int innerWidth() { return width - 24; }
        int columnWidth() { return (innerWidth() - 10) / 2; }
        int secondX() { return contentX() + columnWidth() + 10; }
    }
    static int centerWidth(Screen screen) {
        if (screen instanceof JournalBackpackScreen journalBag) {
            int columns = Math.max(10, (journalBag.getMenu().getNumberOfStorageInventorySlots() + 7) / 8);
            return Math.min(Math.max(218, 16 + columns * 20), screen.width - 16);
        }
        if (!(screen instanceof JournalInventoryScreen)) return 218;
        var mc = Minecraft.getInstance();
        var bag = mc.player == null ? null : EquippedBackpackView.of(mc.player);
        int columns = bag == null ? 10 : Math.max(10, (bag.storageSlots() + 7) / 8);
        return Math.min(Math.max(218, 16 + columns * 20), screen.width - 16);
    }
    static boolean compact(Screen screen) {
        return (screen instanceof JournalInventoryScreen || screen instanceof JournalBackpackScreen)
            && screen.width < centerWidth(screen) + 496;
    }
    static boolean shortPanel(Screen screen) { return compact(screen) && panelHeight(screen) < centerLayout(screen).minimumHeight(); }
    static boolean showInventory(Screen screen) { return !compact(screen) || compactPage == Page.INVENTORY; }
    static boolean showRecord(Screen screen) { return !compact(screen) || compactPage == Page.RECORD; }
    static boolean showEmi(Screen screen) { return !compact(screen) || compactPage == Page.EMI; }
    static boolean showTools(Screen screen) { return shortPanel(screen) && compactPage == Page.TOOLS; }
    static int panelTop(Screen screen) { return compact(screen) ? 32 : 8; }
    static int panelHeight(Screen screen) { return screen.height - (compact(screen) ? 40 : 16); }
    /** All center coordinates are relative to the panel top. Only storage consumes variable height. */
    record CenterLayout(int height, int minimumHeight, int columns, int storageRows, int visibleStorageRows,
                        int storageY, int upgradeY, int hotbarY, int craftY, int curiosY, int actionY) {
        boolean storageScrolls() { return visibleStorageRows < storageRows; }
    }
    static CenterLayout centerLayout(Screen screen) {
        int storage = 0, upgrades = 0;
        if (screen instanceof JournalBackpackScreen bag) {
            storage = bag.getMenu().getNumberOfStorageInventorySlots();
            upgrades = bag.getMenu().upgradeSlots.size();
        } else if (screen instanceof JournalInventoryScreen) {
            var player = Minecraft.getInstance().player;
            var bag = player == null ? null : EquippedBackpackView.of(player);
            if (bag != null) storage = bag.storageSlots();
        }
        return centerLayout(screen, storage, upgrades);
    }
    static CenterLayout centerLayout(Screen screen, int storage, int upgrades) {
        int columns = Math.max(10, (centerWidth(screen) - 16) / 20);
        int storageRows = (storage + columns - 1) / columns;
        int upgradeRows = (upgrades + columns - 1) / columns;
        var player = Minecraft.getInstance().player;
        int curios = player == null ? 12 : curioCells(Minecraft.getInstance()).size();
        int curioRows = Math.max(1, (curios + columns - 1) / columns);
        int fixed = 25 + (storageRows > 0 ? 19 : 0) + (upgradeRows > 0 ? 25 + upgradeRows * 20 : 0)
            + 41 + 61 + 21 + curioRows * 20 + 48;
        int minimum = fixed + (storageRows > 0 ? 20 : 0);
        int visible = storageRows == 0 ? 0 : Math.max(1, Math.min(storageRows, (panelHeight(screen) - fixed) / 20));
        int cursor = 25;
        int storageY = 0;
        if (storageRows > 0) { storageY = 44; cursor = storageY + visible * 20; }
        int upgradeY = 0;
        if (upgradeRows > 0) { upgradeY = cursor + 17; cursor = upgradeY + upgradeRows * 20 + 8; }
        int hotbarY = cursor + 13; cursor = hotbarY + 28;
        int craftY = cursor + 13; cursor = craftY + 48;
        int curiosY = cursor + 13; cursor = curiosY + curioRows * 20 + 8;
        int actionY = cursor;
        return new CenterLayout(Math.min(panelHeight(screen), actionY + 48), minimum, columns, storageRows, visible,
            storageY, upgradeY, hotbarY, craftY, curiosY, actionY);
    }
    static int emiRightInset(Screen screen) {
        Layout l = Layout.forScreen(screen);
        return compact(screen) && !showEmi(screen) ? screen.width :
            Math.max(0, screen.width - (emiContentX(screen) + emiContentWidth(screen)));
    }
    static int emiPanelX(Screen screen) { return Layout.forScreen(screen).emiX(); }
    static int emiPanelWidth(Screen screen) { return Layout.forScreen(screen).emiWidth(); }
    static int emiContentWidth(Screen screen) {
        return Math.max(18, (emiPanelWidth(screen) - 24) / 18 * 18);
    }
    static int emiContentX(Screen screen) {
        return emiPanelX(screen) + (emiPanelWidth(screen) - emiContentWidth(screen)) / 2;
    }

    private static boolean equippedBackpack(Minecraft mc) {
        if (mc.player == null) return false;
        return CuriosApi.getCuriosInventory(mc.player)
            .map(handler -> handler.getStacksHandler("better_backpack")
                .map(back -> back.getStacks().getSlots() > 0 && back.getStacks().getStackInSlot(0).getItem() instanceof BackpackItem)
                .orElse(false)).orElse(false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void opening(ScreenEvent.Opening event) {
        var mc = Minecraft.getInstance();
        Screen next = event.getNewScreen();
        if (next instanceof InventoryScreen && !(next instanceof JournalInventoryScreen) && mc.player != null) {
            compactPage = Page.INVENTORY;
            recordScroll = 0;
            pendingSound = true;
            if (equippedBackpack(mc)) {
                pendingSince = System.currentTimeMillis();
                pendingSent = false;
                event.setNewScreen(new JournalOpeningScreen());
            } else event.setNewScreen(new JournalInventoryScreen(mc.player));
        } else if (next instanceof BackpackScreen nativeBag && !(next instanceof JournalBackpackScreen)
            && mc.player != null && nativeBag.getMenu() instanceof JournalBackpackMenuAccess access
            && access.betterjournalinventory$isUnified()) {
            pendingSince = 0;
            pendingSent = false;
            pendingSound = true;
            event.setNewScreen(new JournalBackpackScreen(nativeBag.getMenu(), mc.player.getInventory(), nativeBag.getTitle()));
        } else if (backpack(next)) {
            pendingSince = 0;
            pendingSent = false;
            pendingSound = event.getCurrentScreen() == null || event.getCurrentScreen() instanceof JournalOpeningScreen;
        }
    }

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof JournalOpeningScreen) {
            if (mc.player == null || !equippedBackpack(mc) || System.currentTimeMillis() - pendingSince > 3500) {
                pendingSince = 0;
                pendingSent = false;
                if (mc.player != null) mc.setScreen(new JournalInventoryScreen(mc.player));
                else mc.setScreen(null);
            } else if (!pendingSent && !mc.options.keyInventory.isDown()) {
                pendingSent = true;
                SBPPacketHandler.INSTANCE.sendToServer(new BackpackOpenMessage(0, "better_backpack", "curios"));
            }
        } else if (!owned(mc.screen)) {
            pendingSince = 0;
            pendingSent = false;
        }
    }

    @SubscribeEvent public static void init(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (screen instanceof JournalInventoryScreen) scope = JournalUi.Scope.INVENTORY;
        if (backpack(screen)) scope = JournalUi.Scope.BACKPACK;
        if (owned(screen) && pendingSound && !(screen instanceof JournalOpeningScreen)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.92f, 0.28f));
            pendingSound = false;
        }
    }

    @SubscribeEvent public static void background(ScreenEvent.BackgroundRendered event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || backpack(screen))) return;
        var mc = Minecraft.getInstance();
        var g = event.getGuiGraphics();
        Layout l = Layout.forScreen(screen);
        if (compact(screen)) renderTabs(g, mc, screen);
        if (showRecord(screen) && !compact(screen)) {
            panel(g, l.x(), l.y(), l.width(), l.height());
            renderJournal(g, mc, l, backpack(screen));
        }
        if (showEmi(screen)) {
            panel(g, l.emiX(), l.y(), l.emiWidth(), l.height());
            int contentX = emiContentX(screen), contentRight = contentX + emiContentWidth(screen);
            if (ModList.get().isLoaded("emi")) {
                int searchY = EmiJournalBounds.searchY(screen);
                g.fill(contentX, searchY, contentRight, searchY + 17, FIELD);
                g.fill(contentX, searchY, contentRight, searchY + 1, RULE);
                int headerY = EmiJournalBounds.indexHeaderY(screen);
                g.fill(contentX, headerY, contentRight, headerY + 18, GREEN);
            }
            g.drawString(mc.font, "INDEX / EMI", contentX, l.y() + 9, INK, false);
        }
    }
    @SubscribeEvent public static void render(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || backpack(screen))) return;
        var mc = Minecraft.getInstance();
        var g = event.getGuiGraphics();
        Layout l = Layout.forScreen(screen);
        if (showRecord(screen) && compact(screen)) {
            panel(g, l.x(), l.y(), l.width(), l.height());
            renderJournal(g, mc, l, backpack(screen));
        }
        if (showEmi(screen) && ModList.get().isLoaded("emi")) renderEmiNavigation(g, mc, screen);
        if (!backpack(screen) || screen instanceof JournalBackpackScreen) {
            if (showInventory(screen) && !shortPanel(screen) || showTools(screen)) {
                g.drawString(mc.font, "CURIOS", l.centerX() + 12, l.y() + centerLayout(screen).curiosY() - 13, INK, false);
                renderCurios(g, mc, l);
                renderCurioTooltip(g, mc, l, event.getMouseX(), event.getMouseY());
            }
            for (Action action : actions(l, backpack(screen) || equippedBackpack(mc)))
                if ((recordAction(action) ? showRecord(screen) : showTools(screen) || showInventory(screen) && !shortPanel(screen)) &&
                    (!compact(screen) || !recordAction(action) || action.y() >= l.y() + 3 && action.y() + action.height() <= l.y() + l.height() - 3))
                    drawAction(g, mc, action);
            if (showRecord(screen)) renderNutritionTooltip(g, mc, l, event.getMouseX(), event.getMouseY());
        }
    }
    private static void renderEmiNavigation(GuiGraphics g, Minecraft mc, Screen screen) {
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        if (panel == null || panel.space == null) return;
        int contentX = emiContentX(screen), contentRight = contentX + emiContentWidth(screen);
        int sectionY = EmiJournalBounds.favoritesHeaderY(screen);
        int favoritesY = EmiJournalBounds.favoritesY(screen);
        g.pose().pushPose();
        g.pose().translate(0, 0, 250);
        // EMI draws dotted rules at both sides of its empty subpanel. Replace
        // them with a single journal rule above the Favorites heading.
        g.fill(contentX, sectionY - 3, contentRight, sectionY + 3, PAPER);
        g.fill(contentX, sectionY - 1, contentRight, sectionY, RULE);
        g.fill(contentX, favoritesY - 3, contentRight, favoritesY + 1, PAPER);
        g.drawString(mc.font, "FAVORITES", contentX, favoritesY - 13, INK, false);
        var search = EmiScreenManager.search;
        if (search != null && search.getValue().isEmpty() && !search.isFocused()) {
            int searchY = EmiJournalBounds.searchY(screen);
            g.fill(contentX + 2, searchY + 1, contentRight - 2, searchY + 16, FIELD);
            g.drawString(mc.font, Component.translatable("emi.search"), search.getX(), search.getY(), INK, false);
        }
        journalEmiButton(g, panel.pageLeft.getX(), panel.pageLeft.getY(), "<", panel.page > 0);
        boolean nextPage = panel.space.pageSize > 0 &&
            panel.page < (panel.space.getStacks().size() - 1) / panel.space.pageSize;
        journalEmiButton(g, panel.pageRight.getX(), panel.pageRight.getY(), ">", nextPage);
        int cx = panel.cycle.getX(), cy = panel.cycle.getY();
        g.fill(cx, cy, cx + 16, cy + 16, RULE);
        g.fill(cx + 1, cy + 1, cx + 15, cy + 15, FIELD);
        g.fill(cx + 4, cy + 3, cx + 9, cy + 4, INK);
        g.fill(cx + 3, cy + 4, cx + 4, cy + 9, INK);
        g.fill(cx + 9, cy + 4, cx + 10, cy + 9, INK);
        g.fill(cx + 4, cy + 9, cx + 9, cy + 10, INK);
        g.fill(cx + 9, cy + 9, cx + 11, cy + 11, INK);
        g.fill(cx + 11, cy + 11, cx + 13, cy + 13, INK);
        g.pose().popPose();
    }
    private static void journalEmiButton(GuiGraphics g, int x, int y, String symbol, boolean enabled) {
        g.fill(x, y, x + 16, y + 16, RULE);
        g.fill(x + 1, y + 1, x + 15, y + 15, FIELD);
        g.drawCenteredString(Minecraft.getInstance().font, symbol, x + 8, y + 4, enabled ? INK : 0xff8f8775);
    }
    private static void renderTabs(GuiGraphics g, Minecraft mc, Screen screen) {
        String[] names = shortPanel(screen) ? new String[]{"INVENTORY", "RECORD", "EMI", "TOOLS"} :
            new String[]{"INVENTORY", "RECORD", "EMI"};
        int width = Math.min(300, screen.width - 16), x = (screen.width - width) / 2;
        for (int i = 0; i < names.length; i++) {
            int left = x + i * width / names.length, right = x + (i + 1) * width / names.length;
            g.fill(left, 8, right - 2, 28, compactPage.ordinal() == i ? GREEN : PAPER);
            g.drawString(mc.font, names[i], left + (right - left - mc.font.width(names[i])) / 2, 14,
                compactPage.ordinal() == i ? FIELD : INK, false);
        }
    }
    private static void panel(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, PAPER);
        g.fill(x, y, x + width, y + 2, RULE);
        g.fill(x, y + height - 2, x + width, y + height, RULE);
        g.fill(x, y, x + 2, y + height, RULE);
        g.fill(x + width - 2, y, x + width, y + height, RULE);
    }
    private static void divider(GuiGraphics g, Layout l, int y) { g.fill(l.contentX(), y, l.x() + l.width() - 12, y + 1, RULE); }
    private static void renderJournal(GuiGraphics g, Minecraft mc, Layout l, boolean hasBag) {
        if (mc.screen != null && compact(mc.screen)) {
            int max = Math.max(0, recordContentHeight(mc, l) - l.height());
            recordScroll = Math.max(0, Math.min(recordScroll, max));
            g.enableScissor(l.x() + 3, l.y() + 3, l.x() + l.width() - 3, l.y() + l.height() - 3);
            g.pose().pushPose();
            g.pose().translate(0, -recordScroll, 0);
            renderJournalContent(g, mc, l);
            g.pose().popPose();
            g.disableScissor();
        } else renderJournalContent(g, mc, l);
    }
    private static void renderJournalContent(GuiGraphics g, Minecraft mc, Layout l) {
        int x = l.contentX();
        g.drawString(mc.font, "RECORD", x, l.y() + 9, INK, false);
        divider(g, l, l.y() + 25);
        int healthX = l.secondX();
        g.drawString(mc.font, "RPG STATS", x, l.y() + 33, INK, false);
        g.drawString(mc.font, "HEALTH", healthX, l.y() + 33, INK, false);
        var stats = ClientCache.INSTANCE.getStats();
        g.drawString(mc.font, "Points " + stats.getUnspent() + " / Peak " + stats.getLifePeak(), x, l.y() + 45, MUTED, false);
        renderStats(g, mc, l);
        renderBody(g, mc, healthX, l.y() + 54, l.columnWidth());
        divider(g, l, l.y() + 143);
        g.drawString(mc.font, "NUTRITION", x, l.y() + 151, INK, false);
        renderNutrition(g, mc, l);
        renderRecordModel(g, mc, l);
    }
    private static int recordContentHeight(Minecraft mc, Layout l) {
        return modelTop(l) + modelHeight(l) + 12;
    }
    private static int modelTop(Layout l) { return 177 + AspectIdentity.values().length * nutritionRowHeight(l); }
    private static int modelHeight(Layout l) { return Math.max(80, Math.min(220, l.height() - modelTop(l) - 12)); }
    private static void renderRecordModel(GuiGraphics g, Minecraft mc, Layout l) {
        if (mc.player == null) return;
        int top = l.y() + modelTop(l), height = modelHeight(l);
        divider(g, l, top - 6);
        g.drawString(mc.font, "ADVENTURER", l.contentX(), top + 3, INK, false);
        int centerX = l.x() + l.width() / 2;
        int scale = Math.max(18, Math.min(65, (height - 18) / 2));
        float mouseX = (float) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
        float mouseY = (float) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, centerX, top + height - 5, scale,
            centerX - mouseX, top + height / 2 - mouseY, mc.player);
    }
    private static int nutritionRowHeight(Layout l) {
        return Math.max(14, Math.min(20, (l.height() - 173) / AspectIdentity.values().length));
    }
    private static void renderStats(GuiGraphics g, Minecraft mc, Layout l) {
        var stats = ClientCache.INSTANCE.getStats();
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            var def = defs.get(i);
            int col = i % 2, row = i / 2;
            int x = l.contentX() + col * (l.columnWidth() / 2), y = l.y() + 61 + row * 13;
            String name = Component.translatable(def.getNameKey()).getString();
            int points = stats.getAllocations().getOrDefault(def.getId(), 0);
            int color = 0xff805d3f + (i % 4) * 0x000b1204;
            g.fill(x, y - 1, x + 12, y + 11, FIELD);
            g.fill(x, y - 1, x + 12, y, RULE);
            g.drawCenteredString(mc.font, name.substring(0, 1).toUpperCase(), x + 6, y + 1, color);
            g.drawString(mc.font, Integer.toString(points), x + 15, y + 1, INK, false);
        }
        if (defs.isEmpty()) g.drawString(mc.font, "Stats syncing...", l.contentX(), l.y() + 62, MUTED, false);
    }
    private static void renderEquipment(GuiGraphics g, Minecraft mc, int x, int width) {
        if (mc.player == null) return;
        String[] names = {"Head", "Chest", "Legs", "Feet", "Offhand"};
        for (int i = 0; i < names.length; i++) {
            ItemStack stack = i == 4 ? mc.player.getInventory().offhand.get(0) : mc.player.getInventory().armor.get(3 - i);
            int y = 153 + i * 16;
            g.fill(x, y - 1, x + 17, y + 15, FIELD);
            if (!stack.isEmpty()) g.renderItem(stack, x, y - 1);
            String label = stack.isEmpty() ? names[i] + " · empty" : stack.getHoverName().getString();
            g.drawString(mc.font, mc.font.plainSubstrByWidth(label, width - 24), x + 21, y + 3, stack.isEmpty() ? MUTED : INK, false);
        }
    }
    private static void renderBody(GuiGraphics g, Minecraft mc, int x, int y, int width) {
        if (mc.player == null) return;
        Optional<BodyView> current = ClientRevivalState.get(mc.player.getUUID());
        if (current.isEmpty()) { g.drawString(mc.font, "Body syncing...", x, y, MUTED, false); return; }
        BodyView body = current.get();
        int maims = body.regions().stream().mapToInt(BodyView.RegionView::total).sum();
        g.drawString(mc.font, maims + (maims == 1 ? " maim" : " maims"), x, y, maims > 0 ? 0xff9a4b42 : INK, false);
        String estimate = maims == 0 ? "No mend needed" : "Mend ~" + Math.round(body.treatmentSeconds() * maims) + "s";
        g.drawString(mc.font, estimate, x, y + 14, MUTED, false);
    }
    private static void renderNutrition(GuiGraphics g, Minecraft mc, Layout l) {
        if (!ClientMetabolicState.isReady()) { g.drawString(mc.font, "Diet syncing...", l.contentX(), l.y() + 170, MUTED, false); return; }
        var state = ClientMetabolicState.snapshot();
        int rowHeight = nutritionRowHeight(l);
        int x = l.contentX(), width = l.innerWidth();
        for (var aspect : AspectIdentity.values()) {
            int y = l.y() + 169 + aspect.icon * rowHeight;
            g.fill(x, y, x + width, y + rowHeight - 1, FIELD);
            g.fill(x, y, x + 2, y + rowHeight - 1, 0xff000000 | aspect.color);
            g.blit(ASPECT_BADGES, x + 4, y + Math.max(1, (rowHeight - 16) / 2), aspect.icon * 18 + 1, 1, 16, 16, 144, 18);
            float value = DietBenefits.value(state, aspect);
            g.drawString(mc.font, aspect.displayName, x + 23, y + (rowHeight - 8) / 2, INK, false);
            int barX = x + 91, barY = y + (rowHeight - 4) / 2, barWidth = width - 99;
            g.fill(barX, barY, barX + barWidth, barY + 4, 0xffd0bd94);
            g.fill(barX, barY, barX + Math.round(barWidth * Math.max(0, Math.min(1, value))), barY + 4,
                0xff000000 | aspect.color);
            for (float threshold : nutritionThresholds(aspect)) {
                int marker = barX + Math.round(barWidth * threshold);
                g.fill(marker - 1, barY - 3, marker + 2, barY + 7, RULE);
                g.fill(marker, barY - 2, marker + 1, barY + 6, value >= threshold ? INK : FIELD);
            }
        }
    }
    private static float[] nutritionThresholds(AspectIdentity aspect) {
        return switch (aspect) {
            case TEMPO -> new float[]{.25f, .50f, .75f, 1f};
            case CONTROL -> new float[]{.30f, .50f, .90f, 1f};
            default -> new float[]{.20f, .40f, .60f, .80f};
        };
    }
    private static void renderNutritionTooltip(GuiGraphics g, Minecraft mc, Layout l, int mouseX, int mouseY) {
        if (!ClientMetabolicState.isReady()) return;
        var state = ClientMetabolicState.snapshot();
        int rowHeight = nutritionRowHeight(l);
        for (var aspect : AspectIdentity.values()) {
            int y = l.y() + 169 + aspect.icon * rowHeight - (compact(mc.screen) ? recordScroll : 0);
            int barX = l.contentX() + 91, barWidth = l.innerWidth() - 99;
            if (mouseY < y || mouseY >= y + rowHeight - 1 || mouseX < l.contentX() || mouseX >= l.x() + l.width() - 12) continue;
            if (compact(mc.screen) && (mouseY < l.y() + 3 || mouseY >= l.y() + l.height() - 3)) return;
            float[] thresholds = nutritionThresholds(aspect);
            for (int i = 0; i < thresholds.length; i++) {
                float threshold = thresholds[i];
                int marker = barX + Math.round(barWidth * threshold);
                if (Math.abs(mouseX - marker) > 4) continue;
                String effect;
                if (aspect == AspectIdentity.TEMPO)
                    effect = String.format("Effects ×%.2f; food drain ×%.2f", MetabolicMath.amplification(threshold), MetabolicMath.sugarDrain(threshold));
                else if (aspect == AspectIdentity.CONTROL) effect = DietBenefits.guide(aspect, state).get(i + 1).effect();
                else effect = DietBenefits.guide(aspect, state).get(i).effect();
                g.renderComponentTooltip(mc.font, List.of(Component.literal(aspect.displayName + " / " + Math.round(threshold * 100) + "%"),
                    Component.literal(effect)), mouseX, mouseY);
                return;
            }
            g.renderComponentTooltip(mc.font, List.of(Component.literal(aspect.displayName + " / " + Math.round(DietBenefits.value(state, aspect) * 100) + "%"),
                Component.literal(aspect.sources), Component.literal(DietBenefits.current(aspect, state))), mouseX, mouseY);
            return;
        }
    }
    static boolean scrollNutrition(Screen screen, double mouseX, double mouseY, double delta) {
        Layout l = Layout.forScreen(screen);
        if (!showRecord(screen) || mouseX < l.x() || mouseX >= l.x() + l.width() || mouseY >= l.y() + l.height()) return false;
        if (compact(screen)) {
            recordScroll = Math.max(0, recordScroll - (int) Math.signum(delta) * 28);
            return true;
        }
        return false;
    }
    private record CurioCell(String type, int index, int order, ItemStack stack, ResourceLocation icon) {}
    private static List<CurioCell> curioCells(Minecraft mc) {
        List<CurioCell> cells = new ArrayList<>();
        if (mc.player == null) return cells;
        CuriosApi.getCuriosInventory(mc.player).ifPresent(handler -> {
            List<String> types = new ArrayList<>(handler.getCurios().keySet());
            types.sort(Comparator.comparingInt(type -> CuriosApi.getSlot(type, mc.player.level())
                .map(slot -> slot.getOrder()).orElse(Integer.MAX_VALUE)));
            for (String type : types) {
                var stacks = handler.getCurios().get(type).getStacks();
                ResourceLocation icon = CuriosApi.getSlot(type, mc.player.level())
                    .map(slot -> slot.getIcon()).orElse(new ResourceLocation("curios", "slot/empty_curio_slot"));
                for (int index = 0; index < stacks.getSlots(); index++)
                    cells.add(new CurioCell(type, index, cells.size(), stacks.getStackInSlot(index), icon));
            }
        });
        return cells;
    }
    private static void renderCurios(GuiGraphics g, Minecraft mc, Layout l) {
        List<CurioCell> cells = curioCells(mc);
        int columns = Math.max(10, (l.centerWidth() - 16) / 20);
        int startX = l.centerX() + (l.centerWidth() - columns * 20) / 2 + 1;
        for (CurioCell cell : cells) {
            int x = startX + (cell.order() % columns) * 20, y = l.y() + centerLayout(mc.screen).curiosY() + (cell.order() / columns) * 20;
            g.fill(x, y, x + 16, y + 16, FIELD);
            g.fill(x, y, x + 16, y + 1, RULE);
            if (cell.stack().isEmpty()) g.blit(x, y, 0, 16, 16,
                mc.getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS).apply(cell.icon()));
            else { g.renderItem(cell.stack(), x, y); g.renderItemDecorations(mc.font, cell.stack(), x, y); }
        }
    }
    private static void renderCurioTooltip(GuiGraphics g, Minecraft mc, Layout l, int mouseX, int mouseY) {
        int index = curioIndex(l, mouseX, mouseY, mc);
        List<CurioCell> cells = curioCells(mc);
        if (index >= 0 && index < cells.size()) {
            var cell = cells.get(index);
            g.renderTooltip(mc.font, cell.stack().isEmpty() ? Component.literal(cell.type()) : cell.stack().getHoverName(), mouseX, mouseY);
        }
    }
    private static int curioIndex(Layout l, double mx, double my, Minecraft mc) {
        List<CurioCell> cells = curioCells(mc);
        int columns = Math.max(10, (l.centerWidth() - 16) / 20);
        int startX = l.centerX() + (l.centerWidth() - columns * 20) / 2 + 1;
        for (int i = 0; i < cells.size(); i++) {
            int x = startX + (i % columns) * 20, y = l.y() + centerLayout(mc.screen).curiosY() + (i / columns) * 20;
            if (mx >= x && mx < x + 16 && my >= y && my < y + 16) return i;
        }
        return -1;
    }
    private static List<Action> actions(Layout l, boolean hasBag) {
        int x = l.centerX() + (l.centerWidth() - 202) / 2, y = l.y() + centerLayout(Minecraft.getInstance().screen).actionY();
        List<Action> actions = new ArrayList<>();
        int recordOffset = Minecraft.getInstance().screen != null && compact(Minecraft.getInstance().screen) ? recordScroll : 0;
        int recordButtonWidth = Math.min(76, (l.innerWidth() - 10) / 3);
        actions.add(new Action("STATS", l.contentX(), l.y() + 118 - recordOffset, recordButtonWidth, 18, () -> Minecraft.getInstance().setScreen(new StatsScreen())));
        actions.add(new Action("PLAN", l.contentX() + recordButtonWidth + 5, l.y() + 118 - recordOffset, recordButtonWidth, 18,
            () -> Minecraft.getInstance().setScreen(new AutoAllocationScreen(Minecraft.getInstance().screen))));
        actions.add(new Action("MEND", l.secondX(), l.y() + 86 - recordOffset, 65, 18, JournalClient::mend));
        actions.add(new Action("STANCES", l.contentX() + (recordButtonWidth + 5) * 2, l.y() + 118 - recordOffset, recordButtonWidth, 18,
            () -> { if (ModList.get().isLoaded("epicfight")) Minecraft.getInstance().setScreen(new StyleScreen()); }));
        actions.add(new Action("SORT", x, y, 62, 18, () -> JournalUi.send(JournalUi.Kind.SORT, scope)));
        actions.add(new Action("STACK", x + 66, y, 62, 18, () -> JournalUi.send(JournalUi.Kind.STACK, scope)));
        actions.add(new Action(hasBag ? scopeName() : "HOTBAR", x + 132, y, 70, 18, () -> { if (hasBag) cycleScope(); }));
        y += 22;
        actions.add(new Action("TRASH CURSOR", x, y, 119, 18, () -> JournalUi.send(JournalUi.Kind.TRASH, scope)));
        actions.add(new Action("UNDO", x + 123, y, 79, 18, () -> JournalUi.send(JournalUi.Kind.RESTORE, scope)));
        return actions;
    }
    private static boolean recordAction(Action action) {
        return switch (action.label()) { case "STATS", "PLAN", "MEND", "STANCES" -> true; default -> false; };
    }
    private static void drawAction(GuiGraphics g, Minecraft mc, Action a) {
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + a.height(), GREEN);
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + 1, RULE);
        g.drawCenteredString(mc.font, a.label(), a.x() + a.width() / 2, a.y() + 5, FIELD);
    }
    private static String scopeName() { return switch (scope) { case INVENTORY -> "INV"; case BACKPACK -> "PACK"; case BOTH -> "BOTH"; }; }
    private static void cycleScope() { scope = JournalUi.Scope.values()[(scope.ordinal() + 1) % 3]; }
    private static void mend() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) ClientRevivalState.get(mc.player.getUUID()).ifPresent(MendUi::toggle);
    }
    private static void allocate(ClientStatDef def) {
        var stats = ClientCache.INSTANCE.getStats();
        if (stats.getUnspent() <= 0 || (def.getMaxPoints() >= 0 && stats.getAllocations().getOrDefault(def.getId(), 0) >= def.getMaxPoints())) return;
        Map<String, Integer> requested = new HashMap<>(stats.getAllocations());
        requested.merge(def.getId(), 1, Integer::sum);
        Network.INSTANCE.sendToServer(new C2SApplyStats(requested));
    }

    @SubscribeEvent public static void mouse(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0 && event.getButton() != 1) return;
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || backpack(screen))) return;
        Layout l = Layout.forScreen(screen);
        double x = event.getMouseX(), y = event.getMouseY();
        if (compact(screen) && event.getButton() == 0 && y >= 8 && y < 28) {
            int tabX = (screen.width - Math.min(300, screen.width - 16)) / 2;
            int tabWidth = Math.min(300, screen.width - 16);
            if (x >= tabX && x < tabX + tabWidth) {
                int count = shortPanel(screen) ? 4 : 3;
                compactPage = Page.values()[Math.min(count - 1, (int) ((x - tabX) * count / tabWidth))];
                screen.resize(Minecraft.getInstance(), screen.width, screen.height);
                event.setCanceled(true);
                return;
            }
        }
        if (showEmi(screen) && x >= l.emiX() && x < l.emiX() + l.emiWidth() && y >= l.y() && y < l.y() + l.height()) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.24f));
            return;
        }
        if (backpack(screen) && !(screen instanceof JournalBackpackScreen) || !showInventory(screen) && !showRecord(screen)) return;
        int curio = showTools(screen) || showInventory(screen) && !shortPanel(screen) ? curioIndex(l, x, y, Minecraft.getInstance()) : -1;
        var cells = curioCells(Minecraft.getInstance());
        if (curio >= 0 && curio < cells.size()) {
            var cell = cells.get(curio);
            JournalUi.clickCurio(cell.type(), cell.index(), event.getButton());
            event.setCanceled(true); return;
        }
        if (event.getButton() != 0) {
            if (compact(screen) && showRecord(screen) && x >= l.x() && x < l.x() + l.width()
                && y >= l.y() && y < l.y() + l.height()) event.setCanceled(true);
            return;
        }
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; showRecord(screen) && i < Math.min(8, defs.size()); i++) {
            int bx = l.contentX() + (i % 2) * (l.columnWidth() / 2);
            int by = l.y() + 60 + (i / 2) * 13 - (compact(screen) ? recordScroll : 0);
            if (by >= l.y() + 3 && by + 12 <= l.y() + l.height() - 3 && x >= bx && x < bx + 12 && y >= by && y < by + 12) {
                allocate(defs.get(i)); event.setCanceled(true); return;
            }
        }
        for (Action action : actions(l, backpack(screen) || equippedBackpack(Minecraft.getInstance()))) if ((recordAction(action) ? showRecord(screen) &&
            (!compact(screen) || action.y() >= l.y() + 3 && action.y() + action.height() <= l.y() + l.height() - 3) :
            showTools(screen) || showInventory(screen) && !shortPanel(screen)) && action.contains(x, y)) {
            action.run().run(); event.setCanceled(true); return;
        }
        if (compact(screen) && showRecord(screen) && x >= l.x() && x < l.x() + l.width()
            && y >= l.y() && y < l.y() + l.height()) event.setCanceled(true);
    }
}
