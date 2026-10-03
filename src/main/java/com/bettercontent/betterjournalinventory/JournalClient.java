package com.bettercontent.betterjournalinventory;

import com.bettercontent.bettercompatfixes.compat.epicfight.StyleScreen;
import com.bettercontent.bettercompatfixes.compat.epicfight.StyleClientState;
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
import com.bettercontent.gameplaynotices.BetterUiTheme;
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
import org.lwjgl.glfw.GLFW;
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
    static int INK = 0xff254637, MUTED = 0xff58654b, PAPER = 0xffefe3c4;
    static int RULE = 0xffa48657, FIELD = 0xfff9efd7, GREEN = 0xff405d49;
    private static final ResourceLocation ASPECT_BADGES = new ResourceLocation("better_survival_physiology", "textures/gui/aspect_badges.png");
    private static long pendingSince;
    private static boolean pendingSent;
    private static boolean pendingSound;
    private static int recordScroll;
    private enum Page { INVENTORY, RECORD, EMI, TOOLS }
    private static Page compactPage = Page.INVENTORY;

    private JournalClient() {}
    static void refreshTheme() {
        INK = BetterUiTheme.color(0xff254637, 0xfff4e6c7);
        MUTED = BetterUiTheme.color(0xff58654b, 0xffc4b99e);
        PAPER = BetterUiTheme.color(0xffefe3c4, 0xff182b26);
        RULE = BetterUiTheme.color(0xffa48657, 0xff987750);
        FIELD = BetterUiTheme.color(0xfff9efd7, 0xff263a30);
        GREEN = BetterUiTheme.color(0xff405d49, 0xff314f3e);
    }
    static int equipmentSlotFill() { return BetterUiTheme.dark() ? 0xffb7ad92 : FIELD; }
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
    static int centerTop(Screen screen) {
        return panelTop(screen) + Math.max(0, (panelHeight(screen) - centerLayout(screen).height()) / 2);
    }
    /** All center coordinates are relative to the panel top. Only storage consumes variable height. */
    record CenterLayout(int height, int minimumHeight, int columns, int storageRows, int visibleStorageRows,
                        int storageY, int upgradeY, int hotbarY, int craftY, int curiosY, int actionY) {
        boolean storageScrolls() { return visibleStorageRows < storageRows; }
    }
    static int equipmentCraftX(int width) { return (width - 190) / 2; }
    static int equipmentArmorX(int width) { return equipmentCraftX(width) + 65; }
    static int equipmentCuriosX(int width) { return equipmentArmorX(width) + 45; }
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
        boolean hasBag = screen instanceof JournalBackpackScreen || storage > 0;
        int storageRows = (storage + columns - 1) / columns;
        int upgradeRows = (upgrades + columns - 1) / columns;
        var player = Minecraft.getInstance().player;
        int curios = player == null ? 12 : curioCells(Minecraft.getInstance()).size();
        int equipmentRows = Math.max(2, (curios + 3) / 4);
        int fixed = 25 + (storageRows > 0 ? 19 : 0) + (upgradeRows > 0 ? 25 + upgradeRows * 20 : 0)
            + 41 + 21 + equipmentRows * 20 + (hasBag ? 48 : 26);
        int minimum = fixed + (storageRows > 0 ? 20 : 0);
        int visible = storageRows == 0 ? 0 : Math.max(1, Math.min(storageRows, (panelHeight(screen) - fixed) / 20));
        int cursor = 25;
        int storageY = 0;
        if (storageRows > 0) { storageY = 44; cursor = storageY + visible * 20; }
        int upgradeY = 0;
        if (upgradeRows > 0) { upgradeY = cursor + 17; cursor = upgradeY + upgradeRows * 20 + 8; }
        int hotbarY = cursor + 13; cursor = hotbarY + 28;
        int craftY = cursor + 13;
        int curiosY = craftY;
        cursor = craftY + equipmentRows * 20 + 8;
        int actionY = cursor;
        return new CenterLayout(Math.min(panelHeight(screen), actionY + (hasBag ? 48 : 26)), minimum, columns, storageRows, visible,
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
        if (owned(screen) && pendingSound && !(screen instanceof JournalOpeningScreen)) {
            var sound = screen instanceof BackpackScreen ? JournalSounds.BACKPACK_RUSTLE.get() : SoundEvents.BOOK_PAGE_TURN;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0f, screen instanceof BackpackScreen ? 0.42f : 0.28f));
            pendingSound = false;
        }
    }

    @SubscribeEvent public static void background(ScreenEvent.BackgroundRendered event) {
        refreshTheme();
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
        refreshTheme();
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
                g.drawString(mc.font, "CURIOS", l.centerX() + equipmentCuriosX(l.centerWidth()),
                    centerTop(screen) + centerLayout(screen).curiosY() - 13, INK, false);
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
        if (EmiScreenManager.emi != null) {
            g.fill(EmiScreenManager.emi.getX() - 1, EmiScreenManager.emi.getY() + 16,
                EmiScreenManager.emi.getX() + 18, EmiScreenManager.emi.getY() + 21, PAPER);
            journalEmiButton(g, EmiScreenManager.emi.getX(), EmiScreenManager.emi.getY(), "E", true);
        }
        if (EmiScreenManager.tree != null) {
            g.fill(EmiScreenManager.tree.getX() - 1, EmiScreenManager.tree.getY() + 16,
                EmiScreenManager.tree.getX() + 18, EmiScreenManager.tree.getY() + 21, PAPER);
            journalEmiButton(g, EmiScreenManager.tree.getX(), EmiScreenManager.tree.getY(), "T", true);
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
        var font = Minecraft.getInstance().font;
        g.drawString(font, symbol, x + 8 - font.width(symbol) / 2, y + 4,
            enabled ? INK : MUTED, false);
    }
    @SubscribeEvent
    public static void compactPageKey(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || screen instanceof JournalBackpackScreen) || !compact(screen)) return;
        int direction = event.getKeyCode() == GLFW.GLFW_KEY_PAGE_DOWN ? 1 :
            event.getKeyCode() == GLFW.GLFW_KEY_PAGE_UP ? -1 : 0;
        if (direction == 0) return;
        int count = shortPanel(screen) ? 4 : 3;
        compactPage = Page.values()[Math.floorMod(compactPage.ordinal() + direction, count)];
        screen.resize(Minecraft.getInstance(), screen.width, screen.height);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9f, 0.25f));
        event.setCanceled(true);
    }
    private static void renderTabs(GuiGraphics g, Minecraft mc, Screen screen) {
        String[] names = shortPanel(screen) ? new String[]{"INVENTORY", "RECORD", "EMI", "TOOLS"} :
            new String[]{"INVENTORY", "RECORD", "EMI"};
        int width = Math.min(300, screen.width - 16), x = (screen.width - width) / 2;
        for (int i = 0; i < names.length; i++) {
            int left = x + i * width / names.length, right = x + (i + 1) * width / names.length;
            g.fill(left, 8, right - 2, 28, compactPage.ordinal() == i ? GREEN : PAPER);
            g.drawString(mc.font, names[i], left + (right - left - mc.font.width(names[i])) / 2, 14,
                compactPage.ordinal() == i ? (BetterUiTheme.dark() ? INK : FIELD) : INK, false);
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
        g.fill(x, l.y() + 30, x + l.innerWidth(), l.y() + 136, FIELD);
        g.drawString(mc.font, "ATTRIBUTES", x + 4, l.y() + 34, INK, false);
        var stats = ClientCache.INSTANCE.getStats();
        g.drawString(mc.font, "Points " + stats.getUnspent() + " / Peak " + stats.getLifePeak(), x + 4, l.y() + 47, MUTED, false);
        renderStats(g, mc, l);
        g.fill(x, l.y() + 140, x + l.innerWidth(), l.y() + 161, FIELD);
        String stance = StyleClientState.snapshot().selected();
        String stanceName = StyleClientState.snapshot().rows().stream()
            .filter(row -> row.id().equals(stance)).map(row -> row.name()).findFirst().orElse("Default");
        g.drawString(mc.font, "STANCE", x + 4, l.y() + 146, INK, false);
        g.drawString(mc.font, mc.font.plainSubstrByWidth(stanceName, l.innerWidth() - 100), x + 55, l.y() + 146, MUTED, false);
        divider(g, l, l.y() + 167);
        g.drawString(mc.font, "NUTRITION", x, l.y() + 175, INK, false);
        renderNutrition(g, mc, l);
        renderRecordModel(g, mc, l);
    }
    private static int recordContentHeight(Minecraft mc, Layout l) {
        return modelTop(l) + modelHeight(l) + 12;
    }
    private static int modelTop(Layout l) { return 198 + AspectIdentity.values().length * nutritionRowHeight(l); }
    private static int modelHeight(Layout l) { return Math.max(110, Math.min(350, l.height() - modelTop(l) - 12)); }
    private static void renderRecordModel(GuiGraphics g, Minecraft mc, Layout l) {
        if (mc.player == null) return;
        int top = l.y() + modelTop(l), height = modelHeight(l);
        divider(g, l, top - 6);
        g.drawString(mc.font, "ADVENTURER", l.contentX(), top + 3, INK, false);
        int centerX = l.contentX() + l.columnWidth() / 2;
        int scale = Math.max(22, Math.min(100, (height - 26) / 2));
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, centerX, top + height - 5, scale,
            0, 0, mc.player);
        int healthX = l.secondX();
        g.drawString(mc.font, "HEALTH", healthX, top + 4, INK, false);
        renderBody(g, mc, healthX, top + 25, l.columnWidth());
    }
    private static int nutritionRowHeight(Layout l) {
        return Math.max(14, Math.min(20, (l.height() - 198) / AspectIdentity.values().length));
    }
    private static void renderStats(GuiGraphics g, Minecraft mc, Layout l) {
        var stats = ClientCache.INSTANCE.getStats();
        var defs = ClientCache.INSTANCE.getDefs();
        for (int i = 0; i < Math.min(8, defs.size()); i++) {
            var def = defs.get(i);
            int col = i % 2, row = i / 2;
            int x = l.contentX() + 5 + col * (l.innerWidth() / 2), y = l.y() + 63 + row * 13;
            String name = Component.translatable(def.getNameKey()).getString();
            int points = stats.getAllocations().getOrDefault(def.getId(), 0);
            int color = readableBadgeColor(def.getColor());
            int halfWidth = l.innerWidth() / 2;
            g.fill(x, y + 2, x + 5, y + 8, color);
            g.drawString(mc.font, name, x + 9, y + 1, INK, false);
            String value = Integer.toString(points);
            g.drawString(mc.font, value, x + halfWidth - 8 - mc.font.width(value), y + 1, INK, false);
        }
        if (defs.isEmpty()) g.drawString(mc.font, "Attributes syncing...", l.contentX() + 5, l.y() + 63, MUTED, false);
    }
    private static int readableBadgeColor(int rgb) {
        int red = (rgb >>> 16) & 255, green = (rgb >>> 8) & 255, blue = rgb & 255;
        double brightness = red * .2126 + green * .7152 + blue * .0722;
        if (brightness < 185) {
            double blend = (185 - brightness) / (255 - brightness);
            red += (int) Math.round((255 - red) * blend);
            green += (int) Math.round((255 - green) * blend);
            blue += (int) Math.round((255 - blue) * blend);
        }
        return 0xff000000 | red << 16 | green << 8 | blue;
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
        g.drawString(mc.font, maims + (maims == 1 ? " maim" : " maims"), x, y,
            maims > 0 ? BetterUiTheme.color(0xff9a4b42, 0xffed957e) : INK, false);
        String estimate = maims == 0 ? "No mend needed" : "Mend ~" + Math.round(body.treatmentSeconds() * maims) + "s";
        g.drawString(mc.font, estimate, x, y + 14, MUTED, false);
    }
    private static void renderNutrition(GuiGraphics g, Minecraft mc, Layout l) {
        if (!ClientMetabolicState.isReady()) { g.drawString(mc.font, "Diet syncing...", l.contentX(), l.y() + 190, MUTED, false); return; }
        var state = ClientMetabolicState.snapshot();
        int rowHeight = nutritionRowHeight(l);
        int x = l.contentX(), width = l.innerWidth();
        for (var aspect : AspectIdentity.values()) {
            int y = l.y() + 190 + aspect.icon * rowHeight;
            int fillColor = aspect == AspectIdentity.WORK && !BetterUiTheme.dark()
                ? 0xffa77a35 : 0xff000000 | aspect.color;
            g.fill(x, y, x + width, y + rowHeight - 1, FIELD);
            g.fill(x, y, x + 2, y + rowHeight - 1, fillColor);
            g.blit(ASPECT_BADGES, x + 4, y + Math.max(1, (rowHeight - 16) / 2), aspect.icon * 18 + 1, 1, 16, 16, 144, 18);
            float value = DietBenefits.value(state, aspect);
            g.drawString(mc.font, aspect.displayName, x + 23, y + (rowHeight - 8) / 2, INK, false);
            int barX = x + 91, barY = y + (rowHeight - 4) / 2, barWidth = width - 99;
            g.fill(barX, barY, barX + barWidth, barY + 4, 0xffd0bd94);
            g.fill(barX, barY, barX + Math.round(barWidth * Math.max(0, Math.min(1, value))), barY + 4,
                fillColor);
            for (float threshold : nutritionThresholds(aspect)) {
                int marker = barX + Math.round(barWidth * threshold);
                g.fill(marker - 1, barY - 3, marker + 2, barY + 7, RULE);
                g.fill(marker, barY - 2, marker + 1, barY + 6, value >= threshold ? INK : FIELD);
            }
        }
    }
    private static float[] nutritionThresholds(AspectIdentity aspect) { return new float[]{.20f, .40f, .60f, .80f}; }
    private static void renderNutritionTooltip(GuiGraphics g, Minecraft mc, Layout l, int mouseX, int mouseY) {
        if (!ClientMetabolicState.isReady()) return;
        var state = ClientMetabolicState.snapshot();
        int rowHeight = nutritionRowHeight(l);
        for (var aspect : AspectIdentity.values()) {
            int y = l.y() + 190 + aspect.icon * rowHeight - (compact(mc.screen) ? recordScroll : 0);
            int barX = l.contentX() + 91, barWidth = l.innerWidth() - 99;
            if (mouseY < y || mouseY >= y + rowHeight - 1 || mouseX < l.contentX() || mouseX >= l.x() + l.width() - 12) continue;
            if (compact(mc.screen) && (mouseY < l.y() + 3 || mouseY >= l.y() + l.height() - 3)) return;
            float[] thresholds = nutritionThresholds(aspect);
            for (int i = 0; i < thresholds.length; i++) {
                float threshold = thresholds[i];
                int marker = barX + Math.round(barWidth * threshold);
                if (Math.abs(mouseX - marker) > 4) continue;
                String effect = DietBenefits.guide(aspect, state).get(i).effect();
                g.renderComponentTooltip(mc.font, List.of(Component.literal(aspect.displayName + " / " + Math.round(threshold * 100) + "%"),
                    Component.literal(effect)), mouseX, mouseY);
                return;
            }
            g.renderComponentTooltip(mc.font, List.of(Component.literal(aspect.displayName + " / " + Math.round(DietBenefits.value(state, aspect) * 100) + "%"),
                Component.literal(DietBenefits.current(aspect, state))), mouseX, mouseY);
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
        int columns = 4;
        int startX = l.centerX() + equipmentCuriosX(l.centerWidth());
        for (CurioCell cell : cells) {
            int x = startX + (cell.order() % columns) * 20, y = centerTop(mc.screen) + centerLayout(mc.screen).curiosY() + (cell.order() / columns) * 20;
            g.fill(x, y, x + 16, y + 16,
                cell.stack().isEmpty() && BetterUiTheme.dark() ? 0xffb7ad92 : FIELD);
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
        int columns = 4;
        int startX = l.centerX() + equipmentCuriosX(l.centerWidth());
        for (int i = 0; i < cells.size(); i++) {
            int x = startX + (i % columns) * 20, y = centerTop(mc.screen) + centerLayout(mc.screen).curiosY() + (i / columns) * 20;
            if (mx >= x && mx < x + 16 && my >= y && my < y + 16) return i;
        }
        return -1;
    }
    private static List<Action> actions(Layout l, boolean hasBag) {
        int x = l.centerX() + (l.centerWidth() - 202) / 2, y = centerTop(Minecraft.getInstance().screen) + centerLayout(Minecraft.getInstance().screen).actionY();
        List<Action> actions = new ArrayList<>();
        int recordOffset = Minecraft.getInstance().screen != null && compact(Minecraft.getInstance().screen) ? recordScroll : 0;
        actions.add(new Action(BetterUiTheme.dark() ? "LIGHT MODE" : "DARK MODE",
            l.x() + l.width() - 91, l.y() + 5 - recordOffset, 79, 17, BetterUiTheme::toggle));
        int recordButtonWidth = (l.innerWidth() - 12) / 2;
        actions.add(new Action("STATS", l.contentX() + 4, l.y() + 116 - recordOffset, recordButtonWidth, 18,
            () -> Minecraft.getInstance().setScreen(new StatsScreen(Minecraft.getInstance().screen))));
        actions.add(new Action("PLAN", l.contentX() + 8 + recordButtonWidth, l.y() + 116 - recordOffset, recordButtonWidth, 18,
            () -> Minecraft.getInstance().setScreen(new AutoAllocationScreen(Minecraft.getInstance().screen))));
        actions.add(new Action("MEND", l.secondX(), l.y() + modelTop(l) + 63 - recordOffset, Math.min(92, l.columnWidth()), 18, JournalClient::mend));
        actions.add(new Action("STANCES", l.contentX() + l.innerWidth() - 79, l.y() + 141 - recordOffset, 75, 18,
            () -> { if (ModList.get().isLoaded("epicfight")) Minecraft.getInstance().setScreen(new StyleScreen(Minecraft.getInstance().screen)); }));
        if (hasBag) {
            actions.add(new Action("SORT", x, y, 99, 18, () -> JournalUi.send(JournalUi.Kind.SORT)));
            actions.add(new Action("STACK", x + 103, y, 99, 18, () -> JournalUi.send(JournalUi.Kind.STACK)));
            y += 22;
        }
        actions.add(new Action("TRASH CURSOR", x, y, 119, 18, () -> JournalUi.send(JournalUi.Kind.TRASH)));
        actions.add(new Action("UNDO", x + 123, y, 79, 18, () -> JournalUi.send(JournalUi.Kind.RESTORE)));
        return actions;
    }
    private static boolean recordAction(Action action) {
        return switch (action.label()) { case "STATS", "PLAN", "MEND", "STANCES", "LIGHT MODE", "DARK MODE" -> true; default -> false; };
    }
    private static void drawAction(GuiGraphics g, Minecraft mc, Action a) {
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + a.height(), GREEN);
        g.fill(a.x(), a.y(), a.x() + a.width(), a.y() + 1, RULE);
        g.drawString(mc.font, a.label(), a.x() + (a.width() - mc.font.width(a.label())) / 2,
            a.y() + 5, 0xfff9efd7, false);
    }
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
            int bx = l.contentX() + 5 + (i % 2) * (l.innerWidth() / 2);
            int by = l.y() + 62 + (i / 2) * 13 - (compact(screen) ? recordScroll : 0);
            if (by >= l.y() + 3 && by + 12 <= l.y() + l.height() - 3 && x >= bx && x < bx + 27 && y >= by && y < by + 12) {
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
