package com.bettercontent.betterjournalinventory;

import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.config.ButtonVisibility;
import dev.emi.emi.config.Margins;
import dev.emi.emi.config.SidebarSide;
import dev.emi.emi.config.SidebarPages;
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
    private static int appliedBottomMargin = -1;
    private static int appliedScreenWidth = -1;
    private static int appliedScreenHeight = -1;
    private static List<SidebarSubpanels.Subpanel> originalSubpanels;
    private static SidebarType originalType;
    private static ButtonVisibility originalConfigButtonVisibility;
    private static ButtonVisibility originalTreeButtonVisibility;
    private static List<SidebarPages.SidebarPage> originalLeftPages;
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
        JournalClient.refreshTheme();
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
            originalLeftPages = new ArrayList<>(EmiConfig.leftSidebarPages.pages);
            originalConfigButtonVisibility = EmiConfig.emiConfigButtonVisibility;
            originalTreeButtonVisibility = EmiConfig.recipeTreeButtonVisibility;
            EmiConfig.leftSidebarPages.pages = new ArrayList<>();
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
        EmiConfig.emiConfigButtonVisibility = JournalClient.showEmi(screen) ? ButtonVisibility.SHOWN : ButtonVisibility.HIDDEN;
        EmiConfig.recipeTreeButtonVisibility = JournalClient.showEmi(screen) ? ButtonVisibility.SHOWN : ButtonVisibility.HIDDEN;
        // Use the actual journal interior on every aspect ratio. EMI's own
        // navigation is positioned separately in the header below.
        // EMI's screen exclusion already reserves its header above the Index.
        // Keep the additional margin small so the first ingredient row follows search.
        int topMargin = JournalClient.compact(screen)
            ? JournalClient.panelTop(screen) + 44
            : Math.max(4, JournalClient.panelTop(screen) - 3);
        var currentPanel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        if (appliedScreenWidth == screen.width && appliedScreenHeight == screen.height &&
                currentPanel != null && currentPanel.space != null) {
            // EMI may reserve a different number of rows above the Index as
            // the GUI scale or other sidebar exclusions change. Follow the
            // actual native grid position instead of assuming a fixed offset.
            int targetGridY = searchY(screen) + 37;
            int correction = Math.max(-18, Math.min(18, targetGridY - currentPanel.space.ty));
            topMargin = Math.max(4, Math.min(screen.height / 2, appliedTopMargin + correction));
        }
        int bottomMargin = Math.max(0, screen.height - (JournalClient.panelTop(screen) + JournalClient.panelHeight(screen) - 8));
        int totalRows = Math.max(2, (screen.height - topMargin - bottomMargin - 18) / 18);
        int columns = JournalClient.emiContentWidth(screen) / 18;
        int favoriteRows = Math.max(1, totalRows / 4);
        int rows = totalRows;
        if (right != appliedRight || rows != appliedRows || columns != appliedColumns || favoriteRows != appliedFavoriteRows || topMargin != appliedTopMargin || bottomMargin != appliedBottomMargin) {
            EmiConfig.rightSidebarMargins = new Margins(topMargin, right, bottomMargin, original.left());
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
            appliedBottomMargin = bottomMargin;
            appliedScreenWidth = screen.width;
            appliedScreenHeight = screen.height;
            EmiScreenManager.forceRecalculate();
        }
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        if (panel != null && JournalClient.showEmi(screen)) {
            int controlsY = JournalClient.panelTop(screen) + 7;
            int rightEdge = JournalClient.emiContentX(screen) + JournalClient.emiContentWidth(screen);
            panel.pageLeft.setX(rightEdge - 54); panel.pageLeft.setY(controlsY);
            panel.pageRight.setX(rightEdge - 36); panel.pageRight.setY(controlsY);
            panel.cycle.setX(rightEdge - 18); panel.cycle.setY(controlsY);
            if (EmiScreenManager.emi != null) {
                EmiScreenManager.emi.setX(rightEdge - 90);
                EmiScreenManager.emi.setY(controlsY);
            }
            if (EmiScreenManager.tree != null) {
                EmiScreenManager.tree.setX(rightEdge - 72);
                EmiScreenManager.tree.setY(controlsY);
            }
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
        EmiConfig.leftSidebarPages.pages = originalLeftPages;
        EmiConfig.emiConfigButtonVisibility = originalConfigButtonVisibility;
        EmiConfig.recipeTreeButtonVisibility = originalTreeButtonVisibility;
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
        appliedBottomMargin = -1;
        appliedScreenWidth = -1;
        appliedScreenHeight = -1;
        originalSubpanels = null;
        originalLeftPages = null;
        originalConfigButtonVisibility = null;
        originalTreeButtonVisibility = null;
        originalType = null;
        EmiScreenManager.forceRecalculate();
    }
}
