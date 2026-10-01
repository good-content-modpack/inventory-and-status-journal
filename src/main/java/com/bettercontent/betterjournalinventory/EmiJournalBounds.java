package com.bettercontent.betterjournalinventory;

import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.config.Margins;
import dev.emi.emi.config.SidebarSide;
import dev.emi.emi.config.SidebarSubpanels;
import dev.emi.emi.config.SidebarType;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.screen.EmiScreenBase;
import dev.emi.emi.screen.EmiScreenManager;
import com.bettercontent.betterjournalinventory.mixin.EditBoxStyleAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Keeps EMI's right edge inside the journal page without changing the saved EMI config. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class EmiJournalBounds {
    private static Margins original;
    private static int appliedRight = -1;
    private static int originalRows = -1;
    private static int originalColumns = -1;
    private static int appliedRows = -1;
    private static int appliedColumns = -1;
    private static int appliedFavoriteRows = -1;
    private static int appliedTopMargin = -1;
    private static List<SidebarSubpanels.Subpanel> originalSubpanels;
    private static SidebarType originalType;
    private static int originalSearchX, originalSearchY, originalSearchWidth, originalSearchHeight;
    private static boolean originalSearchVisible = true;
    private static boolean originalSearchBordered = true;
    private static int originalSearchTextColor;
    private static boolean providerRegistered;

    private EmiJournalBounds() {}

    static int searchY(Screen screen) { return JournalClient.panelTop(screen) + 29; }

    static int indexHeaderY(Screen screen) {
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        return panel != null && panel.space != null ? panel.space.ty - 18 : JournalClient.panelTop(screen) + 46;
    }

    static int favoritesY(Screen screen) {
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        return panel != null && panel.getSpaces() != null && panel.getSpaces().size() >= 3 ? panel.getSpaces().get(2).ty :
            JournalClient.panelTop(screen) + JournalClient.panelHeight(screen) - 30;
    }

    static int favoritesHeaderY(Screen screen) {
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        return panel != null && panel.getSpaces() != null && panel.getSpaces().size() >= 3 ? panel.getSpaces().get(1).ty :
            favoritesY(screen) - 21;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeRender(ScreenEvent.Render.Pre event) {
        if (!ModList.get().isLoaded("emi")) return;
        Screen screen = event.getScreen();
        if (!(screen instanceof JournalInventoryScreen || screen instanceof net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen)) return;
        if (!providerRegistered) {
            EmiScreenBase.addScreenBoundsProvider(JournalInventoryScreen.class, journal -> {
                if (JournalClient.compact(journal)) {
                    int end = JournalClient.showEmi(journal) ? Math.max(0, JournalClient.emiPanelX(journal) - 8) : journal.width;
                    return new Bounds(0, 0, end, journal.height);
                }
                return new Bounds((journal.width - JournalClient.centerWidth(journal)) / 2, 8,
                    JournalClient.centerWidth(journal), journal.height - 16);
            });
            EmiScreenBase.addScreenBoundsProvider(JournalBackpackScreen.class, journal -> {
                if (JournalClient.compact(journal)) {
                    int end = JournalClient.showEmi(journal) ? Math.max(0, JournalClient.emiPanelX(journal) - 8) : journal.width;
                    return new Bounds(0, 0, end, journal.height);
                }
                return new Bounds((journal.width - JournalClient.centerWidth(journal)) / 2, 8,
                    JournalClient.centerWidth(journal), journal.height - 16);
            });
            providerRegistered = true;
        }
        if (original == null) {
            original = EmiConfig.rightSidebarMargins;
            originalRows = EmiConfig.rightSidebarSize.values.getInt(1);
            originalColumns = EmiConfig.rightSidebarSize.values.getInt(0);
            originalSubpanels = new ArrayList<>(EmiConfig.rightSidebarSubpanels.subpanels);
            var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
            originalType = panel == null ? null : panel.getType();
            if (panel != null) panel.setType(SidebarType.INDEX);
            if (EmiScreenManager.search != null) {
                var search = EmiScreenManager.search;
                originalSearchX = search.getX(); originalSearchY = search.getY();
                originalSearchWidth = search.getWidth(); originalSearchHeight = search.getHeight();
                originalSearchVisible = search.visible;
                originalSearchBordered = ((EditBoxStyleAccessor) search).betterjournalinventory$isBordered();
                originalSearchTextColor = ((EditBoxStyleAccessor) search).betterjournalinventory$getTextColor();
            }
        }
        int right = JournalClient.emiRightInset(screen);
        int topMargin = JournalClient.compact(screen) || JournalClient.panelHeight(screen) > 600 ? searchY(screen) + 18 : 0;
        int usableTop = Math.max(topMargin, searchY(screen) + 18);
        int rows = Math.max(4, (screen.height - usableTop - original.bottom() - 28) / 18);
        int columns = JournalClient.emiContentWidth(screen) / 18;
        int favoriteRows = Math.max(1, rows / 4);
        if (right != appliedRight || rows != appliedRows || columns != appliedColumns || favoriteRows != appliedFavoriteRows || topMargin != appliedTopMargin) {
            // Compact and tall pages need a top inset to keep native rows inside
            // the border. Other pages let EMI place its Index below search.
            EmiConfig.rightSidebarMargins = new Margins(topMargin, right, original.bottom(), original.left());
            EmiConfig.rightSidebarSize.values.set(0, columns);
            EmiConfig.rightSidebarSize.values.set(1, rows);
            // The native empty row reserves a journal label above Favorites.
            EmiConfig.rightSidebarSubpanels.subpanels = new ArrayList<>(List.of(
                new SidebarSubpanels.Subpanel(SidebarType.EMPTY, 1),
                new SidebarSubpanels.Subpanel(SidebarType.FAVORITES, favoriteRows)));
            appliedRight = right;
            appliedRows = rows;
            appliedColumns = columns;
            appliedFavoriteRows = favoriteRows;
            appliedTopMargin = topMargin;
            EmiScreenManager.forceRecalculate();
        }
        if (EmiScreenManager.search != null) {
            var search = EmiScreenManager.search;
            search.setVisible(JournalClient.showEmi(screen));
            if (!JournalClient.showEmi(screen)) return;
            search.setX(JournalClient.emiContentX(screen) + 4);
            search.setY(searchY(screen) + 4);
            search.setWidth(JournalClient.emiContentWidth(screen) - 8);
            search.setHeight(12);
            search.setBordered(false);
            search.setTextColor(JournalClient.INK);
        }
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (original == null || event.getNewScreen() instanceof JournalInventoryScreen ||
            event.getNewScreen() instanceof JournalBackpackScreen || event.getNewScreen() instanceof JournalOpeningScreen ||
            event.getNewScreen() instanceof net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen &&
                event.getCurrentScreen() instanceof JournalOpeningScreen) return;
        restore();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || original == null) return;
        Screen screen = Minecraft.getInstance().screen;
        if (!(screen instanceof JournalInventoryScreen || screen instanceof JournalBackpackScreen || screen instanceof JournalOpeningScreen)) restore();
    }

    private static void restore() {
        EmiConfig.rightSidebarMargins = original;
        EmiConfig.rightSidebarSubpanels.subpanels = originalSubpanels;
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        if (panel != null && originalType != null) panel.setType(originalType);
        if (EmiScreenManager.search != null) {
            var search = EmiScreenManager.search;
            search.setVisible(originalSearchVisible);
            search.setX(originalSearchX); search.setY(originalSearchY);
            search.setWidth(originalSearchWidth); search.setHeight(originalSearchHeight);
            search.setBordered(originalSearchBordered);
            search.setTextColor(originalSearchTextColor);
        }
        EmiConfig.rightSidebarSize.values.set(0, originalColumns);
        EmiConfig.rightSidebarSize.values.set(1, originalRows);
        original = null;
        originalRows = -1;
        originalColumns = -1;
        appliedRight = -1;
        appliedRows = -1;
        appliedColumns = -1;
        appliedFavoriteRows = -1;
        appliedTopMargin = -1;
        originalSubpanels = null;
        originalType = null;
        EmiScreenManager.forceRecalculate();
    }
}
