package com.bettercontent.betterjournalinventory;

import com.illusivesoulworks.polymorph.api.PolymorphApi;
import com.illusivesoulworks.polymorph.client.recipe.widget.PlayerRecipesWidget;

/** Register the native selector against the personal result, not an installed upgrade's first result. */
public final class PolymorphJournalClient {
    private PolymorphJournalClient() { }
    public static void register() {
        PolymorphApi.client().registerWidget(screen -> {
            if (!NativeCombinedInventory.isCombined(screen)) return null;
            var personal = ((CombinedMenuAccess) screen.getMenu()).personalCrafting();
            return new PlayerRecipesWidget(screen, personal.getSlots().get(4));
        });
    }
}
