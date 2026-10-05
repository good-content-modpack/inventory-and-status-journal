package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.SurfacePlan;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;

/**
 * Journal inventory state carried by every open menu. Installed identically on
 * both logical sides by {@link JournalMenuAugmenter}, so slot ids always match
 * the menu protocol.
 */
public interface JournalMenuAccess {
    /** {@code null} until the augmenter has run for this menu. */
    SurfacePlan betterjournalinventory$plan();

    void betterjournalinventory$initJournal(SurfacePlan plan, int bagStart, int bagCount,
                                            int curiosStart, int curiosCount, int extrasStart);

    /** Craft state for menus whose craft grid the journal appends. */
    void betterjournalinventory$initCraft(Player player, CraftingContainer crafting,
                                          ResultContainer result, int resultSlot);

    int betterjournalinventory$bagStart();
    int betterjournalinventory$bagCount();
    int betterjournalinventory$curiosStart();
    int betterjournalinventory$curiosCount();
    /** First appended journal extra (craft result/inputs, armor, offhand), or -1. */
    int betterjournalinventory$extrasStart();

    default int betterjournalinventory$craftResultSlot() {
        int extras = betterjournalinventory$extrasStart();
        return extras < 0 ? -1 : extras;
    }
    default int betterjournalinventory$craftInputStart() {
        int extras = betterjournalinventory$extrasStart();
        return extras < 0 ? -1 : extras + 1;
    }
    default int betterjournalinventory$armorStart() {
        int extras = betterjournalinventory$extrasStart();
        return extras < 0 ? -1 : extras + 5;
    }
    default int betterjournalinventory$offhandSlot() {
        int extras = betterjournalinventory$extrasStart();
        return extras < 0 ? -1 : extras + 9;
    }

    /** Recomputes the journal craft result for menus whose craft grid we appended. */
    boolean betterjournalinventory$craftingChanged(Container container);
}
