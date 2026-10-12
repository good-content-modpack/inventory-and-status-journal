package com.bettercontent.betterjournalinventory;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.registry.EmiExclusionAreas;
import dev.emi.emi.screen.EmiScreenBase;
import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.config.SidebarPages;
import dev.emi.emi.config.SidebarSide;
import dev.emi.emi.config.SidebarSubpanels;
import dev.emi.emi.config.SidebarType;
import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.gui.screens.Screen;
import java.util.ArrayList;
import java.util.List;

/** Native-only small-view fallback. EMI forbids the same type in pages and subpanels. */
final class NativeFavoritesLayout {
    private static Screen fallbackScreen;
    private static int width, height, nativeWidth, nativeHeight;
    private static Bounds nativeBounds;
    private static List<Bounds> exclusions;
    private static List<SidebarPages.SidebarPage> savedPages;
    private static List<SidebarSubpanels.Subpanel> savedSubpanels;
    private NativeFavoritesLayout() {}

    static void apply(Screen screen) {
        var handled = EmiApi.getHandledScreen();
        if (handled == null || EmiScreenManager.isDisabled()) { restore(); return; }
        var base = EmiScreenBase.getCurrent();
        if (base.isEmpty()) { restore(); return; }
        var currentExclusions = EmiExclusionAreas.getExclusion(base);
        if (savedPages != null && (screen != fallbackScreen || screen.width != width || screen.height != height
                || handled.getXSize() != nativeWidth || handled.getYSize() != nativeHeight
                || !base.bounds().equals(nativeBounds) || !currentExclusions.equals(exclusions))) restore();
        if (savedPages != null) return; // Keep a stable fallback until native geometry changes.
        boolean favorites = EmiConfig.rightSidebarSubpanels.subpanels.stream().anyMatch(p -> p.type == SidebarType.FAVORITES);
        if (!favorites) return; // Respect configurations without a Favorites subpanel.
        EmiScreenManager.recalculate();
        var panel = EmiScreenManager.getPanelFor(SidebarSide.RIGHT);
        if (panel == null || panel.space == null) return;
        boolean favoriteCapacity = panel.getSpaces().stream().anyMatch(s -> s.getType() == SidebarType.FAVORITES && s.pageSize > 0);
        if (NativeFavoritesCapacity.concurrentFits(panel.space.pageSize, favoriteCapacity)) return;
        savedPages = new ArrayList<>(EmiConfig.rightSidebarPages.pages);
        savedSubpanels = new ArrayList<>(EmiConfig.rightSidebarSubpanels.subpanels);
        fallbackScreen = screen; width = screen.width; height = screen.height;
        nativeWidth = handled.getXSize(); nativeHeight = handled.getYSize();
        nativeBounds = base.bounds(); exclusions = List.copyOf(currentExclusions);
        EmiConfig.rightSidebarSubpanels.subpanels = new ArrayList<>(savedSubpanels.stream()
                .filter(p -> p.type != SidebarType.FAVORITES).toList());
        EmiConfig.rightSidebarPages.pages = new ArrayList<>(savedPages);
        if (EmiConfig.rightSidebarPages.pages.stream().noneMatch(p -> p.type == SidebarType.FAVORITES))
            EmiConfig.rightSidebarPages.pages.add(new SidebarPages.SidebarPage(SidebarType.FAVORITES));
        EmiScreenManager.forceRecalculate();
    }

    static void restore() {
        if (savedPages == null) return;
        EmiConfig.rightSidebarPages.pages = savedPages;
        EmiConfig.rightSidebarSubpanels.subpanels = savedSubpanels;
        savedPages = null; savedSubpanels = null; fallbackScreen = null;
        nativeBounds = null; exclusions = null;
        EmiScreenManager.forceRecalculate();
    }
}
