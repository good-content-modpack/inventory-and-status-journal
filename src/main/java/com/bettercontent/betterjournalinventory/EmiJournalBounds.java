package com.bettercontent.betterjournalinventory;

import dev.emi.emi.config.EmiConfig;
import dev.emi.emi.config.Margins;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.screen.EmiScreenBase;
import dev.emi.emi.screen.EmiScreenManager;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Keeps EMI's right edge inside the journal page without changing the saved EMI config. */
@Mod.EventBusSubscriber(modid = JournalUi.ID, value = Dist.CLIENT)
public final class EmiJournalBounds {
    private static Margins original;
    private static int appliedRight = -1;
    private static int originalRows = -1;
    private static int originalColumns = -1;
    private static int appliedRows = -1;
    private static int appliedColumns = -1;
    private static boolean providerRegistered;

    private EmiJournalBounds() {}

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
            EmiScreenBase.addScreenBoundsProvider(JournalBackpackScreen.class, journal ->
                new Bounds((journal.width - JournalClient.centerWidth(journal)) / 2, 8,
                    JournalClient.centerWidth(journal), journal.height - 16));
            providerRegistered = true;
        }
        if (original == null) original = EmiConfig.rightSidebarMargins;
        if (originalRows < 0) originalRows = EmiConfig.rightSidebarSize.values.getInt(1);
        if (originalColumns < 0) originalColumns = EmiConfig.rightSidebarSize.values.getInt(0);
        int right = JournalClient.emiRightInset(screen);
        int rows = Math.max(1, (JournalClient.panelHeight(screen) - 90) / 18);
        int columns = JournalClient.emiContentWidth(screen) / 18;
        if (right != appliedRight || rows != appliedRows || columns != appliedColumns) {
            EmiConfig.rightSidebarMargins = new Margins(original.top(), right, original.bottom(), original.left());
            EmiConfig.rightSidebarSize.values.set(0, columns);
            EmiConfig.rightSidebarSize.values.set(1, rows);
            appliedRight = right;
            appliedRows = rows;
            appliedColumns = columns;
            EmiScreenManager.forceRecalculate();
        }
        if (EmiScreenManager.search != null) {
            var search = EmiScreenManager.search;
            search.setVisible(JournalClient.showEmi(screen));
            if (!JournalClient.showEmi(screen)) return;
            search.setX(JournalClient.emiContentX(screen) + 4);
            search.setY(JournalClient.panelTop(screen) + JournalClient.panelHeight(screen) - 27);
            search.setWidth(JournalClient.emiContentWidth(screen) - 8);
            search.setHeight(16);
            search.setBordered(false);
            search.setTextColor(JournalClient.INK);
        }
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (original == null || event.getNewScreen() instanceof JournalInventoryScreen ||
            event.getNewScreen() instanceof net.p3pp3rf1y.sophisticatedbackpacks.client.gui.BackpackScreen) return;
        EmiConfig.rightSidebarMargins = original;
        if (EmiScreenManager.search != null) EmiScreenManager.search.setVisible(true);
        EmiConfig.rightSidebarSize.values.set(0, originalColumns);
        EmiConfig.rightSidebarSize.values.set(1, originalRows);
        original = null;
        originalRows = -1;
        originalColumns = -1;
        appliedRight = -1;
        appliedRows = -1;
        appliedColumns = -1;
        EmiScreenManager.forceRecalculate();
    }
}
