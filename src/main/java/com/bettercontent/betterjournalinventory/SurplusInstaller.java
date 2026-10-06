package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.BagFace;
import com.bettercontent.betterjournalinventory.core.ForeignSurface;
import com.bettercontent.betterjournalinventory.mixin.MenuSlotAdder;
import com.bettercontent.betterjournalinventory.mixin.StorageExtraSlotAppender;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;

import java.util.ArrayList;
import java.util.List;

/**
 * Appends the fixed surplus block (bag slots 27-71) to foreign container menus
 * at the protocol-visible moments on both peers. The block count is constant —
 * inert beyond the live capacity — so slot ids always match. The visible bag
 * window (bag 0-26) is the menu's own player-main slots, already bag-backed by
 * the Inventory face. Nothing here handles interaction: the slots are real.
 */
public final class SurplusInstaller {
    private SurplusInstaller() {}

    public static void install(AbstractContainerMenu menu, Player player) {
        if (menu == null || player == null || menu instanceof JournalMenu || menu instanceof InventoryMenu) return;
        JournalMenus.SurplusAccess access = JournalMenus.surplus(menu);
        if (access.betterjournalinventory$surplusStart() >= 0) return;
        Inventory inventory = player.getInventory();
        List<int[]> playerSlots = new ArrayList<>();
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container == inventory) playerSlots.add(new int[]{slot.getSlotIndex(), i});
        }
        if (!ForeignSurface.supports(menu.getClass().getName(), playerSlots)) return;
        JournalBagContainer bag = new JournalBagContainer(player);
        int start = menu.slots.size();
        for (int b = BagFace.WINDOW; b < BagFace.BAG_SLOTS; b++) {
            Slot slot = new JournalBagSlot(bag, player, b, -2000, -2000);
            // Sophisticated menus balance their storage bookkeeping through extra slots.
            if (menu instanceof StorageContainerMenuBase<?> storage)
                ((StorageExtraSlotAppender) storage).betterjournalinventory$addExtraSlot(slot);
            else
                ((MenuSlotAdder) menu).betterjournalinventory$addSlot(slot);
        }
        access.betterjournalinventory$setSurplusStart(start);
    }
}
