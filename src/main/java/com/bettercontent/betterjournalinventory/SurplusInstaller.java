package com.bettercontent.betterjournalinventory;

import com.bettercontent.betterjournalinventory.core.BagFace;
import com.bettercontent.betterjournalinventory.core.ForeignSurface;
import com.bettercontent.betterjournalinventory.mixin.MenuSlotAdder;
import com.bettercontent.betterjournalinventory.mixin.StorageExtraSlotAppender;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import java.util.ArrayList;

/** Extends recognized native menus using a server-authored storage descriptor. */
public final class SurplusInstaller {
    private SurplusInstaller() {}
    public static void install(AbstractContainerMenu menu, Player player) {
        if (player == null || player.level().isClientSide) return;
        install(menu, player, PortableStorageAccess.binding(player));
    }
    public static boolean install(AbstractContainerMenu menu, Player player, StorageBinding binding) {
        if (menu == null || player == null || menu instanceof JournalMenu || menu instanceof InventoryMenu) return false;
        var access = JournalMenus.surplus(menu);
        if (access.betterjournalinventory$surplusStart() >= 0)
            return binding.equals(access.betterjournalinventory$binding());
        var playerSlots = new ArrayList<int[]>(); int window = 0;
        for (int i=0;i<menu.slots.size();i++) {
            Slot slot = menu.slots.get(i);
            if (slot.container == player.getInventory()) {
                playerSlots.add(new int[]{slot.getSlotIndex(),i});
                if (slot.getSlotIndex() >= 9 && slot.getSlotIndex() < 36) window++;
            }
        }
        if (!ForeignSurface.supports(menu.getClass().getName(),playerSlots)) {
            // No guessed host extension. Only metadata for explicitly typed vanilla aliases:
            // their oversized wire counts still need protection under the global inventory contract.
            StorageTransfers.bindOwner(menu,player);
            access.betterjournalinventory$setBinding(binding,0,0);
            return false;
        }
        boolean nativeOwnBag = menu instanceof StorageContainerMenuBase<?> nativeMenu
            && binding.bagId()!=null && nativeMenu.getStorageWrapper().getContentsUuid().filter(binding.bagId()::equals).isPresent();
        int first = nativeOwnBag ? binding.capacity() : window == BagFace.WINDOW ? Math.min(BagFace.WINDOW,binding.capacity()) : 0;
        var bag = new JournalBagContainer(player,binding);
        int start = menu.slots.size(), count = binding.capacity()-first;
        for (int b=first;b<binding.capacity();b++) {
            Slot slot = new JournalBagSlot(bag,player,b,-2000,-2000);
            if (menu instanceof StorageContainerMenuBase<?> storage)
                ((StorageExtraSlotAppender)storage).betterjournalinventory$addExtraSlot(slot);
            else ((MenuSlotAdder)menu).betterjournalinventory$addSlot(slot);
        }
        StorageTransfers.bindOwner(menu,player);
        access.betterjournalinventory$setBinding(binding,first,count);
        access.betterjournalinventory$setSurplusStart(start);
        return true;
    }
}
