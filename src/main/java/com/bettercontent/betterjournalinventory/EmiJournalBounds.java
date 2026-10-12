package com.bettercontent.betterjournalinventory;

import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.config.ButtonVisibility;
import dev.emi.emi.config.Margins;
import dev.emi.emi.config.SidebarSide;
import dev.emi.emi.config.SidebarPages;
import dev.emi.emi.config.SidebarSubpanels;
import dev.emi.emi.config.SidebarType;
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
    private static List<SidebarSubpanels.Subpanel> originalSubpanels;
    private static SidebarType originalType;
    private static ButtonVisibility originalConfigButtonVisibility;
    private static ButtonVisibility originalTreeButtonVisibility;
    private static List<SidebarPages.SidebarPage> originalLeftPages;
    private static int originalSearchX, originalSearchY, originalSearchWidth, originalSearchHeight;
    private static boolean originalSearchVisible = true;
    private static boolean originalSearchBordered = true;
    private static int originalSearchTextColor;

    private EmiJournalBounds() {}

    /** Book-modal branches bypass the native container render injection. Use EMI's own renderer, once. */
    static void renderModal(net.minecraft.client.gui.GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
        var context=dev.emi.emi.runtime.EmiDrawContext.wrap(graphics);
        EmiScreenManager.drawBackground(context,mouseX,mouseY,partialTick);
        EmiScreenManager.render(context,mouseX,mouseY,partialTick);
        EmiScreenManager.drawForeground(context,mouseX,mouseY,partialTick);
    }
    static boolean narrowHeader(Screen screen) { return JournalClient.emiPanelWidth(screen) < 180; }
    static int searchY(Screen screen) { return JournalClient.panelTop(screen) + (narrowHeader(screen) ? 69 : 29); }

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
        if (!JournalClient.owned(screen) || !JournalClient.showEmi(screen)) {
            if (original != null) restore();
            NativeFavoritesLayout.apply(screen);
            return;
        }
        NativeFavoritesLayout.restore();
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
        // EMI first constrains its bounds around the native search widget, then
        // applies margins and the native 18px header. An absolute search/header
        // offset here counts that reserved space twice and can strand th at zero.
        int topMargin = NativeEmiRowBudget.TOP_MARGIN;
        int bottomMargin = Math.max(0, screen.height - (JournalClient.panelTop(screen) + JournalClient.panelHeight(screen) - 8));
        var budget = NativeEmiRowBudget.fit(screen.height, searchY(screen), bottomMargin);
        int columns = JournalClient.emiContentWidth(screen) / 18;
        int favoriteRows = budget.favoriteRows();
        int rows = budget.totalRows();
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
            EmiScreenManager.forceRecalculate();
        }
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        if (panel != null && JournalClient.showEmi(screen)) {
            int controlsY = JournalClient.panelTop(screen) + (narrowHeader(screen) ? 27 : 7);
            int rightEdge = JournalClient.emiContentX(screen) + JournalClient.emiContentWidth(screen);
            panel.pageLeft.setX(rightEdge - 54); panel.pageLeft.setY(controlsY);
            panel.pageRight.setX(rightEdge - 36); panel.pageRight.setY(controlsY);
            panel.cycle.setX(rightEdge - 18); panel.cycle.setY(controlsY);
            if (EmiScreenManager.emi != null) {
                EmiScreenManager.emi.setX(narrowHeader(screen) ? JournalClient.emiContentX(screen) : rightEdge - 90);
                EmiScreenManager.emi.setY(narrowHeader(screen) ? controlsY + 20 : controlsY);
            }
            if (EmiScreenManager.tree != null) {
                EmiScreenManager.tree.setX(narrowHeader(screen) ? JournalClient.emiContentX(screen) + 18 : rightEdge - 72);
                EmiScreenManager.tree.setY(narrowHeader(screen) ? controlsY + 20 : controlsY);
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
        NativeFavoritesLayout.restore();
        if (original == null || JournalClient.owned(event.getNewScreen())) return;
        restore();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) NativeFavoritesLayout.restore();
        if (original == null) return;
        if (!JournalClient.owned(screen) || !JournalClient.showEmi(screen)) restore();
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
        originalSubpanels = null;
        originalLeftPages = null;
        originalConfigButtonVisibility = null;
        originalTreeButtonVisibility = null;
        originalType = null;
        EmiScreenManager.forceRecalculate();
    }
}
