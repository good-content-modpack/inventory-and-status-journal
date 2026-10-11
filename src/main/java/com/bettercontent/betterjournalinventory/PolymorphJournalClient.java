package com.bettercontent.betterjournalinventory;

import com.illusivesoulworks.polymorph.api.PolymorphApi;
import com.illusivesoulworks.polymorph.client.recipe.widget.PlayerRecipesWidget;

/** Vanilla/Curios personal inventory uses Polymorph's own widget and selection packet. */
public final class PolymorphJournalClient {
    private PolymorphJournalClient() { }
    public static void register() {
        PolymorphApi.client().registerWidget(screen -> {
            // Curios replaces the personal menu regardless of bags; vanilla is its safe fallback.
            // All three retain the native InventoryMenu result at slot zero.
            if (screen.getMenu() instanceof net.minecraft.world.inventory.InventoryMenu
                && (screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen
                    || screen instanceof top.theillusivec4.curios.client.gui.CuriosScreen
                    || screen instanceof top.theillusivec4.curios.client.gui.CuriosScreenV2))
                return new PlayerRecipesWidget(screen, screen.getMenu().getSlot(0));
            return null;
        });
    }
}
