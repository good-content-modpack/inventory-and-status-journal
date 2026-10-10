package com.bettercontent.betterjournalinventory;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.widget.Bounds;

/** Read-only Record/equipment/control-header exclusions; native EMI owns every fill and transfer.
 * The right Index/Favorites item grids must never exclude themselves.
 */
@EmiEntrypoint
public final class JournalEmiPlugin implements EmiPlugin {
    @Override public void register(EmiRegistry registry){
        // EMI clears bounds providers on every bake. Register with that lifecycle,
        // not a once-per-JVM flag that survives native reload.
        dev.emi.emi.screen.EmiScreenBase.addGenericScreenBoundsProvider(candidate -> {
            if (!JournalClient.owned(candidate) || !JournalClient.showEmi(candidate)) return null;
            var journal=(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>)candidate;
            return new Bounds(journal.getGuiLeft(), 8,
                Math.max(journal.getXSize(), JournalClient.emiPanelX(journal) - journal.getGuiLeft() - 8), journal.height - 16);
        });
        registry.addGenericExclusionArea((screen,consumer)->{
            var r=JournalClient.panelBounds(screen);
            if(r.width>0 && r.height>0)consumer.accept(new Bounds(r.x,r.y,r.width,r.height));
            if (JournalClient.showEmi(screen)) {
                // Native search alone is too narrow to constrain a wide sidebar:
                // EMI otherwise places item rows over the title/header. Reserve
                // the whole header only; never exclude the native Index/Favorites.
                consumer.accept(new Bounds(JournalClient.emiPanelX(screen), 0,
                    JournalClient.emiPanelWidth(screen), NativeEmiRowBudget.headerBottom(EmiJournalBounds.searchY(screen))));
            }
            if (JournalClient.showEmi(screen) && NativeCombinedInventory.isCombined(screen) && screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> nativeScreen) {
                var equipment = CombinedInventoryLayout.equipment(CombinedInventoryLayout.equipmentLeft(nativeScreen.getGuiLeft(),nativeScreen.getXSize()), CombinedInventoryLayout.equipmentTop(nativeScreen.getGuiTop(),nativeScreen.getYSize()), screen.height);
                consumer.accept(new Bounds(equipment.x, equipment.y, equipment.width, equipment.height));
            }
        });
    }
}
